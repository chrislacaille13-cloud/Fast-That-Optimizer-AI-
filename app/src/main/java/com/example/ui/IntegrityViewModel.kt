package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.apps.AppManagerInspector
import com.example.core.apps.ManagedAppInfo
import com.example.core.apps.MicroGOverview
import com.example.core.care.DeviceCareMonitor
import com.example.core.care.DeviceCareSnapshot
import com.example.core.model.CheckCategory
import com.example.core.model.CheckStatus
import com.example.core.model.IntegrityCheckResult
import com.example.core.model.IntegrityScanResult
import com.example.core.model.RemediationActionType
import com.example.core.model.ScanProgress
import com.example.core.scanner.IntegrityScannerEngine
import com.example.core.scanner.OemPlaybookProvider
import com.example.core.scanner.RemediationExecutor
import com.example.data.BackgroundStyle
import com.example.data.CardBorderStyle
import com.example.data.CornerRadiusStyle
import com.example.data.DeviceGuardRepository
import com.example.data.FontScalePreset
import com.example.data.SavedScanSummary
import com.example.data.ScanDepth
import com.example.data.ThemeMode
import com.example.data.UserPreferencesRepository
import com.example.data.UserSettings
import com.example.ui.theme.FullThemePreset
import com.example.ui.theme.toArgbLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CheckFilter(val label: String) {
  ALL("All"),
  FAILED("Failed"),
  WARNINGS("Warnings"),
  PASSED("Passed"),
  ROOT("Root"),
  SYSTEM("System"),
  HARDWARE("Hardware"),
  HYGIENE("Hygiene"),
}

enum class CareShortcut {
  STORAGE,
  BATTERY,
  APPS,
  VPN,
  WIRELESS,
  DISPLAY,
  PRIVACY,
  ACCESSIBILITY,
  DATE_TIME,
  NOTIFICATIONS,
}

data class IntegrityUiState(
  val isScanning: Boolean = false,
  val scanProgress: ScanProgress? = null,
  val currentScan: IntegrityScanResult? = null,
  val selectedFilter: CheckFilter = CheckFilter.ALL,
  val selectedPlaybookId: String = OemPlaybookProvider.detectPlaybookId(),
  val pendingRescanAfterSettings: Boolean = false,
  val lastActionTimeMillis: Long = 0L,
  val showRescanPrompt: Boolean = false,
  val careSnapshot: DeviceCareSnapshot? = null,
  val isRefreshingCare: Boolean = false,
  val managedApps: List<ManagedAppInfo> = emptyList(),
  val microGOverview: MicroGOverview? = null,
  val isLoadingApps: Boolean = false,
) {
  val filteredChecks: List<IntegrityCheckResult>
    get() {
      val list = currentScan?.checks ?: return emptyList()
      return when (selectedFilter) {
        CheckFilter.ALL -> list
        CheckFilter.FAILED -> list.filter { it.status == CheckStatus.FAIL }
        CheckFilter.WARNINGS -> list.filter { it.status == CheckStatus.WARN }
        CheckFilter.PASSED -> list.filter { it.status == CheckStatus.PASS }
        CheckFilter.ROOT -> list.filter { it.category == CheckCategory.ROOT }
        CheckFilter.SYSTEM -> list.filter { it.category == CheckCategory.SYSTEM }
        CheckFilter.HARDWARE -> list.filter { it.category == CheckCategory.HARDWARE }
        CheckFilter.HYGIENE -> list.filter { it.category == CheckCategory.HYGIENE }
      }
    }

  val priorityIssues: List<IntegrityCheckResult>
    get() = currentScan?.checks
      ?.filter { it.status == CheckStatus.FAIL || it.status == CheckStatus.WARN }
      ?.sortedByDescending { (if (it.status == CheckStatus.FAIL) 100 else 0) + it.weight }
      ?: emptyList()
}

