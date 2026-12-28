package com.example.core.builder

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SavedDownloadResult(
  val uri: Uri,
  val displayName: String,
  val displayPath: String,
)

/**
 * Zero-permission helper to save built/extracted APK files directly into the
 * device's public Downloads folder on Android 10+ (API 29+) using MediaStore.
 */
object ApkDownloadHelper {

  suspend fun saveToDownloads(
    context: Context,
    sourceFile: File,
    preferredFileName: String,
    mimeType: String = "application/vnd.android.package-archive",
  ): Result<SavedDownloadResult> = withContext(Dispatchers.IO) {
    runCatching {
      require(sourceFile.isFile && sourceFile.length() > 0L) {
        "APK file is missing or empty."
      }
      require(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        "USE_SAF_PICKER"
      }

      val cleanName = preferredFileName
        .trim()
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .ifBlank { "app-debug.apk" }
        .let { if (it.lowercase().endsWith(".apk") || mimeType != "application/vnd.android.package-archive") it else "$it.apk" }

      val resolver = context.contentResolver
      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
        put(MediaStore.Downloads.MIME_TYPE, mimeType)
        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/DeviceGuard")
        put(MediaStore.Downloads.IS_PENDING, 1)
      }

      val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ?: throw IllegalStateException("Could not create file in Downloads.")

      try {
        resolver.openOutputStream(itemUri)?.use { out ->
          FileInputStream(sourceFile).use { input ->
            input.copyTo(out)
          }
        } ?: throw IllegalStateException("Could not open Downloads output stream.")

        val done = ContentValues().apply {
          put(MediaStore.Downloads.IS_PENDING, 0)
        }
        resolver.update(itemUri, done, null, null)
      } catch (t: Throwable) {
        runCatching { resolver.delete(itemUri, null, null) }
        throw t
      }

      SavedDownloadResult(
        uri = itemUri,
        displayName = cleanName,
        displayPath = "Downloads/DeviceGuard/$cleanName",
      )
    }
  }
}
