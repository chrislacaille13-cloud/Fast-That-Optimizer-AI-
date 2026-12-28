package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.builder.BuiltApkArtifact
import com.example.core.builder.ZipProjectAnalysis
import com.example.ui.theme.LocalIntegrityColors
import java.util.Locale

@Composable
fun ZipApkBuilderCards(
  analysis: ZipProjectAnalysis,
  isBuildingApk: Boolean,
  apkBuildProgress: String,
  builtApk: BuiltApkArtifact?,
  offlineMode: Boolean,
  savedGithubToken: String,
  onExtractPrebuiltApk: () -> Unit,
  onCompileOnGitHub: (token: String, repoName: String, rememberToken: Boolean) -> Unit,
  onSaveBuiltApk: () -> Unit,
  onShareBuiltApk: () -> Unit,
  onScanBuiltApk: () -> Unit,
  onCopyTermuxScript: (String) -> Unit,
) {
  val palette = LocalIntegrityColors.current
  var githubToken by rememberSaveable { mutableStateOf(savedGithubToken) }
  var repoName by rememberSaveable { mutableStateOf("deviceguard-apk-builder") }
  var rememberToken by rememberSaveable { mutableStateOf(true) }
  var showToken by rememberSaveable { mutableStateOf(false) }
  var showTermuxScript by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(savedGithubToken) {
    if (savedGithubToken.isNotBlank() && githubToken.isEmpty()) {
      githubToken = savedGithubToken
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
    // 1. Direct ZIP -> APK Compiler Card
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Build,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Turn ZIP → Real APK",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Extract bundled APKs offline or compile raw source directly on GitHub Actions.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (analysis.prebuiltApks.isNotEmpty()) {
          GuardButton(
            onClick = onExtractPrebuiltApk,
            enabled = !isBuildingApk,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("zip_extract_prebuilt_apk_button"),
          ) {
            Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            ButtonLabel("Extract Bundled .apk Now (Offline)")
          }
        }

        if (offlineMode) {
          Surface(
            color = palette.warnContainer.copy(alpha = 0.7f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.warn.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Filled.WifiOff, contentDescription = "Offline", tint = palette.warn, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Offline Mode is ON — GitHub cloud compilation is paused. Use Termux/VM script or Extract Bundled APK.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.onWarnContainer,
              )
            }
          }
        }

        OutlinedTextField(
          value = githubToken,
          onValueChange = { githubToken = it },
          label = { Text("GitHub Personal Access Token (repo + workflow)") },
          placeholder = { Text("ghp_… or github_pat_…") },
          singleLine = true,
          visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            GuardIconButton(onClick = { showToken = !showToken }) {
              Icon(
                imageVector = if (showToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = if (showToken) "Hide token" else "Show token",
              )
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("zip_github_token_input"),
        )

        OutlinedTextField(
          value = repoName,
          onValueChange = { repoName = it },
          label = { Text("GitHub Build Repository (auto-created private)") },
          placeholder = { Text("deviceguard-apk-builder") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("zip_github_repo_input"),
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { rememberToken = !rememberToken },
        ) {
          Checkbox(
            checked = rememberToken,
            onCheckedChange = { rememberToken = it },
            modifier = Modifier.testTag("zip_remember_token_checkbox"),
          )
          Text(
            text = "Save GitHub token encrypted in Keystore vault",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (isBuildingApk) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = apkBuildProgress.ifBlank { "Building APK…" },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
          }
        }

        GuardButton(
          onClick = { onCompileOnGitHub(githubToken, repoName, rememberToken) },
          enabled = !isBuildingApk && !offlineMode && githubToken.isNotBlank(),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("zip_compile_github_button"),
        ) {
          Icon(Icons.Filled.Android, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          ButtonLabel(if (isBuildingApk) "Compiling on GitHub…" else "Compile ZIP → APK on GitHub")
        }
      }
    }

    // 2. Compiled / Extracted APK Result Card
    if (builtApk != null) {
      val sizeStr = if (builtApk.sizeBytes >= 1024 * 1024) {
        String.format(Locale.US, "%.2f MB", builtApk.sizeBytes / (1024.0 * 1024.0))
      } else {
        String.format(Locale.US, "%.1f KB", (builtApk.sizeBytes / 1024.0).coerceAtLeast(0.1))
      }
      Surface(
        color = palette.passContainer.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, palette.pass.copy(alpha = 0.55f)),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("zip_built_apk_ready_card"),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = palette.pass, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "APK Ready: ${builtApk.fileName}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${builtApk.methodLabel} • $sizeStr • SHA-256 ${builtApk.sha256.take(12)}…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GuardButton(
              onClick = onSaveBuiltApk,
              modifier = Modifier
                .weight(1f)
                .testTag("zip_save_built_apk_button"),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Save .apk")
            }
            GuardOutlinedButton(
              onClick = onShareBuiltApk,
              modifier = Modifier
                .weight(1f)
                .testTag("zip_share_built_apk_button"),
            ) {
              Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Share .apk")
            }
          }

          GuardOutlinedButton(
            onClick = onScanBuiltApk,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("zip_scan_built_apk_button"),
          ) {
            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            ButtonLabel("Scan Built APK in Virus Lab")
          }
        }
      }
    }

    // 3. Termux / Linux PRoot VM On-Phone Compiler Card + VM `zip2apk` tip
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, palette.cardBorder),
      modifier = Modifier
        .fillMaxWidth()
        .clickable { showTermuxScript = !showTermuxScript }
        .testTag("zip_termux_vm_card"),
    ) {
      Column(modifier = Modifier.padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Icon(
            imageVector = Icons.Filled.Terminal,
            contentDescription = null,
            tint = palette.info,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "On-Phone VM / Termux Compiler Script",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Compile locally in Termux/PRoot Ubuntu, or run 'zip2apk' inside the Built-In VM",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Icon(
            imageVector = if (showTermuxScript) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (showTermuxScript) "Collapse script" else "Expand script",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        AnimatedVisibility(visible = showTermuxScript) {
          Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = analysis.termuxBuildScript,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = palette.info,
                modifier = Modifier.padding(10.dp),
              )
            }
            GuardOutlinedButton(
              onClick = { onCopyTermuxScript(analysis.termuxBuildScript) },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("zip_copy_termux_script_button"),
            ) {
              Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Copy build-apk-local.sh")
            }
          }
        }
      }
    }
  }
}
