package com.example

import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.Display
import android.view.WindowManager
import kotlin.math.abs
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.config.FeatureFlags
import com.example.core.model.RemediationActionType
import com.example.core.optimizer.OptimizerProfile
import com.example.data.PerformanceMode
import com.example.di.AppContainer
import com.example.ui.AiStudioMode
import com.example.ui.AiStudioViewModel
import com.example.ui.BackupAndAccountViewModel
import com.example.ui.CareShortcut
import com.example.ui.CheckFilter
import com.example.ui.IntegrityViewModel
import com.example.ui.LabTab
import com.example.ui.OptimizerViewModel
import com.example.ui.SecurityLabViewModel
import com.example.ui.components.QuickFinderTarget
import com.example.ui.components.toAiModeOrNull
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.CareScreen
import com.example.ui.screens.ChecksScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OnboardingTourOverlay
import com.example.ui.screens.RestoreScreen
import com.example.ui.screens.RootGuideScreen
import com.example.ui.screens.SecurityLabScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VerifyScreen
import com.example.ui.screens.VmLabScreen
import com.example.ui.theme.DeviceGuardTheme
import com.example.ui.theme.LocalFastHomeMode
import com.example.ui.theme.LocalIntegrityColors
import com.example.ui.theme.ThemedAppBackdrop

private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_ROOT = "root"

