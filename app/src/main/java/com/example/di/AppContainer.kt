package com.example.di

import android.content.Context
import com.example.core.ai.OfflineAiEngine
import com.example.core.ai.OfflineAppProjectBuilder
import com.example.core.ai.OnlineAiClient
import com.example.core.apps.AppManagerInspector
import com.example.core.backup.CloudSyncClient
import com.example.core.backup.LocalBackupManager
import com.example.core.benchmark.PerformanceBenchmarkEngine
import com.example.core.builder.GitHubCloudApkBuilder
import com.example.core.builder.SavedApkProjectRepository
import com.example.core.builder.ZipProjectAnalyzer
import com.example.core.care.DeviceCareMonitor
import com.example.core.optimizer.OptimizerEngine
import com.example.core.scanner.IntegrityScannerEngine
import com.example.core.scanner.RemediationExecutor
import com.example.core.security.MalwareScannerEngine
import com.example.core.vm.VmCommandExecutor
import com.example.core.vm.VmLabEngine
import com.example.core.vm.VmWorkspaceManager
import com.example.data.DeviceGuardRepository
import com.example.data.SecurityAndAiRepository
import com.example.data.UserPreferencesRepository
import com.example.data.local.DeviceGuardDatabase

class AppContainer(context: Context) {
  private val appContext = context.applicationContext
  private val database: DeviceGuardDatabase = DeviceGuardDatabase.getInstance(appContext)
  val repository: DeviceGuardRepository = DeviceGuardRepository(database.deviceGuardDao())
  val securityAndAiRepository: SecurityAndAiRepository = SecurityAndAiRepository(database.deviceGuardDao())
  val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
  val localBackupManager: LocalBackupManager = LocalBackupManager(
    context = appContext,
    dao = database.deviceGuardDao(),
    preferencesRepository = preferencesRepository,
  )
  val cloudSyncClient: CloudSyncClient = CloudSyncClient()
  val scannerEngine: IntegrityScannerEngine = IntegrityScannerEngine(appContext)
  val malwareScannerEngine: MalwareScannerEngine = MalwareScannerEngine(appContext)
  val zipProjectAnalyzer: ZipProjectAnalyzer = ZipProjectAnalyzer(appContext)
  val gitHubCloudApkBuilder: GitHubCloudApkBuilder = GitHubCloudApkBuilder(appContext)
  val savedApkProjectRepository: SavedApkProjectRepository = SavedApkProjectRepository(appContext)
  val optimizerEngine: OptimizerEngine = OptimizerEngine(appContext)
  val benchmarkEngine: PerformanceBenchmarkEngine = PerformanceBenchmarkEngine(appContext)
  val deviceCareMonitor: DeviceCareMonitor = DeviceCareMonitor(appContext)
  val appManagerInspector: AppManagerInspector = AppManagerInspector(appContext)
  val remediationExecutor: RemediationExecutor = RemediationExecutor(appContext)
  val vmLabEngine: VmLabEngine = VmLabEngine(appContext)
  val vmWorkspaceManager: VmWorkspaceManager = VmWorkspaceManager(appContext)
  val vmCommandExecutor: VmCommandExecutor = VmCommandExecutor(
    context = appContext,
    workspaceManager = vmWorkspaceManager,
    vmLabEngine = vmLabEngine,
  )
  val offlineAiEngine: OfflineAiEngine = OfflineAiEngine(appContext)
  val appProjectBuilder: OfflineAppProjectBuilder = OfflineAppProjectBuilder(appContext)
  val onlineAiClient: OnlineAiClient = OnlineAiClient()
}
