package com.example.core.backup

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import com.example.BuildConfig
import com.example.data.BackgroundStyle
import com.example.data.CardBorderStyle
import com.example.data.CornerRadiusStyle
import com.example.data.FontScalePreset
import com.example.data.PerformanceMode
import com.example.data.ScanDepth
import com.example.data.ThemeMode
import com.example.data.UserPreferencesRepository
import com.example.data.UserSettings
import com.example.data.local.AiConversationEntity
import com.example.data.local.AiMessageEntity
import com.example.data.local.ChecklistStepStateEntity
import com.example.data.local.DeviceGuardDao
import com.example.data.local.MalwareScanEntity
import com.example.data.local.ScanRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupPayloadBundle(
  val json: String,
  val checksumSha256: String,
  val scanCount: Int,
  val malwareLogCount: Int,
  val chatCount: Int,
  val checklistCount: Int,
  val sizeBytes: Int,
)

data class RestoreSummary(
  val scansRestored: Int,
  val malwareLogsRestored: Int,
  val checklistRestored: Int,
  val chatsRestored: Int,
  val messagesRestored: Int,
  val preferencesRestored: Boolean,
  val verifiedChecksum: Boolean,
)

data class FolderBackupResult(
  val fileCount: Int,
  val totalBytes: Long,
  val checksumSha256: String,
  val zipFile: File,
)