class IntegrityViewModel(
  private val scannerEngine: IntegrityScannerEngine,
  private val deviceCareMonitor: DeviceCareMonitor,
  private val appManagerInspector: AppManagerInspector,
  private val remediationExecutor: RemediationExecutor,
  private val repository: DeviceGuardRepository,
  private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(IntegrityUiState())
  val uiState: StateFlow<IntegrityUiState> = _uiState.asStateFlow()

  val userSettings: StateFlow<UserSettings> = preferencesRepository.userSettings
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

  val scanHistory: StateFlow<List<SavedScanSummary>> = repository.scanHistory
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val completedStepIds: StateFlow<Set<String>> = repository.completedStepIds
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val messages: SharedFlow<String> = _messages.asSharedFlow()

  init {
    viewModelScope.launch {
      val settings = preferencesRepository.userSettings.first()
      refreshDeviceCare()
      refreshApps()
      if (settings.autoScanOnLaunch) {
        runDeepScan()
      }
    }
  }

  fun refreshApps() {
    if (_uiState.value.isLoadingApps) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingApps = true) }
      val apps = appManagerInspector.loadLaunchableApps()
      val microG = appManagerInspector.inspectMicroG()
      _uiState.update {
        it.copy(
          managedApps = apps,
          microGOverview = microG,
          isLoadingApps = false,
        )
      }
    }
  }

  fun launchApp(packageName: String) {
    if (!appManagerInspector.launchApp(packageName)) {
      _messages.tryEmit("Unable to launch $packageName.")
    }
  }

  fun openPlayStoreListing(packageName: String) {
    if (!remediationExecutor.openPlayStoreListing(packageName)) {
      _messages.tryEmit("Unable to open store listing.")
    }
  }

  fun openExternalUrl(url: String) {
    viewModelScope.launch {
      if (preferencesRepository.userSettings.first().offlineMode) {
        _messages.tryEmit("Offline Mode is ON — turn it off to open external links.")
        return@launch
      }
      if (!remediationExecutor.openExternalUrl(url)) {
        _messages.tryEmit("No browser available to open link.")
      }
    }
  }

  fun sharePlainText(subject: String, text: String) {
    remediationExecutor.sharePlainText(subject, text)
  }

  fun runDeepScan() {
    if (_uiState.value.isScanning) return
    viewModelScope.launch {
      val settings = preferencesRepository.userSettings.first()
      val deepMode = settings.scanDepth == ScanDepth.DEEP
      val expectedTotal = if (deepMode) 24 else 14
      _uiState.update {
        it.copy(
          isScanning = true,
          showRescanPrompt = false,
          pendingRescanAfterSettings = false,
          scanProgress = ScanProgress(0, expectedTotal, "Initializing security probes…", emptyList()),
        )
      }
      val result = scannerEngine.runFullScan(deepMode = deepMode) { progress ->
        _uiState.update { it.copy(scanProgress = progress) }
      }
      repository.saveScan(result)
      enforceRetentionLimit(settings.historyRetentionLimit)
      _uiState.update {
        it.copy(
          isScanning = false,
          scanProgress = null,
          currentScan = result,
        )
      }
    }
  }

  private suspend fun enforceRetentionLimit(limit: Int) {
    if (limit <= 0) return // 0 = Unlimited
    val current = repository.scanHistory.first()
    if (current.size > limit) {
      current.drop(limit).forEach { old -> repository.deleteScan(old.id) }
    }
  }

  fun refreshDeviceCare() {
    if (_uiState.value.isRefreshingCare) return
    viewModelScope.launch {
      _uiState.update { it.copy(isRefreshingCare = true) }
      val snap = deviceCareMonitor.collectSnapshot()
      _uiState.update { it.copy(careSnapshot = snap, isRefreshingCare = false) }
    }
  }

  fun openCareShortcut(shortcut: CareShortcut) {
    val launched = when (shortcut) {
      CareShortcut.STORAGE -> remediationExecutor.openStorageSettings()
      CareShortcut.BATTERY -> remediationExecutor.openBatterySettings()
      CareShortcut.APPS -> remediationExecutor.openAppManager()
      CareShortcut.VPN -> remediationExecutor.openVpnSettings()
      CareShortcut.WIRELESS -> remediationExecutor.openWirelessSettings()
      CareShortcut.DISPLAY -> remediationExecutor.openDisplaySettings()
      CareShortcut.PRIVACY -> remediationExecutor.openPrivacySettings()
      CareShortcut.ACCESSIBILITY -> remediationExecutor.openAccessibilitySettings()
      CareShortcut.DATE_TIME -> remediationExecutor.openDateTimeSettings()
      CareShortcut.NOTIFICATIONS -> remediationExecutor.openNotificationSettings()
    }
    if (!launched) {
      _messages.tryEmit("This setting screen is not available on this device.")
    }
  }

  fun selectFilter(filter: CheckFilter) {
    _uiState.update { it.copy(selectedFilter = filter) }
  }

  fun selectPlaybook(playbookId: String) {
    _uiState.update { it.copy(selectedPlaybookId = playbookId) }
  }

  fun togglePlaybookStep(stepId: String, completed: Boolean) {
    viewModelScope.launch { repository.setStepCompleted(stepId, completed) }
  }

  fun resetPlaybookProgress(playbookId: String) {
    val stepIds = OemPlaybookProvider.getById(playbookId).steps.map { it.id }
    viewModelScope.launch {
      repository.resetSteps(stepIds)
      _messages.tryEmit("Checklist progress reset.")
    }
  }

  fun resetAllPlaybookProgress() {
    val allStepIds = OemPlaybookProvider.allPlaybooks.flatMap { book -> book.steps.map { it.id } }
    viewModelScope.launch {
      repository.resetSteps(allStepIds)
      _messages.tryEmit("All restore checklists reset.")
    }
  }

  fun onAppResumed() {
    refreshDeviceCare()
    refreshApps()
    viewModelScope.launch {
      val settings = preferencesRepository.userSettings.first()
      val state = _uiState.value
      if (settings.autoRescanPrompt && state.pendingRescanAfterSettings && !state.isScanning) {
        _uiState.update { it.copy(pendingRescanAfterSettings = false, showRescanPrompt = true) }
      }
    }
  }

  fun dismissRescanPrompt() {
    _uiState.update { it.copy(showRescanPrompt = false) }
  }

  fun executeRemediation(
    actionType: RemediationActionType,
    targetPackage: String? = null,
    onNavigateToRestore: (() -> Unit)? = null,
  ) {
    when (actionType) {
      RemediationActionType.OPEN_DEVELOPER_OPTIONS -> launchExternal {
        remediationExecutor.openDeveloperOptions()
      }
      RemediationActionType.OPEN_SECURITY_SETTINGS -> launchExternal {
        remediationExecutor.openSecuritySettings()
      }
      RemediationActionType.SET_SCREEN_LOCK -> launchExternal {
        remediationExecutor.openSetScreenLock()
      }
      RemediationActionType.OPEN_SYSTEM_UPDATE -> launchExternal {
        remediationExecutor.openSystemUpdate()
      }
      RemediationActionType.OPEN_FACTORY_RESET -> launchExternal {
        remediationExecutor.openFactoryResetSettings()
      }
      RemediationActionType.OPEN_PLAY_PROTECT -> launchExternal {
        remediationExecutor.openPlayProtect()
      }
      RemediationActionType.UNINSTALL_PACKAGE -> {
        if (!targetPackage.isNullOrBlank()) {
          launchExternal { remediationExecutor.uninstallPackage(targetPackage) }
        } else {
          launchExternal { remediationExecutor.openSecuritySettings() }
        }
      }
      RemediationActionType.APP_DETAILS -> {
        if (!targetPackage.isNullOrBlank()) {
          launchExternal { remediationExecutor.openAppDetails(targetPackage) }
        }
      }
      RemediationActionType.RESET_APP_KEYSTORE -> resetAppKeystore()
      RemediationActionType.CLEAR_APP_CACHE -> clearCache()
      RemediationActionType.VIEW_OEM_PLAYBOOK -> onNavigateToRestore?.invoke()
      RemediationActionType.NONE -> Unit
    }
  }

  private fun launchExternal(block: () -> Boolean) {
    val launched = block()
    if (launched) {
      _uiState.update {
        it.copy(
          pendingRescanAfterSettings = true,
          lastActionTimeMillis = System.currentTimeMillis(),
        )
      }
    } else {
      _messages.tryEmit("This setting screen is not available on this device.")
    }
  }

  fun resetAppKeystore() {
    viewModelScope.launch {
      val result = withContext(Dispatchers.IO) { scannerEngine.regenerateKeystoreKey() }
      result.fold(
        onSuccess = { level ->
          _messages.tryEmit("Keystore key regenerated ($level). Re-verifying…")
          runDeepScan()
        },
        onFailure = { _messages.tryEmit("Keystore reset failed on this device.") },
      )
    }
  }

  fun clearCache() {
    viewModelScope.launch {
      val bytes = withContext(Dispatchers.IO) { remediationExecutor.clearDiagnosticCache() }
      val kb = (bytes / 1024L).coerceAtLeast(0L)
      val msg = if (bytes > 0L) "Diagnostic cache cleared (${kb} KB freed)." else "Diagnostic cache is already clean."
      _messages.tryEmit(msg)
      refreshDeviceCare()
    }
  }

  fun copyText(label: String, text: String, feedback: String) {
    remediationExecutor.copyToClipboard(label, text)
    _messages.tryEmit(feedback)
  }

  fun shareLatestReport(asJson: Boolean = false) {
    val scan = _uiState.value.currentScan ?: run {
      _messages.tryEmit("Run a scan first to share a report.")
      return
    }
    viewModelScope.launch {
      val settings = preferencesRepository.userSettings.first()
      remediationExecutor.shareReport(scan, asJson = asJson, includeSpecs = settings.includeSpecsInReport)
    }
  }

  fun deleteScan(id: Long) {
    viewModelScope.launch { repository.deleteScan(id) }
  }

  fun clearAllHistory() {
    viewModelScope.launch {
      repository.clearAllScans()
      _messages.tryEmit("Audit history cleared.")
    }
  }

  // Settings & Theme Studio Mutations
  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
  }

  fun setCustomAccentArgb(argb: Long?) {
    viewModelScope.launch { preferencesRepository.setCustomAccent(argb) }
  }

  fun setCustomSecondaryArgb(argb: Long?) {
    viewModelScope.launch { preferencesRepository.setCustomSecondary(argb) }
  }

  fun setCustomBackgroundArgb(argb: Long?) {
    viewModelScope.launch { preferencesRepository.setCustomBackground(argb) }
  }

  fun setCustomSurfaceArgb(argb: Long?) {
    viewModelScope.launch { preferencesRepository.setCustomSurface(argb) }
  }

  fun setCustomGradientEndArgb(argb: Long?) {
    viewModelScope.launch { preferencesRepository.setCustomGradientEnd(argb) }
  }

  fun setBackgroundStyle(style: BackgroundStyle) {
    viewModelScope.launch { preferencesRepository.setBackgroundStyle(style) }
  }

  fun setCornerRadiusStyle(style: CornerRadiusStyle) {
    viewModelScope.launch { preferencesRepository.setCornerRadiusStyle(style) }
  }

  fun setCardBorderStyle(style: CardBorderStyle) {
    viewModelScope.launch { preferencesRepository.setCardBorderStyle(style) }
  }

  fun setSurfaceOpacity(opacity: Float) {
    viewModelScope.launch { preferencesRepository.setSurfaceOpacity(opacity) }
  }

  fun setFontScalePreset(preset: FontScalePreset) {
    viewModelScope.launch { preferencesRepository.setFontScalePreset(preset) }
  }

  fun setUiScale(scale: Float) {
    viewModelScope.launch { preferencesRepository.setUiScale(scale) }
  }

  fun setUseMonospaceHeaders(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setUseMonospaceHeaders(enabled) }
  }

  fun applyThemePreset(preset: FullThemePreset) {
    viewModelScope.launch {
      preferencesRepository.applyFullThemePreset(
        mode = preset.mode,
        accentArgb = preset.accent.toArgbLong(),
        secondaryArgb = preset.secondary.toArgbLong(),
        backgroundArgb = preset.background.toArgbLong(),
        surfaceArgb = preset.surface.toArgbLong(),
        gradientEndArgb = preset.gradientEnd.toArgbLong(),
        backgroundStyle = preset.backgroundStyle,
        cornerStyle = preset.cornerStyle,
        borderStyle = preset.borderStyle,
      )
      _messages.tryEmit("Applied theme: ${preset.name}")
    }
  }

  fun resetAllThemeSettings() {
    viewModelScope.launch {
      preferencesRepository.resetAllThemeSettings()
      _messages.tryEmit("Theme reset to default Obsidian Emerald.")
    }
  }

  fun setOfflineMode(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setOfflineMode(enabled)
      _messages.tryEmit(
        if (enabled) "Offline Mode ON — all app network calls are blocked."
        else "Offline Mode OFF — app network features restored."
      )
    }
  }

  fun setAutoScanOnLaunch(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setAutoScanOnLaunch(enabled) }
  }

  fun setScanDepth(depth: ScanDepth) {
    viewModelScope.launch { preferencesRepository.setScanDepth(depth) }
  }

  fun setAutoRescanPrompt(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setAutoRescanPrompt(enabled) }
  }

  fun setIncludeSpecsInReport(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setIncludeSpecsInReport(enabled) }
  }

  fun setHistoryRetentionLimit(limit: Int) {
    viewModelScope.launch {
      preferencesRepository.setHistoryRetentionLimit(limit)
      enforceRetentionLimit(limit)
    }
  }

  fun setOnboardingCompleted(completed: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setOnboardingCompleted(completed)
    }
  }

  fun setOnlineAiConfig(enabled: Boolean, apiKey: String, model: String) {
    viewModelScope.launch {
      preferencesRepository.setOnlineAiConfig(enabled = enabled, apiKey = apiKey, model = model)
      _messages.tryEmit(
        if (enabled) "Online AI boost enabled ($model)"
        else "Online AI turned OFF (Offline Neural Engine active)"
      )
    }
  }

  class Factory(
    private val scannerEngine: IntegrityScannerEngine,
    private val deviceCareMonitor: DeviceCareMonitor,
    private val appManagerInspector: AppManagerInspector,
    private val remediationExecutor: RemediationExecutor,
    private val repository: DeviceGuardRepository,
    private val preferencesRepository: UserPreferencesRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(IntegrityViewModel::class.java)) {
        return IntegrityViewModel(
          scannerEngine,
          deviceCareMonitor,
          appManagerInspector,
          remediationExecutor,
          repository,
          preferencesRepository,
        ) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
