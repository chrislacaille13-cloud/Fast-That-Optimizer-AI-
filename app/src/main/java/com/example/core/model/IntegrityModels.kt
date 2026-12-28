package com.example.core.model

enum class CheckStatus(val label: String) {
  PASS("PASS"),
  WARN("WARN"),
  FAIL("FAIL"),
  INFO("INFO"),
}

enum class CheckCategory(val label: String) {
  ROOT("Root"),
  SYSTEM("System"),
  HARDWARE("Hardware"),
  HYGIENE("Hygiene"),
}

enum class OverallVerdict {
  VERIFIED,
  CAUTION,
  COMPROMISED,
}

enum class RemediationActionType {
  NONE,
  OPEN_DEVELOPER_OPTIONS,
  OPEN_SECURITY_SETTINGS,
  SET_SCREEN_LOCK,
  OPEN_SYSTEM_UPDATE,
  UNINSTALL_PACKAGE,
  APP_DETAILS,
  RESET_APP_KEYSTORE,
  CLEAR_APP_CACHE,
  OPEN_FACTORY_RESET,
  OPEN_PLAY_PROTECT,
  VIEW_OEM_PLAYBOOK,
}

data class IntegrityCheckResult(
  val id: String,
  val title: String,
  val category: CheckCategory,
  val status: CheckStatus,
  val weight: Int,
  val summary: String,
  val evidence: String,
  val remediationHint: String,
  val actionType: RemediationActionType = RemediationActionType.NONE,
  val targetPackages: List<String> = emptyList(),
  val durationMs: Long = 0L,
)

data class DeviceProfile(
  val manufacturer: String,
  val brand: String,
  val model: String,
  val device: String,
  val androidVersion: String,
  val sdkInt: Int,
  val securityPatch: String,
  val buildTags: String,
  val buildType: String,
  val fingerprint: String,
  val hardware: String,
  val bootloader: String,
  val verifiedBootState: String,
  val isEmulator: Boolean,
  val keystoreLevel: String,
)

data class IntegrityScanResult(
  val timestampMillis: Long,
  val score: Int,
  val verdict: OverallVerdict,
  val checks: List<IntegrityCheckResult>,
  val profile: DeviceProfile,
  val passCount: Int,
  val warnCount: Int,
  val failCount: Int,
  val infoCount: Int,
  val rootSignalsFound: Int,
  val durationMs: Long,
)

data class PlaybookStep(
  val id: String,
  val title: String,
  val description: String,
  val command: String? = null,
  val warning: String? = null,
)

data class OemPlaybook(
  val id: String,
  val displayName: String,
  val toolName: String,
  val summary: String,
  val wipeWarning: String,
  val steps: List<PlaybookStep>,
)

data class ScanProgress(
  val completedCount: Int,
  val totalCount: Int,
  val currentCheckTitle: String,
  val partialResults: List<IntegrityCheckResult>,
)