class LocalBackupManager(
  private val context: Context,
  private val dao: DeviceGuardDao,
  private val preferencesRepository: UserPreferencesRepository,
) {

  companion object {
    private const val BACKUP_FORMAT_VERSION = 1
    private const val MAX_CLOUD_BYTES = 850_000
    private const val MAX_FOLDER_FILES = 350
    private const val MAX_SINGLE_FILE_BYTES = 25L * 1024L * 1024L // 25 MB per file cap
    private const val MAX_TOTAL_FOLDER_BYTES = 250L * 1024L * 1024L // 250 MB ZIP safety cap
    private const val APP_SNAPSHOT_ENTRY = "deviceguard_apk_builder_app_backup.json"
    private const val LEGACY_VM_AI_ENTRY = "deviceguard_vm_ai_app_backup.json"
    private const val LEGACY_PULSECORE_ENTRY = "pulsecore_studio_app_backup.json"
    private const val LEGACY_APP_SNAPSHOT_ENTRY = "fast_test_optimizer_app_backup.json"
    private const val MANIFEST_ENTRY = "backup_manifest.json"
  }

  /**
   * Builds a complete JSON snapshot of the app's local Room database and DataStore settings.
   * When [forCloud] is true, trims oldest records if needed so UTF-8 size stays under 850 KB
   * (safe inside Firestore's 1 MB document limit and our 900 KB security rule cap).
   */
  suspend fun buildAppBackupBundle(forCloud: Boolean = false): BackupPayloadBundle =
    withContext(Dispatchers.IO) {
      val settings = preferencesRepository.userSettings.first()
      var scans = dao.getAllScansOnce()
      var malwareLogs = dao.getAllMalwareScansOnce()
      val checklist = dao.getAllChecklistStatesOnce()
      var conversations = dao.getAllConversationsOnce()
      var messages = dao.getAllMessagesOnce()

      fun buildJson(): String {
        val root = JSONObject().apply {
          put("formatVersion", BACKUP_FORMAT_VERSION)
          put("appName", "DeviceGuard - APK Builder")
          put("appVersion", BuildConfig.VERSION_NAME)
          put("createdAtMillis", System.currentTimeMillis())
          put("deviceLabel", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
          put("settings", settingsToJson(settings))
          put("scans", scansToJson(scans))
          put("malwareLogs", malwareToJson(malwareLogs))
          put("checklist", checklistToJson(checklist))
          put("conversations", conversationsToJson(conversations))
          put("messages", messagesToJson(messages))
        }
        return root.toString()
      }

      var json = buildJson()
      if (forCloud && json.toByteArray(Charsets.UTF_8).size > MAX_CLOUD_BYTES) {
        // Trim largest historical arrays gracefully, preserving recent items and all settings/checklists
        while (json.toByteArray(Charsets.UTF_8).size > MAX_CLOUD_BYTES) {
          when {
            messages.size > 40 -> messages = messages.takeLast((messages.size * 2) / 3)
            scans.size > 10 -> scans = scans.take((scans.size * 2) / 3)
            malwareLogs.size > 10 -> malwareLogs = malwareLogs.take((malwareLogs.size * 2) / 3)
            conversations.size > 5 -> {
              conversations = conversations.take((conversations.size * 2) / 3)
              val keepIds = conversations.map { it.id }.toSet()
              messages = messages.filter { it.conversationId in keepIds }
            }
            else -> break
          }
          json = buildJson()
        }
      }

      val bytes = json.toByteArray(Charsets.UTF_8)
      val checksum = sha256Hex(bytes)
      BackupPayloadBundle(
        json = json,
        checksumSha256 = checksum,
        scanCount = scans.size,
        malwareLogCount = malwareLogs.size,
        chatCount = conversations.size,
        checklistCount = checklist.size,
        sizeBytes = bytes.size,
      )
    }

  suspend fun writeAppBackupZipToUri(destUri: Uri): Result<BackupPayloadBundle> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bundle = buildAppBackupBundle(forCloud = false)
        val out = context.contentResolver.openOutputStream(destUri)
          ?: throw IllegalStateException("Could not open destination file for writing.")
        out.use { rawOut ->
          ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
            writeAppSnapshotEntries(zos, bundle)
          }
        }
        bundle
      }
    }

  suspend fun createShareableAppBackupZip(): Result<Pair<File, BackupPayloadBundle>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bundle = buildAppBackupBundle(forCloud = false)
        val dir = File(context.cacheDir, "shared_backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "DeviceGuard_APK_Builder_Backup_$stamp.zip")
        ZipOutputStream(BufferedOutputStream(FileOutputStream(file))).use { zos ->
          writeAppSnapshotEntries(zos, bundle)
        }
        file to bundle
      }
    }

  private fun writeAppSnapshotEntries(zos: ZipOutputStream, bundle: BackupPayloadBundle) {
    val payloadBytes = bundle.json.toByteArray(Charsets.UTF_8)
    val manifest = JSONObject().apply {
      put("formatVersion", BACKUP_FORMAT_VERSION)
      put("type", "APP_FULL_BACKUP")
      put("appName", "DeviceGuard - APK Builder")
      put("appVersion", BuildConfig.VERSION_NAME)
      put("createdAtMillis", System.currentTimeMillis())
      put("deviceLabel", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
      put("checksumSha256", bundle.checksumSha256)
      put("scanCount", bundle.scanCount)
      put("malwareLogCount", bundle.malwareLogCount)
      put("chatCount", bundle.chatCount)
      put("checklistCount", bundle.checklistCount)
      put("sizeBytes", bundle.sizeBytes)
      put("note", "Restore inside DeviceGuard - APK Builder -> Local Backup.")
    }.toString(2).toByteArray(Charsets.UTF_8)

    zos.putNextEntry(ZipEntry(MANIFEST_ENTRY))
    zos.write(manifest)
    zos.closeEntry()

    zos.putNextEntry(ZipEntry(APP_SNAPSHOT_ENTRY))
    zos.write(payloadBytes)
    zos.closeEntry()
  }

  /**
   * Streams a user-chosen Storage Access Framework folder into a timestamped backup ZIP
   * (zero broad storage permissions required). Includes a JSON manifest and SHA-256 checksums.
   * Note: Android's sandbox forbids accessing other apps' private /data/data without root.
   */
  suspend fun createFolderBackupZip(treeUri: Uri): Result<FolderBackupResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootName = queryDisplayName(treeUri, rootDocId) ?: "Selected Folder"

        val dir = File(context.cacheDir, "shared_backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val zipFile = File(dir, "DeviceGuard_APK_Builder_PhoneFolder_$stamp.zip")

        var fileCount = 0
        var totalBytes = 0L
        val entriesManifest = JSONArray()

        val appBundle = buildAppBackupBundle(forCloud = false)

        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
          // Include app snapshot inside the phone folder backup as well
          zos.putNextEntry(ZipEntry("app_backup/$APP_SNAPSHOT_ENTRY"))
          zos.write(appBundle.json.toByteArray(Charsets.UTF_8))
          zos.closeEntry()

          suspend fun walk(parentDocId: String, prefix: String) {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
              DocumentsContract.Document.COLUMN_DOCUMENT_ID,
              DocumentsContract.Document.COLUMN_DISPLAY_NAME,
              DocumentsContract.Document.COLUMN_MIME_TYPE,
              DocumentsContract.Document.COLUMN_SIZE,
            )
            val children = mutableListOf<QuadChild>()
            runCatching {
              context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (cursor.moveToNext()) {
                  val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                  val name = if (nameIdx >= 0) cursor.getString(nameIdx) else "item"
                  val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else ""
                  val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                  children.add(QuadChild(docId, name ?: "item", mime ?: "", size))
                }
              }
            }

            for (child in children) {
              if (fileCount >= MAX_FOLDER_FILES || totalBytes >= MAX_TOTAL_FOLDER_BYTES) return
              val safeName = child.name.replace("/", "_").replace("..", "_")
              val relPath = if (prefix.isEmpty()) safeName else "$prefix/$safeName"
              if (child.mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                walk(child.docId, relPath)
              } else {
                val len = child.size
                if (len in 0..MAX_SINGLE_FILE_BYTES && totalBytes + len <= MAX_TOTAL_FOLDER_BYTES) {
                  val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, child.docId)
                  val input = runCatching { context.contentResolver.openInputStream(childUri) }.getOrNull()
                    ?: continue
                  val digest = MessageDigest.getInstance("SHA-256")
                  var copied = 0L
                  runCatching {
                    zos.putNextEntry(ZipEntry("phone_files/$relPath"))
                    input.use { stream ->
                      val buf = ByteArray(16 * 1024)
                      while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        digest.update(buf, 0, read)
                        zos.write(buf, 0, read)
                        copied += read
                      }
                    }
                    zos.closeEntry()
                    val sha = digest.digest().joinToString("") { "%02x".format(it) }
                    entriesManifest.put(
                      JSONObject().apply {
                        put("path", "phone_files/$relPath")
                        put("sizeBytes", copied)
                        put("sha256", sha)
                      }
                    )
                    fileCount++
                    totalBytes += copied
                  }
                }
              }
            }
          }

          walk(rootDocId, "")

          val manifestJson = JSONObject().apply {
            put("formatVersion", BACKUP_FORMAT_VERSION)
            put("type", "PHONE_FOLDER_AND_APP_BACKUP")
            put("appName", "DeviceGuard - APK Builder")
            put("folderName", rootName)
            put("createdAtMillis", System.currentTimeMillis())
            put("deviceLabel", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
            put("appSnapshotChecksumSha256", appBundle.checksumSha256)
            put("fileCount", fileCount)
            put("totalBytes", totalBytes)
            put("files", entriesManifest)
            put(
              "androidSandboxNotice",
              "Standard Android blocks non-root apps from reading other apps' private /data/data storage or OS system images. This archive backs up your selected phone folder plus complete DeviceGuard - APK Builder data."
            )
          }.toString(2).toByteArray(Charsets.UTF_8)

          zos.putNextEntry(ZipEntry(MANIFEST_ENTRY))
          zos.write(manifestJson)
          zos.closeEntry()
        }

        val zipChecksum = sha256File(zipFile)
        FolderBackupResult(
          fileCount = fileCount,
          totalBytes = totalBytes,
          checksumSha256 = zipChecksum,
          zipFile = zipFile,
        )
      }
    }

  private data class QuadChild(
    val docId: String,
    val name: String,
    val mime: String,
    val size: Long,
  )

  private fun queryDisplayName(treeUri: Uri, docId: String): String? {
    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
    return runCatching {
      context.contentResolver.query(
        docUri,
        arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
        null,
        null,
        null,
      )?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    }.getOrNull()
  }

  suspend fun copyFileToUri(sourceFile: File, destUri: Uri): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val out = context.contentResolver.openOutputStream(destUri)
          ?: throw IllegalStateException("Could not open destination URI.")
        sourceFile.inputStream().use { input ->
          out.use { output ->
            input.copyTo(output)
          }
        }
        Unit
      }
    }

  suspend fun restoreFromBackupZipUri(zipUri: Uri): Result<RestoreSummary> =
    withContext(Dispatchers.IO) {
      runCatching {
        val rawStream = context.contentResolver.openInputStream(zipUri)
          ?: throw IllegalStateException("Could not open selected backup ZIP.")
        var snapshotJson: String? = null
        var expectedChecksum: String? = null

        rawStream.use { input ->
          ZipInputStream(BufferedInputStream(input)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
              val name = entry.name
              if (!entry.isDirectory && !name.contains("..")) {
                when {
                  name == APP_SNAPSHOT_ENTRY ||
                    name == "app_backup/$APP_SNAPSHOT_ENTRY" ||
                    name == LEGACY_VM_AI_ENTRY ||
                    name == "app_backup/$LEGACY_VM_AI_ENTRY" ||
                    name == LEGACY_PULSECORE_ENTRY ||
                    name == "app_backup/$LEGACY_PULSECORE_ENTRY" ||
                    name == LEGACY_APP_SNAPSHOT_ENTRY ||
                    name == "app_backup/$LEGACY_APP_SNAPSHOT_ENTRY" -> {
                    snapshotJson = readBoundedString(zis, 10 * 1024 * 1024)
                  }
                  name == MANIFEST_ENTRY -> {
                    val mJson = runCatching { JSONObject(readBoundedString(zis, 2 * 1024 * 1024)) }.getOrNull()
                    expectedChecksum = mJson?.optString("checksumSha256")
                      ?.ifBlank { mJson.optString("appSnapshotChecksumSha256") }
                  }
                }
              }
              zis.closeEntry()
              entry = zis.nextEntry
            }
          }
        }

        val payload = snapshotJson
          ?: throw IllegalStateException("No DeviceGuard - APK Builder backup snapshot found inside this ZIP.")
        restoreFromJsonPayload(payload, expectedChecksum)
      }
    }

  suspend fun restoreFromCloudEnvelopeOrRaw(rawJson: String): Result<RestoreSummary> =
    withContext(Dispatchers.IO) {
      runCatching {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) throw IllegalStateException("Cloud backup payload is empty.")
        val obj = JSONObject(trimmed)
        if (obj.has("payloadJson")) {
          val inner = obj.optString("payloadJson")
          val expected = obj.optString("checksumSha256").ifBlank { null }
          restoreFromJsonPayload(inner, expected)
        } else {
          restoreFromJsonPayload(trimmed, null)
        }
      }
    }

  suspend fun restoreFromJsonPayload(
    payloadJson: String,
    expectedChecksumSha256: String?,
  ): RestoreSummary = withContext(Dispatchers.IO) {
    val computedChecksum = sha256Hex(payloadJson.toByteArray(Charsets.UTF_8))
    val checksumOk = expectedChecksumSha256.isNullOrBlank() ||
      expectedChecksumSha256.equals(computedChecksum, ignoreCase = true)
    if (!checksumOk) {
      throw IllegalStateException("Backup integrity check failed (SHA-256 mismatch).")
    }

    val root = JSONObject(payloadJson)

    var prefsRestored = false
    root.optJSONObject("settings")?.let { s ->
      applySettingsJson(s)
      prefsRestored = true
    }

    val scans = parseScans(root.optJSONArray("scans"))
    if (scans.isNotEmpty()) dao.insertScans(scans)

    val malwareLogs = parseMalwareLogs(root.optJSONArray("malwareLogs"))
    if (malwareLogs.isNotEmpty()) dao.insertMalwareScans(malwareLogs)

    val checklist = parseChecklist(root.optJSONArray("checklist"))
    if (checklist.isNotEmpty()) dao.insertChecklistStates(checklist)

    val conversations = parseConversations(root.optJSONArray("conversations"))
    val existingConvIds = conversations.map { it.id }.toMutableSet()
    if (conversations.isNotEmpty()) {
      dao.insertConversations(conversations)
    }

    val allMessages = parseMessages(root.optJSONArray("messages"))
    val validMessages = allMessages.filter { it.conversationId in existingConvIds }
    if (validMessages.isNotEmpty()) {
      dao.insertMessages(validMessages)
    }

    RestoreSummary(
      scansRestored = scans.size,
      malwareLogsRestored = malwareLogs.size,
      checklistRestored = checklist.size,
      chatsRestored = conversations.size,
      messagesRestored = validMessages.size,
      preferencesRestored = prefsRestored,
      verifiedChecksum = !expectedChecksumSha256.isNullOrBlank() && checksumOk,
    )
  }

  private fun readBoundedString(zis: ZipInputStream, maxBytes: Int): String {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
      val read = zis.read(buf)
      if (read <= 0) break
      total += read
      if (total > maxBytes) throw IllegalStateException("Backup entry exceeds safe size limit.")
      out.write(buf, 0, read)
    }
    return out.toString(Charsets.UTF_8.name())
  }

  private fun settingsToJson(s: UserSettings): JSONObject = JSONObject().apply {
    put("themeMode", s.themeMode.name)
    put("customAccentArgb", s.customAccentArgb ?: JSONObject.NULL)
    put("customSecondaryArgb", s.customSecondaryArgb ?: JSONObject.NULL)
    put("customBackgroundArgb", s.customBackgroundArgb ?: JSONObject.NULL)
    put("customSurfaceArgb", s.customSurfaceArgb ?: JSONObject.NULL)
    put("customGradientEndArgb", s.customGradientEndArgb ?: JSONObject.NULL)
    put("backgroundStyle", s.backgroundStyle.name)
    put("cornerRadiusStyle", s.cornerRadiusStyle.name)
    put("cardBorderStyle", s.cardBorderStyle.name)
    put("surfaceOpacity", s.surfaceOpacity.toDouble())
    put("fontScalePreset", s.fontScalePreset.name)
    put("useMonospaceHeaders", s.useMonospaceHeaders)
    put("autoScanOnLaunch", s.autoScanOnLaunch)
    put("scanDepth", s.scanDepth.name)
    put("autoRescanPrompt", s.autoRescanPrompt)
    put("includeSpecsInReport", s.includeSpecsInReport)
    put("historyRetentionLimit", s.historyRetentionLimit)
    put("performanceMode", s.performanceMode.name)
    put("preferMaxRefreshRate", s.preferMaxRefreshRate)
    put("targetRefreshRateCapHz", s.targetRefreshRateCapHz)
    put("sustainedPerformanceMode", s.sustainedPerformanceMode)
    put("reduceMotionEffects", s.reduceMotionEffects)
    put("trimMemoryOnOptimize", s.trimMemoryOnOptimize)
    put("autoThermalGuard", s.autoThermalGuard)
    put("keepScreenAwakeInGaming", s.keepScreenAwakeInGaming)
    put("bestBenchmarkScore", s.bestBenchmarkScore)
    put("lastOptimizedAtMillis", s.lastOptimizedAtMillis)
    put("lastOptimizerProfile", s.lastOptimizerProfile)
  }

  private suspend fun applySettingsJson(s: JSONObject) {
    runCatching { ThemeMode.valueOf(s.optString("themeMode")) }.getOrNull()
      ?.let { preferencesRepository.setThemeMode(it) }
    if (s.has("customAccentArgb") && !s.isNull("customAccentArgb")) {
      preferencesRepository.setCustomAccent(s.optLong("customAccentArgb"))
    }
    if (s.has("customSecondaryArgb") && !s.isNull("customSecondaryArgb")) {
      preferencesRepository.setCustomSecondary(s.optLong("customSecondaryArgb"))
    }
    if (s.has("customBackgroundArgb") && !s.isNull("customBackgroundArgb")) {
      preferencesRepository.setCustomBackground(s.optLong("customBackgroundArgb"))
    }
    if (s.has("customSurfaceArgb") && !s.isNull("customSurfaceArgb")) {
      preferencesRepository.setCustomSurface(s.optLong("customSurfaceArgb"))
    }
    if (s.has("customGradientEndArgb") && !s.isNull("customGradientEndArgb")) {
      preferencesRepository.setCustomGradientEnd(s.optLong("customGradientEndArgb"))
    }
    runCatching { BackgroundStyle.valueOf(s.optString("backgroundStyle")) }.getOrNull()
      ?.let { preferencesRepository.setBackgroundStyle(it) }
    runCatching { CornerRadiusStyle.valueOf(s.optString("cornerRadiusStyle")) }.getOrNull()
      ?.let { preferencesRepository.setCornerRadiusStyle(it) }
    runCatching { CardBorderStyle.valueOf(s.optString("cardBorderStyle")) }.getOrNull()
      ?.let { preferencesRepository.setCardBorderStyle(it) }
    if (s.has("surfaceOpacity")) preferencesRepository.setSurfaceOpacity(s.optDouble("surfaceOpacity", 1.0).toFloat())
    runCatching { FontScalePreset.valueOf(s.optString("fontScalePreset")) }.getOrNull()
      ?.let { preferencesRepository.setFontScalePreset(it) }
    if (s.has("useMonospaceHeaders")) preferencesRepository.setUseMonospaceHeaders(s.optBoolean("useMonospaceHeaders"))
    if (s.has("autoScanOnLaunch")) preferencesRepository.setAutoScanOnLaunch(s.optBoolean("autoScanOnLaunch"))
    runCatching { ScanDepth.valueOf(s.optString("scanDepth")) }.getOrNull()
      ?.let { preferencesRepository.setScanDepth(it) }
    if (s.has("autoRescanPrompt")) preferencesRepository.setAutoRescanPrompt(s.optBoolean("autoRescanPrompt"))
    if (s.has("includeSpecsInReport")) preferencesRepository.setIncludeSpecsInReport(s.optBoolean("includeSpecsInReport"))
    if (s.has("historyRetentionLimit")) preferencesRepository.setHistoryRetentionLimit(s.optInt("historyRetentionLimit", 50))
    runCatching { PerformanceMode.valueOf(s.optString("performanceMode")) }.getOrNull()
      ?.let { preferencesRepository.setPerformanceMode(it) }
    if (s.has("preferMaxRefreshRate")) preferencesRepository.setPreferMaxRefreshRate(s.optBoolean("preferMaxRefreshRate"))
    if (s.has("targetRefreshRateCapHz")) preferencesRepository.setTargetRefreshRateCapHz(s.optInt("targetRefreshRateCapHz", 0))
    if (s.has("sustainedPerformanceMode")) preferencesRepository.setSustainedPerformanceMode(s.optBoolean("sustainedPerformanceMode"))
    if (s.has("reduceMotionEffects")) preferencesRepository.setReduceMotionEffects(s.optBoolean("reduceMotionEffects"))
    if (s.has("trimMemoryOnOptimize")) preferencesRepository.setTrimMemoryOnOptimize(s.optBoolean("trimMemoryOnOptimize"))
    if (s.has("autoThermalGuard")) preferencesRepository.setAutoThermalGuard(s.optBoolean("autoThermalGuard"))
    if (s.has("keepScreenAwakeInGaming")) preferencesRepository.setKeepScreenAwakeInGaming(s.optBoolean("keepScreenAwakeInGaming"))
    val bestScore = s.optInt("bestBenchmarkScore", 0)
    if (bestScore > 0) preferencesRepository.recordBenchmarkBest(bestScore)
  }

  private fun scansToJson(list: List<ScanRecordEntity>): JSONArray = JSONArray().apply {
    list.forEach {
      put(
        JSONObject().apply {
          put("id", it.id)
          put("timestampMillis", it.timestampMillis)
          put("score", it.score)
          put("verdict", it.verdict)
          put("passCount", it.passCount)
          put("warnCount", it.warnCount)
          put("failCount", it.failCount)
          put("infoCount", it.infoCount)
          put("rootSignalsFound", it.rootSignalsFound)
          put("durationMs", it.durationMs)
          put("deviceLabel", it.deviceLabel)
          put("androidRelease", it.androidRelease)
          put("securityPatch", it.securityPatch)
          put("verifiedBootState", it.verifiedBootState)
          put("keystoreLevel", it.keystoreLevel)
          put("checksJson", it.checksJson)
        }
      )
    }
  }

  private fun parseScans(arr: JSONArray?): List<ScanRecordEntity> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        add(
          ScanRecordEntity(
            id = o.optLong("id", 0L),
            timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
            score = o.optInt("score", 0),
            verdict = o.optString("verdict", "UNKNOWN"),
            passCount = o.optInt("passCount", 0),
            warnCount = o.optInt("warnCount", 0),
            failCount = o.optInt("failCount", 0),
            infoCount = o.optInt("infoCount", 0),
            rootSignalsFound = o.optInt("rootSignalsFound", 0),
            durationMs = o.optLong("durationMs", 0L),
            deviceLabel = o.optString("deviceLabel", "Android"),
            androidRelease = o.optString("androidRelease", ""),
            securityPatch = o.optString("securityPatch", ""),
            verifiedBootState = o.optString("verifiedBootState", ""),
            keystoreLevel = o.optString("keystoreLevel", ""),
            checksJson = o.optString("checksJson", "[]"),
          )
        )
      }
    }
  }

  private fun malwareToJson(list: List<MalwareScanEntity>): JSONArray = JSONArray().apply {
    list.forEach {
      put(
        JSONObject().apply {
          put("id", it.id)
          put("timestampMillis", it.timestampMillis)
          put("targetLabel", it.targetLabel)
          put("targetType", it.targetType)
          put("riskScore", it.riskScore)
          put("verdict", it.verdict)
          put("findingsCount", it.findingsCount)
          put("sha256", it.sha256)
          put("summary", it.summary)
        }
      )
    }
  }

  private fun parseMalwareLogs(arr: JSONArray?): List<MalwareScanEntity> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        add(
          MalwareScanEntity(
            id = o.optLong("id", 0L),
            timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
            targetLabel = o.optString("targetLabel", "Scan"),
            targetType = o.optString("targetType", "APPS_DEEP"),
            riskScore = o.optInt("riskScore", 0),
            verdict = o.optString("verdict", "CLEAN"),
            findingsCount = o.optInt("findingsCount", 0),
            sha256 = o.optString("sha256", ""),
            summary = o.optString("summary", ""),
          )
        )
      }
    }
  }

  private fun checklistToJson(list: List<ChecklistStepStateEntity>): JSONArray = JSONArray().apply {
    list.forEach {
      put(
        JSONObject().apply {
          put("stepId", it.stepId)
          put("isCompleted", it.isCompleted)
          put("updatedAt", it.updatedAt)
        }
      )
    }
  }

  private fun parseChecklist(arr: JSONArray?): List<ChecklistStepStateEntity> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val stepId = o.optString("stepId").ifBlank { continue }
        add(
          ChecklistStepStateEntity(
            stepId = stepId,
            isCompleted = o.optBoolean("isCompleted", false),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
          )
        )
      }
    }
  }

  private fun conversationsToJson(list: List<AiConversationEntity>): JSONArray = JSONArray().apply {
    list.forEach {
      put(
        JSONObject().apply {
          put("id", it.id)
          put("title", it.title)
          put("mode", it.mode)
          put("createdAt", it.createdAt)
          put("updatedAt", it.updatedAt)
        }
      )
    }
  }

  private fun parseConversations(arr: JSONArray?): List<AiConversationEntity> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        add(
          AiConversationEntity(
            id = o.optLong("id", 0L),
            title = o.optString("title", "Chat"),
            mode = o.optString("mode", "GENERAL"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
          )
        )
      }
    }
  }

  private fun messagesToJson(list: List<AiMessageEntity>): JSONArray = JSONArray().apply {
    list.forEach {
      put(
        JSONObject().apply {
          put("id", it.id)
          put("conversationId", it.conversationId)
          put("role", it.role)
          put("content", it.content)
          put("attachmentSummary", it.attachmentSummary ?: JSONObject.NULL)
          put("timestamp", it.timestamp)
        }
      )
    }
  }

  private fun parseMessages(arr: JSONArray?): List<AiMessageEntity> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        add(
          AiMessageEntity(
            id = o.optLong("id", 0L),
            conversationId = o.optLong("conversationId", 0L),
            role = o.optString("role", "user"),
            content = o.optString("content", ""),
            imagePath = null, // Local generated images stay on device; text history syncs cleanly
            attachmentSummary = if (o.isNull("attachmentSummary")) null else o.optString("attachmentSummary"),
            timestamp = o.optLong("timestamp", System.currentTimeMillis()),
          )
        )
      }
    }
  }

  private fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256")
    return digest.digest(bytes).joinToString("") { "%02x".format(it) }
  }

  private fun sha256File(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
      val buf = ByteArray(16 * 1024)
      while (true) {
        val read = input.read(buf)
        if (read <= 0) break
        digest.update(buf, 0, read)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }
}
