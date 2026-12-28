package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.builder.BuiltApkArtifact
import com.example.core.builder.GitHubCloudApkBuilder
import com.example.core.builder.ZipProjectAnalysis
import com.example.core.builder.ZipProjectAnalyzer
import com.example.core.scanner.RemediationExecutor
import com.example.core.security.FileThreatReport
import com.example.core.security.MalwareDeviceScanReport
import com.example.core.security.MalwareScannerEngine
import com.example.core.security.ThreatActionType
import com.example.data.SecurityAndAiRepository
import com.example.data.UserPreferencesRepository
import com.example.data.local.MalwareScanEntity
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LabTab {
  VIRUS_SCANNER,
  ZIP_TO_APK,
}

data class SecurityLabUiState(
  val selectedTab: LabTab = LabTab.VIRUS_SCANNER,
  val isScanningDevice: Boolean = false,
  val deviceScanProgress: Float = 0f,
  val deviceScanLabel: String = "",
  val deviceReport: MalwareDeviceScanReport? = null,
  val isInspectingFile: Boolean = false,
  val fileReport: FileThreatReport? = null,
  val isAnalyzingZip: Boolean = false,
  val zipAnalysis: ZipProjectAnalysis? = null,
  val lastZipUri: Uri? = null,
  val isBuildingApk: Boolean = false,
  val apkBuildProgress: String = "",
  val builtApk: BuiltApkArtifact? = null,
  val offlineMode: Boolean = false,
  val savedGithubToken: String = "",
  val errorMessage: String? = null,
)

