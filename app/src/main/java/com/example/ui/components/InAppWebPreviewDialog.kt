package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sandboxed offline WebView dialog for running generated In-App Web / PWA ZIP apps
 * immediately inside DeviceGuard with zero network, file, or content access.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppWebPreviewDialog(
  zipFile: File,
  appName: String,
  onDismiss: () -> Unit,
) {
  var htmlBundle by remember(zipFile.absolutePath) { mutableStateOf<String?>(null) }
  var loadError by remember(zipFile.absolutePath) { mutableStateOf<String?>(null) }

  LaunchedEffect(zipFile.absolutePath) {
    val loaded = withContext(Dispatchers.IO) {
      runCatching { extractWebBundle(zipFile) }
    }
    loaded.onSuccess { htmlBundle = it }
      .onFailure { loadError = it.message ?: "Could not load web app bundle." }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.background,
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .testTag("in_app_web_preview_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = appName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
              )
              Text(
                text = "Running In-App • Sandboxed Offline Web / PWA",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            GuardIconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("in_app_web_preview_close"),
            ) {
              Icon(Icons.Filled.Close, contentDescription = "Close preview")
            }
          }
        }

        Box(modifier = Modifier.fillMaxSize().weight(1f)) {
          val html = htmlBundle
          when {
            loadError != null -> {
              Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Surface(
                  color = MaterialTheme.colorScheme.errorContainer,
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Text(
                    text = loadError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(14.dp),
                  )
                }
              }
            }
            html != null -> {
              AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                  WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    webViewClient = object : WebViewClient() {
                      override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val host = request?.url?.host.orEmpty()
                        return host != "local.deviceguard.app"
                      }
                    }
                    loadDataWithBaseURL(
                      "https://local.deviceguard.app/",
                      html,
                      "text/html",
                      "UTF-8",
                      null,
                    )
                  }
                },
              )
            }
            else -> {
              Text(
                text = "Loading app preview…",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.Center),
              )
            }
          }
        }
      }
    }
  }
}

private fun extractWebBundle(zipFile: File): String {
  var previewBundle: String? = null
  var indexHtml: String? = null
  var stylesCss: String? = null
  var appJs: String? = null
  ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
    var entry = zis.nextEntry
    var count = 0
    while (entry != null && count < 200) {
      count++
      val name = entry.name.replace('\\', '/').substringAfterLast('/').lowercase()
      if (!entry.isDirectory) {
        when (name) {
          "preview_bundle.html" -> previewBundle = readBounded(zis)
          "index.html" -> indexHtml = readBounded(zis)
          "styles.css" -> stylesCss = readBounded(zis)
          "app.js" -> appJs = readBounded(zis)
        }
      }
      zis.closeEntry()
      entry = zis.nextEntry
    }
  }
  if (!previewBundle.isNullOrBlank()) return previewBundle!!
  var html = indexHtml ?: error("No index.html found inside this ZIP.")
  if (!stylesCss.isNullOrBlank()) {
    html = html.replace(Regex("""<link[^>]+styles\.css[^>]*>"""), "<style>\n$stylesCss\n</style>")
  }
  if (!appJs.isNullOrBlank()) {
    html = html.replace(Regex("""<script[^>]+app\.js[^>]*></script>"""), "<script>\n$appJs\n</script>")
  }
  return html
}

private fun readBounded(zis: ZipInputStream, maxBytes: Int = 512_000): String {
  val buf = ByteArray(4096)
  val out = java.io.ByteArrayOutputStream()
  var total = 0
  while (total < maxBytes) {
    val r = zis.read(buf, 0, minOf(buf.size, maxBytes - total))
    if (r <= 0) break
    out.write(buf, 0, r)
    total += r
  }
  return out.toString(Charsets.UTF_8.name())
}
