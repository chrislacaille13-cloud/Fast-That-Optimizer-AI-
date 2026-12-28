package com.example.core.builder

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class SavedApkProject(
  val id: String,
  val name: String,
  val fileName: String,
  val storedName: String,
  val projectType: String,
  val sourceLabel: String,
  val sizeBytes: Long,
  val sha256: String,
  val savedAtMillis: Long,
)

class SavedApkProjectRepository(private val context: Context) {

  private val projectsDir: File
    get() = File(context.filesDir, "saved_apk_projects").apply { mkdirs() }

  private val indexFile: File
    get() = File(projectsDir, "projects.json")

  private val _projects = MutableStateFlow<List<SavedApkProject>>(emptyList())
  val projects: StateFlow<List<SavedApkProject>> = _projects.asStateFlow()

  suspend fun refresh(): List<SavedApkProject> = withContext(Dispatchers.IO) {
    val list = readIndexLocked().filter { File(projectsDir, it.storedName).isFile }
      .sortedByDescending { it.savedAtMillis }
    writeIndexLocked(list)
    _projects.value = list
    list
  }

  suspend fun saveFromFile(
    sourceFile: File,
    displayName: String,
    projectType: String = "Android / ZIP Project",
    sourceLabel: String = "AI Builder",
  ): Result<SavedApkProject> = withContext(Dispatchers.IO) {
    runCatching {
      require(sourceFile.isFile && sourceFile.length() > 0L) {
        "Source ZIP file is missing or empty."
      }
      val safeFileName = sanitizeFileName(sourceFile.name.ifBlank { "${displayName}.zip" })
      val sha = computeSha256(sourceFile)
      val list = readIndexLocked().toMutableList()
      val existingIdx = list.indexOfFirst { it.sha256 == sha && File(projectsDir, it.storedName).isFile }
      val now = System.currentTimeMillis()
      val entry = if (existingIdx >= 0) {
        val updated = list[existingIdx].copy(
          name = displayName.trim().ifBlank { list[existingIdx].name }.take(60),
          projectType = projectType.ifBlank { list[existingIdx].projectType },
          sourceLabel = sourceLabel.ifBlank { list[existingIdx].sourceLabel },
          savedAtMillis = now,
        )
        list[existingIdx] = updated
        updated
      } else {
        val id = UUID.randomUUID().toString().take(12)
        val storedName = "proj_${id}_$safeFileName"
        val dest = File(projectsDir, storedName)
        sourceFile.copyTo(dest, overwrite = true)
        SavedApkProject(
          id = id,
          name = displayName.trim().ifBlank { safeFileName.removeSuffix(".zip") }.take(60),
          fileName = safeFileName,
          storedName = storedName,
          projectType = projectType,
          sourceLabel = sourceLabel,
          sizeBytes = dest.length(),
          sha256 = sha,
          savedAtMillis = now,
        ).also { list.add(0, it) }
      }
      val sorted = list.sortedByDescending { it.savedAtMillis }
      writeIndexLocked(sorted)
      _projects.value = sorted
      entry
    }
  }

  suspend fun saveFromUri(
    uri: Uri,
    displayName: String,
    fileNameHint: String,
    projectType: String = "Android / ZIP Project",
    sourceLabel: String = "Imported ZIP",
  ): Result<SavedApkProject> = withContext(Dispatchers.IO) {
    runCatching {
      val tmpFile = File(context.cacheDir, "tmp_save_${System.currentTimeMillis()}.zip")
      try {
        val input = context.contentResolver.openInputStream(uri)
          ?: throw IllegalStateException("Could not open selected ZIP file.")
        input.use { src ->
          FileOutputStream(tmpFile).use { dst ->
            src.copyTo(dst)
          }
        }
        val cleanHint = sanitizeFileName(fileNameHint.ifBlank { "$displayName.zip" })
        val namedTmp = File(context.cacheDir, cleanHint)
        if (tmpFile.renameTo(namedTmp)) {
          val res = saveFromFile(namedTmp, displayName, projectType, sourceLabel).getOrThrow()
          runCatching { namedTmp.delete() }
          res
        } else {
          saveFromFile(tmpFile, displayName, projectType, sourceLabel).getOrThrow()
        }
      } finally {
        runCatching { tmpFile.delete() }
      }
    }
  }

  suspend fun deleteProject(projectId: String): Boolean = withContext(Dispatchers.IO) {
    val list = readIndexLocked().toMutableList()
    val target = list.firstOrNull { it.id == projectId } ?: return@withContext false
    runCatching { File(projectsDir, target.storedName).delete() }
    list.removeAll { it.id == projectId }
    writeIndexLocked(list)
    _projects.value = list
    true
  }

  fun getProjectFile(project: SavedApkProject): File? {
    val file = File(projectsDir, project.storedName)
    return if (file.isFile) file else null
  }

  private fun sanitizeFileName(raw: String): String {
    val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "project.zip" }
    return if (cleaned.lowercase().endsWith(".zip")) cleaned else "$cleaned.zip"
  }

  private fun computeSha256(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { fis ->
      val buf = ByteArray(8192)
      while (true) {
        val read = fis.read(buf)
        if (read <= 0) break
        md.update(buf, 0, read)
      }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
  }

  private fun readIndexLocked(): List<SavedApkProject> {
    if (!indexFile.exists()) return emptyList()
    return runCatching {
      val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          add(
            SavedApkProject(
              id = o.getString("id"),
              name = o.getString("name"),
              fileName = o.getString("fileName"),
              storedName = o.getString("storedName"),
              projectType = o.optString("projectType", "Android / ZIP Project"),
              sourceLabel = o.optString("sourceLabel", "Saved"),
              sizeBytes = o.optLong("sizeBytes", 0L),
              sha256 = o.optString("sha256", ""),
              savedAtMillis = o.optLong("savedAtMillis", 0L),
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun writeIndexLocked(list: List<SavedApkProject>) {
    val arr = JSONArray()
    list.forEach { p ->
      arr.put(
        JSONObject().apply {
          put("id", p.id)
          put("name", p.name)
          put("fileName", p.fileName)
          put("storedName", p.storedName)
          put("projectType", p.projectType)
          put("sourceLabel", p.sourceLabel)
          put("sizeBytes", p.sizeBytes)
          put("sha256", p.sha256)
          put("savedAtMillis", p.savedAtMillis)
        },
      )
    }
    indexFile.writeText(arr.toString(2), Charsets.UTF_8)
  }
}
