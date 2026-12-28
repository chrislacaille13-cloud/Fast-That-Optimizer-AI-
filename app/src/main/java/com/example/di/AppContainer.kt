package com.example.di

import android.content.Context
import com.example.core.apps.AppManagerInspector
import com.example.core.auth.LocalAccountManager
import com.example.core.backup.LocalBackupManager
import com.example.core.benchmark.PerformanceBenchmarkEngine
import com.example.core.builder.ZipProjectAnalyzer
import com.example.core.care.DeviceCareMonitor
import com.example.core.optimizer.OptimizerEngine
import com.example.core.scanner.IntegrityScannerEngine
import com.example.core.scanner.RemediationExecutor
import com.example.core.security.MalwareScannerEngine
import com.example.data.DeviceGuardRepository
import com.example.data.SecurityAndAiRepository
import com.example.data.UserPreferencesRepository
import com.example.data.cloud.CloudBackupRepository
import com.example.data.local.DeviceGuardDatabase

class AppContainer(context: Context) {
  private val appContext = context.applicationContext
  private val database: DeviceGuardDatabase = DeviceGuardDatabase.getInstance(appContext)
  val repository: DeviceGuardRepository = DeviceGuardRepository(database.deviceGuardDao())
  val securityAndAiRepository: SecurityAndAiRepository = SecurityAndAiRepository(database.deviceGuardDao())
  val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
  val localAccountManager: LocalAccountManager = LocalAccountManager(appContext)
  val cloudBackupRepository: CloudBackupRepository = CloudBackupRepository(appContext)
  val localBackupManager: LocalBackupManager = LocalBackupManager(
    context = appContext,
    dao = database.deviceGuardDao(),
    preferencesRepository = preferencesRepository,
  )
  val scannerEngine: IntegrityScannerEngine = IntegrityScannerEngine(appContext)
  val malwareScannerEngine: MalwareScannerEngine = MalwareScannerEngine(appContext)
  val zipProjectAnalyzer: ZipProjectAnalyzer = ZipProjectAnalyzer(appContext)
  val optimizerEngine: OptimizerEngine = OptimizerEngine(appContext)
  val benchmarkEngine: PerformanceBenchmarkEngine = PerformanceBenchmarkEngine(appContext)
  val deviceCareMonitor: DeviceCareMonitor = DeviceCareMonitor(appContext)
  val appManagerInspector: AppManagerInspector = AppManagerInspector(appContext)
  val remediationExecutor: RemediationExecutor = RemediationExecutor(appContext)
}
