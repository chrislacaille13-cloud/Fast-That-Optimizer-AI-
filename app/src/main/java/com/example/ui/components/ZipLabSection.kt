package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.unit.dp
import com.example.core.builder.ZipProjectAnalysis
import com.example.ui.theme.LocalIntegrityColors

@Composable
fun ZipToApkLabSection(
  analysis: ZipProjectAnalysis?,
  isAnalyzing: Boolean,
  onPickZip: () -> Unit,
  onSaveBuildKit: () -> Unit,
  onShareBuildKit: () -> Unit,
  onCopyWorkflow: (String) -> Unit,
  onFixWithAi: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    // Honest capability card
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, palette.cardBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.padding(12.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Info,
          contentDescription = null,
          tint = palette.info,
          modifier = Modifier.padding(top = 2.dp).size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Android apps cannot run Gradle/AAPT2 on-device to compile raw source code into a signed APK. Instead, this lab inspects any .zip, catches build blockers (like google-services.json package mismatches or missing index.html), and exports a ready-to-build APK Kit ZIP with a custom GitHub Actions workflow.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Picker card
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(18.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.FolderZip,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(36.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Analyze Project ZIP & Generate APK Kit",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Supports Android Gradle, Flutter, React Native/Expo, Web/HTML, and pre-built APK archives.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(14.dp))
        GuardButton(
          onClick = onPickZip,
          enabled = !isAnalyzing,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("zip_pick_button"),
        ) {
          if (isAnalyzing) {
            CircularProgressIndicator(
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            ButtonLabel("Inspecting ZIP…")
          } else {
            Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            ButtonLabel("Choose .zip File")
          }
        }
      }
    }

    if (analysis != null) {
      val badgeColor = if (analysis.readyForBuild) palette.pass else palette.fail

      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = analysis.projectType.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "${analysis.fileName} • ${analysis.totalEntries} files • ${analysis.sizeBytes / 1024} KB",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Surface(
              color = badgeColor.copy(alpha = 0.14f),
              shape = RoundedCornerShape(999.dp),
              border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
            ) {
              Text(
                text = if (analysis.readyForBuild) "KIT READY" else "FIX NEEDED",
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          if (analysis.applicationId != null || analysis.firebasePackages.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              shape = MaterialTheme.shapes.small,
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                analysis.applicationId?.let {
                  Text("applicationId: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                analysis.namespace?.let {
                  Text("namespace: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (analysis.firebasePackages.isNotEmpty()) {
                  Text(
                    "google-services.json: ${analysis.firebasePackages.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (analysis.minSdk != null || analysis.targetSdk != null) {
                  Text(
                    "SDK: min ${analysis.minSdk ?: "?"} • target ${analysis.targetSdk ?: "?"} • compile ${analysis.compileSdk ?: "?"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  "SHA-256: ${analysis.sha256.take(24)}…",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          // Audit issues list
          Spacer(modifier = Modifier.height(10.dp))
          analysis.issues.forEach { issue ->
            val color = when (issue.severity) {
              "BLOCKER" -> palette.fail
              "WARN" -> palette.warn
              else -> palette.pass
            }
            val icon = when (issue.severity) {
              "BLOCKER" -> Icons.Filled.ErrorOutline
              "WARN" -> Icons.Filled.WarningAmber
              else -> Icons.Filled.CheckCircle
            }
            Surface(
              color = color.copy(alpha = 0.08f),
              shape = MaterialTheme.shapes.small,
              border = BorderStroke(1.dp, color.copy(alpha = 0.3f)),
              modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
            ) {
              Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(issue.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
                  Text(issue.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text("Fix: ${issue.fixHint}", style = MaterialTheme.typography.labelSmall, color = color)
                }
              }
            }
          }

          // Actions
          Spacer(modifier = Modifier.height(12.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GuardButton(
              onClick = onSaveBuildKit,
              modifier = Modifier.weight(1f).testTag("zip_save_kit_button"),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Save Kit ZIP")
            }
            GuardOutlinedButton(
              onClick = onShareBuildKit,
              modifier = Modifier.weight(1f).testTag("zip_share_kit_button"),
            ) {
              Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Share Kit")
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GuardOutlinedButton(
              onClick = { onCopyWorkflow(analysis.workflowYaml) },
              modifier = Modifier.weight(1f).testTag("zip_copy_workflow_button"),
            ) {
              Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Copy YAML")
            }
            GuardOutlinedButton(
              onClick = { onFixWithAi(analysis.toSummaryText()) },
              modifier = Modifier.weight(1f).testTag("zip_fix_with_ai_button"),
            ) {
              Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Fix with AI")
            }
          }
        }
      }
    }
  }
}
