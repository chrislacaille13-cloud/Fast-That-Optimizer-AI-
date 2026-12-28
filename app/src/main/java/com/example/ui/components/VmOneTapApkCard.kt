package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.vm.VmExtractedApk
import com.example.core.vm.VmOneTapApkResult
import com.example.core.vm.VmSandboxZipRef
import com.example.ui.theme.LocalIntegrityColors
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VmOneTapApkCard(
  isBuilding: Boolean,
  sandboxZips: List<VmSandboxZipRef>,
  result: VmOneTapApkResult?,
  errorMessage: String?,
  onPickAndBuildZip: () -> Unit,
  onQuickBuildSandboxZip: (VmSandboxZipRef) -> Unit,
  onSendZipToApkLab: ((File) -> Unit)?,
  onCopyScript: (String, String) -> Unit,
  onInspectApk: (VmOneTapApkResult, VmExtractedApk) -> Unit,
  onDownloadApk: (VmExtractedApk) -> Unit = {},
  onShareApk: (VmExtractedApk) -> Unit,
  onOpenVmFiles: (String) -> Unit,
  onDismissResult: () -> Unit,
) {
  val palette = LocalIntegrityColors.current

  Surface(
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("vm_one_tap_apk_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.primary,
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Build,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
              .padding(9.dp)
              .size(20.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "1-Tap VM APK Builder",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Pick a ZIP to auto-extract APKs offline or prep & hand off to GitHub Cloud Compiler.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      GuardButton(
        onClick = onPickAndBuildZip,
        enabled = !isBuilding,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("vm_one_tap_build_button"),
      ) {
        if (isBuilding) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(Modifier.width(8.dp))
          ButtonLabel("Building inside VM...")
        } else {
          Icon(
            imageVector = Icons.Filled.FolderZip,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          ButtonLabel("Build APK from ZIP (1-Tap)")
        }
      }

      if (sandboxZips.isNotEmpty() && !isBuilding) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Or tap a ZIP already inside your VM:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            sandboxZips.forEach { zip ->
              AssistChip(
                onClick = { onQuickBuildSandboxZip(zip) },
                label = {
                  Text(
                    text = zip.fileName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.FolderZip,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                modifier = Modifier.testTag("vm_quick_zip_${zip.fileName.replace(Regex("[^a-zA-Z0-9]"), "_")}"),
              )
            }
          }
        }
      }

      if (!errorMessage.isNullOrBlank()) {
        Surface(
          color = palette.failContainer,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, palette.fail.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = palette.fail, modifier = Modifier.size(18.dp))
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = palette.fail,
              modifier = Modifier.weight(1f),
            )
            GuardIconButton(onClick = onDismissResult) {
              Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = palette.fail, modifier = Modifier.size(16.dp))
            }
          }
        }
      }

      if (result != null) {
        val hasApks = result.extractedApks.isNotEmpty()
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(
            1.dp,
            if (hasApks) palette.pass.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("vm_one_tap_result_card"),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = if (hasApks) Icons.Filled.CheckCircle else Icons.Filled.Android,
                contentDescription = null,
                tint = if (hasApks) palette.pass else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = result.sourceZipName,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = buildString {
                    append(result.projectKind)
                    result.applicationId?.let { append(" • $it") }
                    append(" • ${result.vmName}")
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              GuardIconButton(
                onClick = onDismissResult,
                modifier = Modifier.testTag("vm_one_tap_dismiss_result"),
              ) {
                Icon(Icons.Filled.Close, contentDescription = "Close result", modifier = Modifier.size(16.dp))
              }
            }

            Text(
              text = result.summaryText,
              style = MaterialTheme.typography.bodySmall,
              color = if (hasApks) palette.pass else MaterialTheme.colorScheme.onSurface,
            )

            if (hasApks) {
              result.extractedApks.forEach { apk ->
                Surface(
                  color = palette.passContainer.copy(alpha = 0.45f),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = "${apk.name} (${formatOneTapBytes(apk.sizeBytes)})",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "Saved to ${apk.virtualPath} • sha256: ${apk.sha256Prefix}…",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      GuardButton(
                        onClick = { onDownloadApk(apk) },
                        modifier = Modifier.testTag("vm_one_tap_download_apk"),
                      ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        ButtonLabel("Download APK")
                      }
                      GuardOutlinedButton(
                        onClick = { onInspectApk(result, apk) },
                        modifier = Modifier.testTag("vm_one_tap_inspect_apk"),
                      ) {
                        ButtonLabel("Inspect")
                      }
                      GuardOutlinedButton(
                        onClick = { onShareApk(apk) },
                        modifier = Modifier.testTag("vm_one_tap_share_apk"),
                      ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        ButtonLabel("Share")
                      }
                    }
                  }
                }
              }
            } else {
              if (result.isAndroidGradle) {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  StatusPill("settings.gradle", result.hasSettingsGradle)
                  StatusPill("gradlew", result.hasGradlew)
                  StatusPill("gradle.properties", result.hasGradleProperties)
                  StatusPill("Manifest", result.hasManifest)
                  if (result.hasGoogleServices) StatusPill("google-services", true)
                }
              }

              Text(
                text = "Note: Android sandboxes can't run JDK/AAPT2 locally. Tap below to compile a real .apk on GitHub in ~2–4 min, or copy the ready Termux script.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                if (onSendZipToApkLab != null) {
                  GuardButton(
                    onClick = { onSendZipToApkLab(result.sourceZipFile) },
                    modifier = Modifier.testTag("vm_one_tap_compile_github"),
                  ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    ButtonLabel("Compile Real APK (GitHub)")
                  }
                }
                result.generatedScriptText?.let { script ->
                  GuardOutlinedButton(
                    onClick = { onCopyScript("build-apk-local.sh", script) },
                    modifier = Modifier.testTag("vm_one_tap_copy_script"),
                  ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    ButtonLabel("Copy Script")
                  }
                }
                GuardOutlinedButton(
                  onClick = { onOpenVmFiles(result.vmId) },
                  modifier = Modifier.testTag("vm_one_tap_open_vm_files"),
                ) {
                  Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  ButtonLabel("VM Files")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StatusPill(label: String, ok: Boolean) {
  val palette = LocalIntegrityColors.current
  val tint = if (ok) palette.pass else palette.warn
  val bg = if (ok) palette.passContainer.copy(alpha = 0.55f) else palette.warnContainer.copy(alpha = 0.55f)
  Surface(
    color = bg,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
  ) {
    Text(
      text = "${if (ok) "✓" else "!"} $label",
      style = MaterialTheme.typography.labelSmall,
      color = tint,
      fontWeight = FontWeight.Medium,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

private fun formatOneTapBytes(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
  val mb = kb / 1024.0
  return String.format(Locale.US, "%.2f MB", mb)
}
