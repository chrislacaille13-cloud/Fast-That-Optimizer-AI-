package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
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
import com.example.core.builder.BuiltApkArtifact
import com.example.core.builder.SavedApkProject
import com.example.core.builder.ZipProjectAnalysis
import com.example.ui.theme.LocalIntegrityColors

@Composable
fun ZipToApkLabSection(
  analysis: ZipProjectAnalysis?,
  isAnalyzing: Boolean,
  isBuildingApk: Boolean,
  apkBuildProgress: String,
  builtApk: BuiltApkArtifact?,
  offlineMode: Boolean,
  savedGithubToken: String,
  savedProjects: List<SavedApkProject> = emptyList(),
  onPickZip: () -> Unit,
  onSaveCurrentProject: () -> Unit = {},
  onLoadSavedProject: (SavedApkProject) -> Unit = {},
  onSendSavedProjectToVm: (SavedApkProject) -> Unit = {},
  onExportSavedProject: (SavedApkProject) -> Unit = {},
  onShareSavedProject: (SavedApkProject) -> Unit = {},
  onDeleteSavedProject: (SavedApkProject) -> Unit = {},
  onSaveBuildKit: () -> Unit,
  onShareBuildKit: () -> Unit,
  onCopyWorkflow: (String) -> Unit,
  onExtractPrebuiltApk: () -> Unit,
  onCompileOnGitHub: (String, String, Boolean) -> Unit,
  onSaveBuiltApk: () -> Unit,
  onShareBuiltApk: () -> Unit,
  onScanBuiltApk: () -> Unit,
  onCopyTermuxScript: (String) -> Unit,
  onFixWithAi: ((String) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current
  val context = androidx.compose.ui.platform.LocalContext.current

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    // APK Lab capability card
    Surface(
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Top) {
          Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 2.dp).size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "APK Lab turns any project .zip into a real APK: extract bundled .apk files offline with 1 tap, compile Android / Flutter / React Native source ZIPs via GitHub Actions in-app, or copy build-apk-local.sh for Termux / Linux PC (use 'zip2apk' inside the built-in VM).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        GuardOutlinedButton(
          onClick = {
            val url = "https://github.com/settings/tokens/new?scopes=repo,workflow&description=DeviceGuard-APK-Builder"
            runCatching {
              context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
              )
            }.onFailure {
              Toast.makeText(context, "Open github.com/settings/tokens in your browser.", Toast.LENGTH_SHORT).show()
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("zip_intro_github_token_button"),
        ) {
          Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          ButtonLabel("Get Free GitHub APK Builder Token")
          Spacer(modifier = Modifier.width(4.dp))
          Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
        }
      }
    }

    // Picker card
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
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
          text = "APK Lab: Turn Any Project ZIP into an APK",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Supports Android Gradle, Flutter, React Native/Expo, Web/HTML, AI-generated ZIPs, and bundled APK archives.",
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
            if (onFixWithAi != null) {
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
          Spacer(modifier = Modifier.height(8.dp))
          GuardOutlinedButton(
            onClick = onSaveCurrentProject,
            modifier = Modifier.fillMaxWidth().testTag("zip_save_to_projects_button"),
          ) {
            Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            ButtonLabel("Save to APK Projects (Reuse & Send to VM)")
          }
        }
      }

      ZipApkBuilderCards(
        analysis = analysis,
        isBuildingApk = isBuildingApk,
        apkBuildProgress = apkBuildProgress,
        builtApk = builtApk,
        offlineMode = offlineMode,
        savedGithubToken = savedGithubToken,
        onExtractPrebuiltApk = onExtractPrebuiltApk,
        onCompileOnGitHub = onCompileOnGitHub,
        onSaveBuiltApk = onSaveBuiltApk,
        onShareBuiltApk = onShareBuiltApk,
        onScanBuiltApk = onScanBuiltApk,
        onCopyTermuxScript = onCopyTermuxScript,
      )
    }

    SavedApkProjectsCard(
      projects = savedProjects,
      activeProjectSha256 = analysis?.sha256,
      isAnalyzing = isAnalyzing,
      onLoadProject = onLoadSavedProject,
      onSendToVm = onSendSavedProjectToVm,
      onSaveCopy = onExportSavedProject,
      onShareProject = onShareSavedProject,
      onDeleteProject = onDeleteSavedProject,
    )
  }
}