private enum class DeviceGuardTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
  val showInBottomBar: Boolean,
  val requiresAi: Boolean = false,
) {
  VERIFY("verify", R.string.nav_verify, Icons.Filled.VerifiedUser, Icons.Outlined.VerifiedUser, "nav_verify", true),
  CHECKS("checks", R.string.nav_checks, Icons.Filled.Checklist, Icons.Outlined.Checklist, "nav_checks", false),
  AI("ai", R.string.nav_ai, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai", true, requiresAi = true),
  LAB("lab", R.string.nav_lab, Icons.Filled.FolderZip, Icons.Outlined.FolderZip, "nav_lab", true),
  VM("vm", R.string.nav_vm, Icons.Filled.Memory, Icons.Outlined.Memory, "nav_vm", true),
  CARE("care", R.string.nav_care, Icons.Filled.HealthAndSafety, Icons.Outlined.HealthAndSafety, "nav_care", true),
  APPS("apps", R.string.nav_apps, Icons.Filled.Apps, Icons.Outlined.Apps, "nav_apps", false),
  RESTORE("restore", R.string.nav_restore, Icons.Filled.Build, Icons.Outlined.Build, "nav_restore", false),
  HISTORY("history", R.string.nav_history, Icons.Filled.History, Icons.Outlined.History, "nav_history", false),
  BACKUP("backup", R.string.nav_backup, Icons.Filled.CloudUpload, Icons.Outlined.CloudUpload, "nav_backup", false),
}

class MainActivity : ComponentActivity() {

  private val appContainer by lazy { AppContainer(applicationContext) }

  private val viewModel: IntegrityViewModel by viewModels {
    IntegrityViewModel.Factory(
      scannerEngine = appContainer.scannerEngine,
      deviceCareMonitor = appContainer.deviceCareMonitor,
      appManagerInspector = appContainer.appManagerInspector,
      remediationExecutor = appContainer.remediationExecutor,
      repository = appContainer.repository,
      preferencesRepository = appContainer.preferencesRepository,
    )
  }

  private val labViewModel: SecurityLabViewModel by viewModels {
    SecurityLabViewModel.Factory(
      malwareScanner = appContainer.malwareScannerEngine,
      zipAnalyzer = appContainer.zipProjectAnalyzer,
      gitHubApkBuilder = appContainer.gitHubCloudApkBuilder,
      savedApkProjectRepository = appContainer.savedApkProjectRepository,
      preferencesRepository = appContainer.preferencesRepository,
      repository = appContainer.securityAndAiRepository,
      remediation = appContainer.remediationExecutor,
    )
  }

  private val aiViewModel: AiStudioViewModel by viewModels {
    AiStudioViewModel.Factory(
      application = application,
      repository = appContainer.securityAndAiRepository,
      offlineAiEngine = appContainer.offlineAiEngine,
      appProjectBuilder = appContainer.appProjectBuilder,
      onlineAiClient = appContainer.onlineAiClient,
      preferencesRepository = appContainer.preferencesRepository,
    )
  }

  private val optimizerViewModel: OptimizerViewModel by viewModels {
    OptimizerViewModel.Factory(
      optimizerEngine = appContainer.optimizerEngine,
      benchmarkEngine = appContainer.benchmarkEngine,
      preferencesRepository = appContainer.preferencesRepository,
      remediation = appContainer.remediationExecutor,
    )
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()

      // Real hardware window performance tuning: awake lock, Sustained Performance Mode (API 24+),
      // exact Display.Mode refresh selection, and Auto Thermal Guard protection.
      LaunchedEffect(
        userSettings.performanceMode,
        userSettings.preferMaxRefreshRate,
        userSettings.targetRefreshRateCapHz,
        userSettings.sustainedPerformanceMode,
        userSettings.autoThermalGuard,
        userSettings.keepScreenAwakeInGaming,
      ) {
        val battIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val batteryTempC = (battIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val isThermalHot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val pm = getSystemService(PowerManager::class.java)
          val st = pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
          batteryTempC >= 41f || st >= PowerManager.THERMAL_STATUS_MODERATE
        } else {
          batteryTempC >= 41f
        }
        val thermalGuardActive = userSettings.autoThermalGuard && isThermalHot

        val keepAwake = userSettings.performanceMode == PerformanceMode.GAMING && userSettings.keepScreenAwakeInGaming
        if (keepAwake) {
          window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
          window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          val sustained = userSettings.sustainedPerformanceMode &&
            userSettings.performanceMode != PerformanceMode.BATTERY_EXTREME &&
            !thermalGuardActive
          runCatching { window.setSustainedPerformanceMode(sustained) }
        }

        val dm = getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val modes = display?.supportedModes.orEmpty()
        val chosenMode: Display.Mode? = when {
          modes.isEmpty() -> null
          thermalGuardActive || userSettings.performanceMode == PerformanceMode.BATTERY_EXTREME ->
            modes.minByOrNull { abs(it.refreshRate - 60f) }
          userSettings.targetRefreshRateCapHz > 0 -> {
            val cap = userSettings.targetRefreshRateCapHz.toFloat()
            modes.filter { it.refreshRate <= cap + 1f }.maxByOrNull { it.refreshRate }
              ?: modes.minByOrNull { abs(it.refreshRate - cap) }
          }
          userSettings.preferMaxRefreshRate || userSettings.performanceMode == PerformanceMode.GAMING ->
            modes.maxByOrNull { it.refreshRate }
          else -> null
        }
        val params = window.attributes
        params.preferredDisplayModeId = chosenMode?.modeId ?: 0
        window.attributes = params
      }

      CompositionLocalProvider(LocalFastHomeMode provides userSettings.isFastHomeActive) {
        DeviceGuardTheme(settings = userSettings) {
          val backupViewModel: BackupAndAccountViewModel = viewModel(
            factory = BackupAndAccountViewModel.Factory(
              localBackupManager = appContainer.localBackupManager,
              remediationExecutor = appContainer.remediationExecutor,
              preferencesRepository = appContainer.preferencesRepository,
              cloudSyncClient = appContainer.cloudSyncClient,
            ),
          )
          DeviceGuardApp(
            viewModel = viewModel,
            labViewModel = labViewModel,
            aiViewModel = aiViewModel,
            optimizerViewModel = optimizerViewModel,
            backupViewModel = backupViewModel,
            appContainer = appContainer,
          )
        }
      }
    }
  }
}

