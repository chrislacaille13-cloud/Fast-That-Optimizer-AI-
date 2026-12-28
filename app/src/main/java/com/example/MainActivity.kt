package com.example

import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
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
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.auth.GoogleAuthHelper
import com.example.core.auth.LocalAccount
import com.example.core.firebase.configureAppCheck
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
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.CareScreen
import com.example.ui.screens.ChecksScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.RestoreScreen
import com.example.ui.screens.SecurityLabScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VerifyScreen
import com.example.ui.theme.DeviceGuardTheme
import com.example.ui.theme.LocalFastHomeMode
import com.example.ui.theme.LocalIntegrityColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private const val ROUTE_SETTINGS = "settings"

private enum class DeviceGuardTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
  val showInBottomBar: Boolean,
) {
  VERIFY("verify", R.string.nav_verify, Icons.Filled.VerifiedUser, Icons.Outlined.VerifiedUser, "nav_verify", true),
  CHECKS("checks", R.string.nav_checks, Icons.Filled.Checklist, Icons.Outlined.Checklist, "nav_checks", false),
  LAB("lab", R.string.nav_lab, Icons.Filled.BugReport, Icons.Outlined.BugReport, "nav_lab", false),
  APPS("apps", R.string.nav_apps, Icons.Filled.Apps, Icons.Outlined.Apps, "nav_apps", true),
  CARE("care", R.string.nav_care, Icons.Filled.HealthAndSafety, Icons.Outlined.HealthAndSafety, "nav_care", true),
  RESTORE("restore", R.string.nav_restore, Icons.Filled.Build, Icons.Outlined.Build, "nav_restore", true),
  AI("ai", R.string.nav_ai, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai", true),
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
      repository = appContainer.securityAndAiRepository,
      remediation = appContainer.remediationExecutor,
    )
  }

  private val aiViewModel: AiStudioViewModel by viewModels {
    AiStudioViewModel.Factory(
      application = application,
      repository = appContainer.securityAndAiRepository,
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
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()

      // Real window performance tuning: keep screen awake in Gaming & request max supported Hz refresh rate.
      LaunchedEffect(userSettings.performanceMode, userSettings.preferMaxRefreshRate, userSettings.keepScreenAwakeInGaming) {
        val keepAwake = userSettings.performanceMode == PerformanceMode.GAMING && userSettings.keepScreenAwakeInGaming
        if (keepAwake) {
          window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
          window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val preferMax = userSettings.preferMaxRefreshRate || userSettings.performanceMode == PerformanceMode.GAMING
        val dm = getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val modes = display?.supportedModes.orEmpty()
        val bestMode = if (preferMax) modes.maxByOrNull { it.refreshRate } else null
        val params = window.attributes
        params.preferredDisplayModeId = bestMode?.modeId ?: 0
        window.attributes = params
      }

      val customAccent = userSettings.customAccentArgb?.let { Color(it.toInt()) }
      val context = LocalContext.current
      val isFirebaseReady = remember {
        runCatching { com.google.firebase.FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
      }
      var currentUser by remember {
        mutableStateOf<FirebaseUser?>(
          if (isFirebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        )
      }
      val localAccount by appContainer.localAccountManager.activeAccount
        .collectAsStateWithLifecycle(initialValue = null)
      var skipLogin by rememberSaveable { mutableStateOf(false) }
      val scope = rememberCoroutineScope()

      DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) return@DisposableEffect onDispose {}
        val listener = FirebaseAuth.AuthStateListener { auth ->
          currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
      }

      LaunchedEffect(isFirebaseReady) {
        if (isFirebaseReady && currentUser == null) {
          GoogleAuthHelper.attemptAutoSignIn(context)?.let { user ->
            currentUser = user
          }
        }
      }

      CompositionLocalProvider(LocalFastHomeMode provides userSettings.isFastHomeActive) {
        DeviceGuardTheme(
          themeMode = userSettings.themeMode,
          customAccentColor = customAccent,
        ) {
          val signedInUser = currentUser
          val activeLocal = localAccount
          if (signedInUser == null && activeLocal == null && !skipLogin) {
            AuthScreen(
              localAccountManager = appContainer.localAccountManager,
              isGoogleAvailable = isFirebaseReady,
              onSignedIn = { user ->
                currentUser = user
                skipLogin = false
              },
              onLocalSignedIn = {
                skipLogin = false
              },
              onSkip = { skipLogin = true },
            )
          } else {
            val sessionKey = signedInUser?.uid ?: activeLocal?.let { "local:${it.identifier}" } ?: "guest"
            key(sessionKey) {
              val backupViewModel: BackupAndAccountViewModel = viewModel(
                key = sessionKey,
                factory = BackupAndAccountViewModel.Factory(
                  cloudBackupRepository = appContainer.cloudBackupRepository,
                  localBackupManager = appContainer.localBackupManager,
                  remediationExecutor = appContainer.remediationExecutor,
                ),
              )
              DeviceGuardApp(
                currentUser = signedInUser,
                localAccount = activeLocal,
                isGoogleAvailable = isFirebaseReady,
                onRequestSignIn = { skipLogin = false },
                onSignOut = {
                  scope.launch {
                    if (isFirebaseReady) {
                      GoogleAuthHelper.signOut(context)
                    }
                    appContainer.localAccountManager.signOut()
                    currentUser = null
                    skipLogin = false
                  }
                },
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
  }
}

@Composable
private fun DeviceGuardApp(
  currentUser: FirebaseUser?,
  localAccount: LocalAccount?,
  isGoogleAvailable: Boolean,
  onRequestSignIn: () -> Unit,
  onSignOut: () -> Unit,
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
    aiViewModel.events.collect { message -> snackbarHostState.showSnackbar(message) }
  }
  LaunchedEffect(Unit) {
    optimizerViewModel.messages.collect { message -> snackbarHostState.showSnackbar(message) }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val isSettingsScreen = currentDestination?.route == ROUTE_SETTINGS
  val issueCount = uiState.priorityIssues.size
  val bottomBarTabs = remember { DeviceGuardTab.entries.filter { it.showInBottomBar } }
  val tabResetTicks = remember { mutableStateMapOf<DeviceGuardTab, Int>() }

  val navigateToTab: (DeviceGuardTab) -> Unit = { tab ->
    tabResetTicks[tab] = (tabResetTicks[tab] ?: 0) + 1
    when (tab) {
      DeviceGuardTab.CHECKS -> viewModel.selectFilter(CheckFilter.ALL)
      DeviceGuardTab.LAB -> labViewModel.selectTab(LabTab.VIRUS_SCANNER)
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

  val openSettings: () -> Unit = {
    navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
  }

  val openBackup: () -> Unit = {
    navController.navigate(DeviceGuardTab.BACKUP.route) { launchSingleTop = true }
  }

  val copiedEvidenceMsg = stringResource(R.string.copied_evidence)
  val copiedCommandMsg = stringResource(R.string.copied_command)

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useRail && !isSettingsScreen) {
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
        if (useRail && !isSettingsScreen) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxHeight(),
          ) {
            DeviceGuardTab.entries.forEach { tab ->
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
              onOpenHistory = {
                navController.navigate(DeviceGuardTab.HISTORY.route) { launchSingleTop = true }
              },
              onOpenSettings = openSettings,
              onOpenBackup = openBackup,
              onOpenSecurityLab = openLab,
              performanceMode = userSettings.performanceMode,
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
              onSelectTab = labViewModel::selectTab,
              onRunDeepVirusScan = labViewModel::runDeepVirusScan,
              onInspectFile = labViewModel::inspectPickedFile,
              onAnalyzeZip = labViewModel::analyzeZipProject,
              onSaveBuildKit = labViewModel::exportBuildKitToUri,
              onShareBuildKit = labViewModel::shareBuildKitZip,
              onThreatAction = labViewModel::handleThreatAction,
              onCopyText = labViewModel::copyText,
              onDeleteLog = labViewModel::deleteMalwareLog,
              onClearLogs = labViewModel::clearMalwareLogs,
              onSendThreatToAi = { summary ->
                aiViewModel.launchWithContext(
                  mode = AiStudioMode.VIRUS_ANALYST,
                  attachmentLabel = "Virus Scan Report",
                  attachmentBody = summary,
                  suggestedPrompt = "Explain the risk level of these scan results and tell me what I should fix first.",
                )
                navigateToTab(DeviceGuardTab.AI)
              },
              onSendZipToAi = { summary ->
                aiViewModel.launchWithContext(
                  mode = AiStudioMode.CODE_FIXER,
                  attachmentLabel = "ZIP Project Audit",
                  attachmentBody = summary,
                  suggestedPrompt = "Help me fix the build errors detected in this ZIP and build an APK cleanly.",
                )
                navigateToTab(DeviceGuardTab.AI)
              },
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
              resetTick = tabResetTicks[DeviceGuardTab.RESTORE] ?: 0,
            )
          }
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
              onCopyText = { text -> viewModel.copyText("Fast-Test Optimizer (AI)", text, "Copied to clipboard") },
              onShareText = { text -> viewModel.sharePlainText("Fast-Test Optimizer (AI)", text) },
              onOpenSettings = openSettings,
              onBack = navigateBack,
              resetTick = tabResetTicks[DeviceGuardTab.AI] ?: 0,
            )
          }
          composable(DeviceGuardTab.BACKUP.route) {
            val backupUiState by backupViewModel.uiState.collectAsStateWithLifecycle()
            val cloudBackupsState by backupViewModel.cloudBackupsState.collectAsStateWithLifecycle()
            BackupScreen(
              currentUser = currentUser,
              localAccount = localAccount,
              isGoogleAvailable = isGoogleAvailable,
              uiState = backupUiState,
              cloudState = cloudBackupsState,
              onBack = navigateBack,
              onSignInClick = onRequestSignIn,
              onSignOut = onSignOut,
              onBackupToGoogleAccount = backupViewModel::backupAppToGoogleAccount,
              onRestoreCloudBackup = backupViewModel::restoreFromCloudBackup,
              onDeleteCloudBackup = backupViewModel::deleteCloudBackup,
              onExportAppZipLocal = backupViewModel::exportAppBackupLocally,
              onShareAppBackupToDrive = backupViewModel::shareAppBackupToCloudDrive,
              onBackupPhoneFolder = backupViewModel::backupPhoneFolder,
              onSavePendingFolderZip = backupViewModel::savePendingFolderZipToUri,
              onSharePendingFolderZip = backupViewModel::sharePendingFolderZipToCloud,
              onRestoreFromLocalZip = backupViewModel::restoreFromLocalZip,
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
            )
          }
        }
      }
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
