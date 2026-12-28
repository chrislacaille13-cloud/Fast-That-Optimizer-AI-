package com.example.data

import com.example.core.model.CheckCategory
import com.example.core.model.CheckStatus
import com.example.core.model.IntegrityCheckResult
import com.example.core.model.IntegrityScanResult
import com.example.core.model.OverallVerdict
import com.example.core.model.RemediationActionType
import com.example.data.local.ChecklistStepStateEntity
import com.example.data.local.DeviceGuardDao
import com.example.data.local.ScanRecordEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

data class SavedScanSummary(
  val id: Long,
  val timestampMillis: Long,
  val score: Int,
  val verdict: OverallVerdict,
  val passCount: Int,
  val warnCount: Int,
  val failCount: Int,
  val infoCount: Int,
  val rootSignalsFound: Int,
  val durationMs: Long,
  val deviceLabel: String,
  val androidRelease: String,
  val securityPatch: String,
  val verifiedBootState: String,
  val keystoreLevel: String,
  val checks: List<IntegrityCheckResult>,
)

class DeviceGuardRepository(private val dao: DeviceGuardDao) {

  val scanHistory: Flow<List<SavedScanSummary>> = dao.observeAllScans().map { rows ->
    rows.map(::toSavedSummary)
  }

  val completedStepIds: Flow<Set<String>> = dao.observeChecklistStates().map { rows ->
    rows.filter { it.isCompleted }.map { it.stepId }.toSet()
  }

  suspend fun saveScan(result: IntegrityScanResult): Long {
    val entity = ScanRecordEntity(
      timestampMillis = result.timestampMillis,
      score = result.score,
      verdict = result.verdict.name,
      passCount = result.passCount,
      warnCount = result.warnCount,
      failCount = result.failCount,
      infoCount = result.infoCount,
      rootSignalsFound = result.rootSignalsFound,
      durationMs = result.durationMs,
      deviceLabel = "${result.profile.manufacturer} ${result.profile.model}",
      androidRelease = "Android ${result.profile.androidVersion} (API ${result.profile.sdkInt})",
      securityPatch = result.profile.securityPatch,
      verifiedBootState = result.profile.verifiedBootState,
      keystoreLevel = result.profile.keystoreLevel,
      checksJson = serializeChecks(result.checks),
    )
    return dao.insertScan(entity)
  }

  suspend fun deleteScan(id: Long) = dao.deleteScanById(id)

  suspend fun clearAllScans() = dao.clearAllScans()

  suspend fun setStepCompleted(stepId: String, completed: Boolean) {
    dao.upsertChecklistState(
      ChecklistStepStateEntity(
        stepId = stepId,
        isCompleted = completed,
        updatedAt = System.currentTimeMillis(),
      )
    )
  }

  suspend fun resetSteps(stepIds: List<String>) {
    if (stepIds.isNotEmpty()) dao.deleteChecklistStates(stepIds)
  }

  private fun toSavedSummary(entity: ScanRecordEntity): SavedScanSummary = SavedScanSummary(
    id = entity.id,
    timestampMillis = entity.timestampMillis,
    score = entity.score,
    verdict = runCatching { OverallVerdict.valueOf(entity.verdict) }.getOrDefault(OverallVerdict.CAUTION),
    passCount = entity.passCount,
    warnCount = entity.warnCount,
    failCount = entity.failCount,
    infoCount = entity.infoCount,
    rootSignalsFound = entity.rootSignalsFound,
    durationMs = entity.durationMs,
    deviceLabel = entity.deviceLabel,
    androidRelease = entity.androidRelease,
    securityPatch = entity.securityPatch,
    verifiedBootState = entity.verifiedBootState,
    keystoreLevel = entity.keystoreLevel,
    checks = deserializeChecks(entity.checksJson),
  )

  private fun serializeChecks(checks: List<IntegrityCheckResult>): String {
    val array = JSONArray()
    checks.forEach { c ->
      val pkgArray = JSONArray()
      c.targetPackages.forEach { pkgArray.put(it) }
      array.put(
        JSONObject().apply {
          put("id", c.id)
          put("title", c.title)
          put("category", c.category.name)
          put("status", c.status.name)
          put("weight", c.weight)
          put("summary", c.summary)
          put("evidence", c.evidence)
          put("remediationHint", c.remediationHint)
          put("actionType", c.actionType.name)
          put("targetPackages", pkgArray)
          put("durationMs", c.durationMs)
        }
      )
    }
    return array.toString()
  }

  private fun deserializeChecks(json: String): List<IntegrityCheckResult> {
    if (json.isBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(json)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.getJSONObject(i)
          val pkgs = mutableListOf<String>()
          val pkgArray = obj.optJSONArray("targetPackages")
          if (pkgArray != null) {
            for (j in 0 until pkgArray.length()) {
              pkgs.add(pkgArray.getString(j))
            }
          }
          add(
            IntegrityCheckResult(
              id = obj.getString("id"),
              title = obj.getString("title"),
              category = runCatching { CheckCategory.valueOf(obj.getString("category")) }
                .getOrDefault(CheckCategory.SYSTEM),
              status = runCatching { CheckStatus.valueOf(obj.getString("status")) }
                .getOrDefault(CheckStatus.INFO),
              weight = obj.optInt("weight", 0),
              summary = obj.optString("summary"),
              evidence = obj.optString("evidence"),
              remediationHint = obj.optString("remediationHint"),
              actionType = runCatching { RemediationActionType.valueOf(obj.optString("actionType")) }
                .getOrDefault(RemediationActionType.NONE),
              targetPackages = pkgs,
              durationMs = obj.optLong("durationMs", 0L),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }
}