@Composable
private fun DeviceGuardApp(
  viewModel: IntegrityViewModel,
  labViewModel: SecurityLabViewModel,
  aiViewModel: AiStudioViewModel,
  optimizerViewModel: OptimizerViewModel,
  backupViewModel: BackupAndAccountViewModel,
  appContainer: AppContainer,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val labState by labViewModel.uiState.collectAsStateWithLifecycle()
  val malwareHistory by labViewModel.scanHistory.collectAsStateWithLifecycle()
  val savedApkProjects by labViewModel.savedProjects.collectAsStateWithLifecycle()
  val aiState by aiViewModel.uiState.collectAsStateWithLifecycle()
  val aiConversations by aiViewModel.conversations.collectAsStateWithLifecycle()
  val aiMessages by aiViewModel.messages.collectAsStateWithLifecycle()
  val optState by optimizerViewModel.uiState.collectAsStateWithLifecycle()
  val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
  val scanHistory by viewModel.scanHistory.collectAsStateWithLifecycle()
  val completedStepIds by viewModel.completedStepIds.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }
  val palette = LocalIntegrityColors.current

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.onAppResumed()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(Unit) {
    viewModel.messages.collect { message -> snackbarHostState.showSnackbar(message) }
  }
  LaunchedEffect(Unit) {
    labViewModel.messages.collect { message -> snackbarHostState.showSnackbar(message) }
  }
  LaunchedEffect(Unit) {
    if (FeatureFlags.ENABLE_AI_STUDIO) {
      aiViewModel.events.collect { message -> snackbarHostState.showSnackbar(message) }
    }
  }
  LaunchedEffect(Unit) {
    optimizerViewModel.messages.collect { message -> snackbarHostState.showSnackbar(message) }
  }
  LaunchedEffect(userSettings.offlineMode, uiState.currentScan, uiState.careSnapshot) {
    aiViewModel.setOfflineMode(userSettings.offlineMode)
    val scoreText = uiState.currentScan?.let { "Score ${it.score}/100 (${it.verdict.name}, ${it.failCount} fails, ${it.warnCount} warns)" } ?: "No integrity scan yet"
    val careText = uiState.careSnapshot?.let { care ->
      "RAM ${care.memory.usedPercent}%, Battery ${care.battery.levelPercent}% (${care.battery.temperatureC}C), Storage ${care.storage.usedPercent}%"
    } ?: "Care telemetry pending"
    aiViewModel.setLiveDeviceSummary("$scoreText • $careText")
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val isSettingsScreen = currentDestination?.route == ROUTE_SETTINGS
  val hideBottomBar = isSettingsScreen || currentDestination?.route == ROUTE_ROOT
  val issueCount = uiState.priorityIssues.size
  val visibleTabs = remember {
    DeviceGuardTab.entries.filter { !it.requiresAi || FeatureFlags.ENABLE_AI_STUDIO }
  }
  val bottomBarTabs = remember {
    visibleTabs.filter { it.showInBottomBar }
  }
  val tabResetTicks = remember { mutableStateMapOf<DeviceGuardTab, Int>() }

  val navigateToTab: (DeviceGuardTab) -> Unit = { tab ->
    tabResetTicks[tab] = (tabResetTicks[tab] ?: 0) + 1
    when (tab) {
      DeviceGuardTab.CHECKS -> viewModel.selectFilter(CheckFilter.ALL)
      DeviceGuardTab.LAB -> labViewModel.selectTab(LabTab.ZIP_TO_APK)
      else -> Unit
    }
    navController.navigate(tab.route) {
      popUpTo(navController.graph.findStartDestination().id) {
        inclusive = (tab == DeviceGuardTab.VERIFY)
        saveState = false
      }
      launchSingleTop = true
      restoreState = false
    }
  }

  val navigateBack: () -> Unit = {
    if (!navController.popBackStack()) {
      navigateToTab(DeviceGuardTab.VERIFY)
    }
  }

  val openLab: (LabTab) -> Unit = { tab ->
    labViewModel.selectTab(tab)
    navController.navigate(DeviceGuardTab.LAB.route) { launchSingleTop = true }
  }

  var pendingSettingsCategory by remember { mutableStateOf<String?>(null) }

  val openSettings: () -> Unit = {
    pendingSettingsCategory = null
    navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
  }

  val openSettingsCategory: (String) -> Unit = { cat ->
    pendingSettingsCategory = cat
    navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
  }

  val openBackup: () -> Unit = {
    navController.navigate(DeviceGuardTab.BACKUP.route) { launchSingleTop = true }
  }

  val openRootGuide: () -> Unit = {
    navController.navigate(ROUTE_ROOT) { launchSingleTop = true }
  }

  val copiedEvidenceMsg = stringResource(R.string.copied_evidence)
  val copiedCommandMsg = stringResource(R.string.copied_command)

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    ThemedAppBackdrop()

    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useRail && !hideBottomBar) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
          ) {
            bottomBarTabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(tab) },
                icon = {
                  TabIconWithBadge(
                    tab = tab,
                    selected = selected,
                    issueCount = issueCount,
                    badgeColor = if ((uiState.currentScan?.failCount ?: 0) > 0) palette.fail else palette.warn,
                  )
                },
                label = {
                  Text(
                    text = stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .consumeWindowInsets(innerPadding),
      ) {
        if (useRail && !hideBottomBar) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxHeight(),
          ) {
            visibleTabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(tab) },
                icon = {
                  TabIconWithBadge(
                    tab = tab,
                    selected = selected,
                    issueCount = issueCount,
                    badgeColor = if ((uiState.currentScan?.failCount ?: 0) > 0) palette.fail else palette.warn,
                  )
                },
                label = {
                  Text(
                    text = stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = DeviceGuardTab.VERIFY.route,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
          composable(DeviceGuardTab.VERIFY.route) {
            VerifyScreen(
              uiState = uiState,
              onRunScan = viewModel::runDeepScan,
              onDismissRescanPrompt = viewModel::dismissRescanPrompt,
              onOpenChecksWithFilter = { filter: CheckFilter ->
                viewModel.selectFilter(filter)
                navController.navigate(DeviceGuardTab.CHECKS.route) { launchSingleTop = true }
              },
              onOpenRestore = { navigateToTab(DeviceGuardTab.RESTORE) },
              onOpenRootGuide = openRootGuide,
              onOpenApps = { navigateToTab(DeviceGuardTab.APPS) },
              onOpenHistory = {
                navController.navigate(DeviceGuardTab.HISTORY.route) { launchSingleTop = true }
              },
              onOpenSettings = openSettings,
              onOpenBackup = openBackup,
              onOpenSecurityLab = openLab,
              onOpenAiStudio = if (FeatureFlags.ENABLE_AI_STUDIO) {
                { navigateToTab(DeviceGuardTab.AI) }
              } else null,
              onOpenAppBuilder = if (FeatureFlags.ENABLE_AI_STUDIO) {
                {
                  aiViewModel.selectMode(AiStudioMode.APP_BUILDER)
                  navigateToTab(DeviceGuardTab.AI)
                }
              } else null,
              performanceMode = userSettings.performanceMode,
              offlineMode = userSettings.offlineMode,
              onToggleOfflineMode = viewModel::setOfflineMode,
              onCyclePerformanceMode = {
                val modes = PerformanceMode.entries
                val next = modes[(modes.indexOf(userSettings.performanceMode) + 1) % modes.size]
                optimizerViewModel.setPerformanceMode(next)
              },
              onQuickFastOptimize = {
                optimizerViewModel.runOptimization(OptimizerProfile.FAST) {
                  viewModel.refreshDeviceCare()
                }
              },
              onQuickFinderTarget = { target ->
                val aiMode = target.toAiModeOrNull()
                when {
                  aiMode != null -> {
                    aiViewModel.selectMode(aiMode)
                    navigateToTab(DeviceGuardTab.AI)
                  }
                  target == QuickFinderTarget.RUN_DEEP_SCAN -> viewModel.runDeepScan()
                  target == QuickFinderTarget.CHECKS_ALL -> {
                    viewModel.selectFilter(CheckFilter.ALL)
                    navController.navigate(DeviceGuardTab.CHECKS.route) { launchSingleTop = true }
                  }
                  target == QuickFinderTarget.VIRUS_SCANNER -> openLab(LabTab.VIRUS_SCANNER)
                  target == QuickFinderTarget.ZIP_TO_APK -> openLab(LabTab.ZIP_TO_APK)
                  target == QuickFinderTarget.CARE_GAMING -> navigateToTab(DeviceGuardTab.CARE)
                  target == QuickFinderTarget.APPS_MICROG -> navigateToTab(DeviceGuardTab.APPS)
                  target == QuickFinderTarget.RESTORE_PLAYBOOKS -> {
                    navigateToTab(DeviceGuardTab.RESTORE)
                  }
                  target == QuickFinderTarget.ROOT_GUIDE -> openRootGuide()
                  target == QuickFinderTarget.BACKUP_LOCAL -> openBackup()
                  target == QuickFinderTarget.VM_SANDBOX -> navigateToTab(DeviceGuardTab.VM)
                  target == QuickFinderTarget.THEME_STUDIO -> openSettingsCategory("THEME")
                  target == QuickFinderTarget.AUDIT_HISTORY -> {
                    navController.navigate(DeviceGuardTab.HISTORY.route) { launchSingleTop = true }
                  }
                  target == QuickFinderTarget.REPLAY_TOUR -> viewModel.setOnboardingCompleted(false)
                }
              },
              onCopyDeviceSpecs = { specs ->
                viewModel.copyText("DeviceGuard - APK Builder Specs", specs, "Hardware snapshot copied")
              },
              resetTick = tabResetTicks[DeviceGuardTab.VERIFY] ?: 0,
            )
          }
          composable(DeviceGuardTab.CHECKS.route) {
            ChecksScreen(
              uiState = uiState,
              onSelectFilter = viewModel::selectFilter,
              onCopyEvidence = { label, text -> viewModel.copyText(label, text, copiedEvidenceMsg) },
              onFixIssue = { action, pkg ->
                viewModel.executeRemediation(
                  actionType = action,
                  targetPackage = pkg,
                  onNavigateToRestore = { navigateToTab(DeviceGuardTab.RESTORE) },
                )
              },
              onBack = navigateBack,
            )
          }
          composable(DeviceGuardTab.LAB.route) {
            SecurityLabScreen(
              uiState = labState,
              history = malwareHistory,
              savedProjects = savedApkProjects,
              onSelectTab = labViewModel::selectTab,
              onRunDeepVirusScan = labViewModel::runDeepVirusScan,
              onInspectFile = labViewModel::inspectPickedFile,
              onAnalyzeZip = labViewModel::analyzeZipProject,
              onSaveCurrentProject = labViewModel::saveCurrentZipToProjects,
              onLoadSavedProject = labViewModel::loadSavedProject,
              onSendSavedProjectToVm = { project ->
                labViewModel.sendProjectToVm(project, appContainer.vmWorkspaceManager) {
                  navigateToTab(DeviceGuardTab.VM)
                }
              },
              onExportSavedProject = labViewModel::exportSavedProjectToUri,
              onShareSavedProject = labViewModel::shareSavedProject,
              onDeleteSavedProject = labViewModel::deleteSavedProject,
              onSaveBuildKit = labViewModel::exportBuildKitToUri,
              onShareBuildKit = labViewModel::shareBuildKitZip,
              onExtractPrebuiltApk = labViewModel::extractPrebuiltApkFromZip,
              onCompileZipOnGitHub = labViewModel::compileZipOnGitHub,
              onSaveBuiltApk = labViewModel::saveBuiltApkToUri,
              onShareBuiltApk = labViewModel::shareBuiltApk,
              onScanBuiltApk = labViewModel::scanBuiltApkInVirusLab,
              onThreatAction = labViewModel::handleThreatAction,
              onCopyText = labViewModel::copyText,
              onDeleteLog = labViewModel::deleteMalwareLog,
              onClearLogs = labViewModel::clearMalwareLogs,
              onSendThreatToAi = if (FeatureFlags.ENABLE_AI_STUDIO) {
                { summary ->
                  aiViewModel.launchWithContext(
                    mode = AiStudioMode.VIRUS_ANALYST,
                    attachmentLabel = "Virus Scan Report",
                    attachmentBody = summary,
                    suggestedPrompt = "Explain the risk level of these scan results and tell me what I should fix first.",
                  )
                  navigateToTab(DeviceGuardTab.AI)
                }
              } else null,
              onSendZipToAi = if (FeatureFlags.ENABLE_AI_STUDIO) {
                { summary ->
                  aiViewModel.launchWithContext(
                    mode = AiStudioMode.CODE_FIXER,
                    attachmentLabel = "ZIP Project Audit",
                    attachmentBody = summary,
                    suggestedPrompt = "Help me fix the build errors detected in this ZIP and build an APK cleanly.",
                  )
                  navigateToTab(DeviceGuardTab.AI)
                }
              } else null,
              onShareFile = appContainer.remediationExecutor::shareFile,
              onBack = navigateBack,
            )
          }
          composable(DeviceGuardTab.APPS.route) {
            AppsScreen(
              apps = uiState.managedApps,
              microGOverview = uiState.microGOverview,
              completedStepIds = completedStepIds,
              isLoading = uiState.isLoadingApps,
              onRefresh = viewModel::refreshApps,
              onLaunchApp = viewModel::launchApp,
              onOpenAppInfo = { pkg -> viewModel.executeRemediation(RemediationActionType.APP_DETAILS, pkg) },
              onOpenPlayStore = viewModel::openPlayStoreListing,
              onUninstallApp = { pkg -> viewModel.executeRemediation(RemediationActionType.UNINSTALL_PACKAGE, pkg) },
              onOpenBatterySettings = { viewModel.openCareShortcut(CareShortcut.BATTERY) },
              onOpenExternalUrl = viewModel::openExternalUrl,
              onToggleMicroGStep = viewModel::togglePlaybookStep,
              onOpenSettings = openSettings,
              onOpenVirusScanner = { openLab(LabTab.VIRUS_SCANNER) },
              onBack = navigateBack,
              resetTick = tabResetTicks[DeviceGuardTab.APPS] ?: 0,
            )
          }
          composable(DeviceGuardTab.CARE.route) {
            CareScreen(
              snapshot = uiState.careSnapshot,
              isRefreshing = uiState.isRefreshingCare,
              onRefresh = viewModel::refreshDeviceCare,
              onClearCache = viewModel::clearCache,
              onOpenShortcut = viewModel::openCareShortcut,
              onOpenSettings = openSettings,
              userSettings = userSettings,
              optState = optState,
              onSelectPerformanceMode = optimizerViewModel::setPerformanceMode,
              onToggleMaxRefresh = optimizerViewModel::setPreferMaxRefreshRate,
              onSelectRefreshCapHz = optimizerViewModel::setTargetRefreshRateCapHz,
              onToggleSustainedPerformance = optimizerViewModel::setSustainedPerformanceMode,
              onToggleReduceMotion = optimizerViewModel::setReduceMotionEffects,
              onToggleTrimMemory = optimizerViewModel::setTrimMemoryOnOptimize,
              onToggleThermalGuard = optimizerViewModel::setAutoThermalGuard,
              onToggleKeepAwake = optimizerViewModel::setKeepScreenAwake,
              onRunOptimization = { profile ->
                optimizerViewModel.runOptimization(profile) { viewModel.refreshDeviceCare() }
              },
              onRunPingTest = optimizerViewModel::runGamingPingTest,
              onOpenDnd = optimizerViewModel::openDnd,
              onOpenDisplay = optimizerViewModel::openDisplay,
              onOpenDeveloperOptions = optimizerViewModel::openDeveloperOptions,
              onOpenBatterySaver = optimizerViewModel::openBatterySaver,
              onOpenWifi = optimizerViewModel::openWifi,
              onCopySpeedCommands = optimizerViewModel::copySpeedCommands,
              onToggleFpsMeter = optimizerViewModel::toggleFpsMeter,
              onFpsSample = optimizerViewModel::recordFpsSample,
              onRunBenchmark = optimizerViewModel::runBenchmark,
              onBack = navigateBack,
              resetTick = tabResetTicks[DeviceGuardTab.CARE] ?: 0,
            )
          }
          composable(DeviceGuardTab.VM.route) {
            VmLabScreen(
              vmLabEngine = appContainer.vmLabEngine,
              vmWorkspaceManager = appContainer.vmWorkspaceManager,
              vmCommandExecutor = appContainer.vmCommandExecutor,
              offlineMode = userSettings.offlineMode,
              onLaunchApp = viewModel::launchApp,
              onOpenAppInfo = { pkg -> viewModel.executeRemediation(RemediationActionType.APP_DETAILS, pkg) },
              onOpenExternalUrl = viewModel::openExternalUrl,
              onCopyCommand = { label, cmd -> viewModel.copyText(label, cmd, copiedCommandMsg) },
              onOpenSecurityLab = openLab,
              onOpenSettings = openSettings,
              onSendZipToApkLab = { zipFile ->
                labViewModel.analyzeZipProject(android.net.Uri.fromFile(zipFile))
                openLab(LabTab.ZIP_TO_APK)
              },
              onShareFile = { file, mime, subject ->
                appContainer.remediationExecutor.shareFile(file, mime, subject)
              },
              onBack = navigateBack,
              resetTick = tabResetTicks[DeviceGuardTab.VM] ?: 0,
            )
          }
          composable(DeviceGuardTab.RESTORE.route) {
            RestoreScreen(
              uiState = uiState,
              completedStepIds = completedStepIds,
              onExecuteAction = { action, pkg ->
                viewModel.executeRemediation(actionType = action, targetPackage = pkg, onNavigateToRestore = null)
              },
              onSelectPlaybook = viewModel::selectPlaybook,
              onToggleStep = viewModel::togglePlaybookStep,
              onResetPlaybook = viewModel::resetPlaybookProgress,
              onCopyCommand = { cmd -> viewModel.copyText("Restore Command", cmd, copiedCommandMsg) },
              onRunScan = viewModel::runDeepScan,
              onDismissRescanPrompt = viewModel::dismissRescanPrompt,
              onBack = navigateBack,
              onOpenRootGuide = openRootGuide,
              resetTick = tabResetTicks[DeviceGuardTab.RESTORE] ?: 0,
            )
          }
          if (FeatureFlags.ENABLE_AI_STUDIO) {
            composable(DeviceGuardTab.AI.route) {
              AiStudioScreen(
                uiState = aiState,
                conversations = aiConversations,
                messages = aiMessages,
                integrityContextProvider = {
                  uiState.currentScan?.let { appContainer.remediationExecutor.formatTextReport(it, includeSpecs = true) }
                },
                virusContextProvider = labViewModel::latestThreatContext,
                zipContextProvider = labViewModel::latestZipContext,
                onSelectMode = aiViewModel::selectMode,
                onSelectBuildStack = aiViewModel::selectBuildStack,
                onSelectAspect = aiViewModel::selectAspect,
                onDraftChange = aiViewModel::updateDraft,
                onSend = { aiViewModel.sendMessage() },
                onStop = aiViewModel::cancelGeneration,
                onRegenerate = aiViewModel::regenerateLastResponse,
                onNewChat = { aiViewModel.startNewChat() },
                onOpenConversation = aiViewModel::openConversation,
                onRenameConversation = aiViewModel::renameConversation,
                onDeleteConversation = aiViewModel::deleteConversation,
                onClearAllChats = aiViewModel::clearAllChats,
                onSearchChange = aiViewModel::updateSearchQuery,
                onExportCurrentChat = {
                  aiViewModel.exportCurrentChat { subject, md ->
                    viewModel.sharePlainText(subject, md)
                  }
                },
                onAttachImageUri = aiViewModel::attachImageUri,
                onClearPendingImage = aiViewModel::clearPendingImage,
                onAttachContext = aiViewModel::attachContext,
                onClearAttachment = aiViewModel::clearAttachment,
                onSaveImageToGallery = aiViewModel::saveImageToGallery,
                onShareImageFile = appContainer.remediationExecutor::shareFile,
                onSaveGeneratedZip = aiViewModel::exportGeneratedBuildToUri,
                onSaveProjectToLibrary = { file, name ->
                  labViewModel.saveGeneratedFileToProjects(file, name)
                },
                onAuditGeneratedZip = { file ->
                  labViewModel.saveGeneratedFileToProjects(
                    sourceFile = file,
                    displayName = file.nameWithoutExtension.replace('_', ' '),
                  )
                  labViewModel.analyzeZipProject(Uri.fromFile(file))
                  openLab(LabTab.ZIP_TO_APK)
                },
                onUpdateOnlineAiConfig = aiViewModel::updateOnlineAiConfig,
                onCopyText = { text -> viewModel.copyText("DeviceGuard - APK Builder", text, "Copied to clipboard") },
                onShareText = { text -> viewModel.sharePlainText("DeviceGuard - APK Builder", text) },
                onOpenSettings = openSettings,
                onTrainModel = aiViewModel::trainModelOnText,
                onClearCustomTraining = aiViewModel::clearCustomTraining,
                onBack = navigateBack,
                resetTick = tabResetTicks[DeviceGuardTab.AI] ?: 0,
              )
            }
          }
          composable(DeviceGuardTab.BACKUP.route) {
            val backupUiState by backupViewModel.uiState.collectAsStateWithLifecycle()
            BackupScreen(
              uiState = backupUiState,
              onBack = navigateBack,
              onExportAppZipLocal = backupViewModel::exportAppBackupLocally,
              onShareAppBackupZip = backupViewModel::shareAppBackupZip,
              onBackupPhoneFolder = backupViewModel::backupPhoneFolder,
              onSavePendingFolderZip = backupViewModel::savePendingFolderZipToUri,
              onSharePendingFolderZip = backupViewModel::sharePendingFolderZip,
              onRestoreFromLocalZip = backupViewModel::restoreFromLocalZip,
              onSelectCloudProvider = backupViewModel::selectCloudProvider,
              onSaveCloudConfig = backupViewModel::saveCloudConfig,
              onTestCloudConnection = backupViewModel::testCloudConnection,
              onPushCloudBackup = backupViewModel::pushCloudBackup,
              onRestoreFromCloud = backupViewModel::restoreFromCloudBackup,
              onClearCloudCredentials = backupViewModel::clearCloudCredentials,
              onCopyText = { sql -> viewModel.copyText("Supabase SQL", sql, "Supabase SQL copied to clipboard") },
              onDismissBanner = backupViewModel::clearMessages,
            )
          }
          composable(DeviceGuardTab.HISTORY.route) {
            HistoryScreen(
              history = scanHistory,
              hasCurrentScan = uiState.currentScan != null,
              onShareReport = viewModel::shareLatestReport,
              onDeleteScan = viewModel::deleteScan,
              onClearAll = viewModel::clearAllHistory,
              onOpenSettings = openSettings,
              onBack = navigateBack,
            )
          }
          composable(ROUTE_SETTINGS) {
            SettingsScreen(
              settings = userSettings,
              hasCurrentScan = uiState.currentScan != null,
              onBack = navigateBack,
              onSetThemeMode = viewModel::setThemeMode,
              onSetCustomAccent = viewModel::setCustomAccentArgb,
              onSetCustomSecondary = viewModel::setCustomSecondaryArgb,
              onSetCustomBackground = viewModel::setCustomBackgroundArgb,
              onSetCustomSurface = viewModel::setCustomSurfaceArgb,
              onSetCustomGradientEnd = viewModel::setCustomGradientEndArgb,
              onSetBackgroundStyle = viewModel::setBackgroundStyle,
              onSetCornerRadiusStyle = viewModel::setCornerRadiusStyle,
              onSetCardBorderStyle = viewModel::setCardBorderStyle,
              onSetSurfaceOpacity = viewModel::setSurfaceOpacity,
              onSetFontScalePreset = viewModel::setFontScalePreset,
              onSetUiScale = viewModel::setUiScale,
              onSetUseMonospaceHeaders = viewModel::setUseMonospaceHeaders,
              onApplyThemePreset = viewModel::applyThemePreset,
              onResetAllTheme = viewModel::resetAllThemeSettings,
              onSetOfflineMode = viewModel::setOfflineMode,
              onSetPerformanceMode = optimizerViewModel::setPerformanceMode,
              onQuickFastOptimize = {
                optimizerViewModel.runOptimization(OptimizerProfile.FAST) {
                  viewModel.refreshDeviceCare()
                }
              },
              onOpenWifiSettings = { viewModel.openCareShortcut(CareShortcut.WIRELESS) },
              onSetAutoScan = viewModel::setAutoScanOnLaunch,
              onSetScanDepth = viewModel::setScanDepth,
              onSetRescanPrompt = viewModel::setAutoRescanPrompt,
              onSetIncludeSpecs = viewModel::setIncludeSpecsInReport,
              onSetRetentionLimit = viewModel::setHistoryRetentionLimit,
              onShareReport = viewModel::shareLatestReport,
              onClearCache = viewModel::clearCache,
              onResetChecklists = viewModel::resetAllPlaybookProgress,
              onClearHistory = viewModel::clearAllHistory,
              onOpenBackup = openBackup,
              onOpenRestore = { navigateToTab(DeviceGuardTab.RESTORE) },
              onOpenRootGuide = openRootGuide,
              onReplayOnboarding = {
                viewModel.setOnboardingCompleted(false)
                navigateBack()
              },
              initialCategoryName = pendingSettingsCategory,
            )
          }
          composable(ROUTE_ROOT) {
            RootGuideScreen(
              onBack = navigateBack,
              onCopyCommand = { cmd -> viewModel.copyText("Root Command", cmd, copiedCommandMsg) },
              onOpenDeveloperSettings = optimizerViewModel::openDeveloperOptions,
              onOpenRestorePlaybooks = { navigateToTab(DeviceGuardTab.RESTORE) },
              onOpenBackup = openBackup,
            )
          }
        }
      }
    }

    AnimatedVisibility(
      visible = !userSettings.hasCompletedOnboarding,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      OnboardingTourOverlay(
        userSettings = userSettings,
        onApplyThemePreset = viewModel::applyThemePreset,
        onToggleOfflineMode = viewModel::setOfflineMode,
        onToggleAutoScan = viewModel::setAutoScanOnLaunch,
        onFinish = { destination ->
          viewModel.setOnboardingCompleted(true)
          when (destination) {
            "vm" -> navigateToTab(DeviceGuardTab.VM)
            "ai" -> navigateToTab(DeviceGuardTab.AI)
            "builder" -> {
              aiViewModel.selectMode(AiStudioMode.APP_BUILDER)
              navigateToTab(DeviceGuardTab.AI)
            }
            "zip2apk" -> openLab(LabTab.ZIP_TO_APK)
            "theme" -> openSettingsCategory("THEME")
            else -> viewModel.runDeepScan()
          }
        },
      )
    }
  }
}

@Composable
private fun TabIconWithBadge(
  tab: DeviceGuardTab,
  selected: Boolean,
  issueCount: Int,
  badgeColor: Color,
) {
  val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
  val desc = stringResource(tab.labelRes)
  if (tab == DeviceGuardTab.RESTORE && issueCount > 0) {
    BadgedBox(
      badge = {
        Badge(containerColor = badgeColor) {
          Text(issueCount.coerceAtMost(9).toString())
        }
      }
    ) {
      Icon(imageVector = icon, contentDescription = desc)
    }
  } else {
    Icon(imageVector = icon, contentDescription = desc)
  }
}