class SecurityLabViewModel(
  private val malwareScanner: MalwareScannerEngine,
  private val zipAnalyzer: ZipProjectAnalyzer,
  private val gitHubApkBuilder: GitHubCloudApkBuilder,
  private val preferencesRepository: UserPreferencesRepository,
  private val repository: SecurityAndAiRepository,
  private val remediation: RemediationExecutor,
) : ViewModel() {

  private val _uiState = MutableStateFlow(SecurityLabUiState())
  val uiState: StateFlow<SecurityLabUiState> = _uiState.asStateFlow()

  val scanHistory: StateFlow<List<MalwareScanEntity>> = repository
    .observeMalwareHistory()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val messages: SharedFlow<String> = _messages.asSharedFlow()

  init {
    viewModelScope.launch {
      preferencesRepository.userSettings.collect { settings ->
        _uiState.update {
          it.copy(
            offlineMode = settings.offlineMode,
            savedGithubToken = settings.githubToken,
          )
        }
      }
    }
  }

  fun selectTab(tab: LabTab) {
    _uiState.update { it.copy(selectedTab = tab, errorMessage = null) }
  }

  fun runDeepVirusScan() {
    if (_uiState.value.isScanningDevice) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isScanningDevice = true,
          deviceScanProgress = 0.05f,
          deviceScanLabel = "Starting deep threat audit…",
          errorMessage = null,
        )
      }
      runCatching {
        malwareScanner.runDeepDeviceAudit { done, total, label ->
          val frac = if (total > 0) done.toFloat() / total.toFloat() else 0f
          _uiState.update {
            it.copy(deviceScanProgress = frac.coerceIn(0f, 1f), deviceScanLabel = label)
          }
        }
      }.onSuccess { report ->
        _uiState.update {
          it.copy(isScanningDevice = false, deviceScanProgress = 1f, deviceReport = report)
        }
        repository.saveMalwareScan(
          targetLabel = "Full App & Posture Audit (${report.appsScanned} apps)",
          targetType = "APPS_DEEP",
          riskScore = report.riskScore,
          verdict = report.verdict.label,
          findingsCount = report.findings.size,
          sha256 = "device-audit",
          summary = "${report.verdict.label} • ${report.findings.size} finding(s)",
        )
        _messages.tryEmit("Deep audit complete: ${report.verdict.label}")
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isScanningDevice = false,
            errorMessage = err.localizedMessage ?: "Deep virus scan failed.",
          )
        }
      }
    }
  }

  fun inspectPickedFile(uri: Uri) {
    if (_uiState.value.isInspectingFile) return
    viewModelScope.launch {
      _uiState.update { it.copy(isInspectingFile = true, errorMessage = null) }
      runCatching {
        malwareScanner.inspectFileUri(uri)
      }.onSuccess { report ->
        _uiState.update { it.copy(isInspectingFile = false, fileReport = report) }
        repository.saveMalwareScan(
          targetLabel = report.fileName,
          targetType = "FILE_INSPECT",
          riskScore = report.riskScore,
          verdict = report.verdict.label,
          findingsCount = report.findings.size,
          sha256 = report.sha256,
          summary = "${report.detectedMagicType} • ${report.findings.size} finding(s)",
        )
        _messages.tryEmit("File scan done: ${report.verdict.label}")
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isInspectingFile = false,
            errorMessage = err.localizedMessage ?: "Could not inspect file.",
          )
        }
      }
    }
  }

  fun analyzeZipProject(uri: Uri) {
    if (_uiState.value.isAnalyzingZip) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isAnalyzingZip = true,
          lastZipUri = uri,
          builtApk = null,
          apkBuildProgress = "",
          errorMessage = null,
        )
      }
      runCatching {
        zipAnalyzer.analyzeZip(uri)
      }.onSuccess { analysis ->
        _uiState.update { it.copy(isAnalyzingZip = false, zipAnalysis = analysis) }
        _messages.tryEmit("Detected: ${analysis.projectType.displayName}")
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isAnalyzingZip = false,
            errorMessage = err.localizedMessage ?: "Could not analyze ZIP archive.",
          )
        }
      }
    }
  }

  fun extractPrebuiltApkFromZip() {
    val uri = _uiState.value.lastZipUri ?: return
    val analysis = _uiState.value.zipAnalysis ?: return
    if (_uiState.value.isBuildingApk) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isBuildingApk = true,
          apkBuildProgress = "Extracting .apk from ${analysis.fileName}…",
          errorMessage = null,
        )
      }
      gitHubApkBuilder.extractPrebuiltApkFromZip(
        zipUri = uri,
        fallbackName = analysis.fileName.removeSuffix(".zip") + ".apk",
      ).onSuccess { artifact ->
        _uiState.update {
          it.copy(isBuildingApk = false, apkBuildProgress = "", builtApk = artifact)
        }
        _messages.tryEmit("Extracted ${artifact.fileName} locally!")
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isBuildingApk = false,
            apkBuildProgress = "",
            errorMessage = err.localizedMessage ?: "Could not extract .apk from ZIP.",
          )
        }
      }
    }
  }

  fun compileZipOnGitHub(githubToken: String, repoName: String, rememberToken: Boolean) {
    val uri = _uiState.value.lastZipUri ?: return
    val analysis = _uiState.value.zipAnalysis ?: return
    if (_uiState.value.isBuildingApk) return
    viewModelScope.launch {
      if (rememberToken && githubToken.isNotBlank()) {
        preferencesRepository.updateGitHubToken(githubToken)
      }
      _uiState.update {
        it.copy(
          isBuildingApk = true,
          apkBuildProgress = "Starting GitHub Actions APK compiler…",
          builtApk = null,
          errorMessage = null,
        )
      }
      gitHubApkBuilder.buildApkViaGitHubActions(
        zipUri = uri,
        analysis = analysis,
        githubToken = githubToken,
        repoNameInput = repoName,
        offlineMode = _uiState.value.offlineMode,
        onProgress = { msg ->
          _uiState.update { it.copy(apkBuildProgress = msg) }
        },
      ).onSuccess { artifact ->
        _uiState.update {
          it.copy(
            isBuildingApk = false,
            apkBuildProgress = "",
            builtApk = artifact,
          )
        }
        _messages.tryEmit("Compiled ${artifact.fileName} via GitHub Actions!")
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isBuildingApk = false,
            apkBuildProgress = "",
            errorMessage = err.localizedMessage ?: "GitHub APK build failed.",
          )
        }
      }
    }
  }

  fun saveBuiltApkToUri(destinationUri: Uri) {
    val apk = _uiState.value.builtApk ?: return
    viewModelScope.launch {
      runCatching {
        zipAnalyzer.copyFileToUri(apk.apkFile, destinationUri)
      }.onSuccess {
        _messages.tryEmit("Saved ${apk.fileName} successfully.")
      }.onFailure { err ->
        _messages.tryEmit(err.localizedMessage ?: "Failed saving APK file.")
      }
    }
  }

  fun shareBuiltApk(onShareFile: (File, String, String) -> Unit) {
    val apk = _uiState.value.builtApk ?: return
    onShareFile(
      apk.apkFile,
      "application/vnd.android.package-archive",
      "DeviceGuard VM + AI Built APK — ${apk.fileName}",
    )
  }

  fun scanBuiltApkInVirusLab() {
    val apk = _uiState.value.builtApk ?: return
    _uiState.update { it.copy(selectedTab = LabTab.VIRUS_SCANNER) }
    inspectPickedFile(Uri.fromFile(apk.apkFile))
  }

  fun exportBuildKitToUri(destinationUri: Uri) {
    val analysis = _uiState.value.zipAnalysis ?: return
    viewModelScope.launch {
      runCatching {
        zipAnalyzer.writeBuildKitZip(analysis, destinationUri)
      }.onSuccess {
        _messages.tryEmit("APK Build Kit ZIP saved successfully.")
      }.onFailure { err ->
        _messages.tryEmit(err.localizedMessage ?: "Failed to save Build Kit ZIP.")
      }
    }
  }

  fun shareBuildKitZip(onShareFile: (File, String, String) -> Unit) {
    val analysis = _uiState.value.zipAnalysis ?: return
    viewModelScope.launch {
      runCatching {
        zipAnalyzer.createShareableBuildKitFile(analysis)
      }.onSuccess { file ->
        onShareFile(file, "application/zip", "DeviceGuard VM + AI APK Build Kit — ${analysis.fileName}")
      }.onFailure { err ->
        _messages.tryEmit(err.localizedMessage ?: "Failed to prepare Build Kit ZIP.")
      }
    }
  }

  fun handleThreatAction(actionType: ThreatActionType, packageName: String?, sha256: String?) {
    when (actionType) {
      ThreatActionType.UNINSTALL -> if (!packageName.isNullOrBlank()) remediation.uninstallPackage(packageName)
      ThreatActionType.APP_DETAILS -> if (!packageName.isNullOrBlank()) remediation.openAppDetails(packageName)
      ThreatActionType.OPEN_ACCESSIBILITY -> remediation.openAccessibilitySettings()
      ThreatActionType.OPEN_SECURITY -> remediation.openSecuritySettings()
      ThreatActionType.OPEN_VPN -> remediation.openVpnSettings()
      ThreatActionType.OPEN_WIRELESS -> remediation.openWirelessSettings()
      ThreatActionType.COPY_HASH -> if (!sha256.isNullOrBlank()) {
        remediation.copyToClipboard("SHA-256 Hash", sha256)
        _messages.tryEmit("SHA-256 hash copied")
      }
      ThreatActionType.NONE -> Unit
    }
  }

  fun copyText(label: String, text: String, toast: String) {
    remediation.copyToClipboard(label, text)
    _messages.tryEmit(toast)
  }

  fun shareText(subject: String, text: String) {
    remediation.sharePlainText(subject, text)
  }

  fun deleteMalwareLog(id: Long) {
    viewModelScope.launch { repository.deleteMalwareScan(id) }
  }

  fun clearMalwareLogs() {
    viewModelScope.launch { repository.clearAllMalwareScans() }
  }

  fun latestThreatContext(): String? {
    val state = _uiState.value
    return state.fileReport?.toAiContextSummary() ?: state.deviceReport?.toAiContextSummary()
  }

  fun latestZipContext(): String? = _uiState.value.zipAnalysis?.toSummaryText()

  class Factory(
    private val malwareScanner: MalwareScannerEngine,
    private val zipAnalyzer: ZipProjectAnalyzer,
    private val gitHubApkBuilder: GitHubCloudApkBuilder,
    private val preferencesRepository: UserPreferencesRepository,
    private val repository: SecurityAndAiRepository,
    private val remediation: RemediationExecutor,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      SecurityLabViewModel(
        malwareScanner = malwareScanner,
        zipAnalyzer = zipAnalyzer,
        gitHubApkBuilder = gitHubApkBuilder,
        preferencesRepository = preferencesRepository,
        repository = repository,
        remediation = remediation,
      ) as T
  }
}
