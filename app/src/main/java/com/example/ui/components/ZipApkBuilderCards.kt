package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.builder.ApkDownloadHelper
import com.example.core.builder.BuiltApkArtifact
import com.example.core.builder.ZipProjectAnalysis
import com.example.ui.theme.LocalIntegrityColors
import java.util.Locale
import kotlinx.coroutines.launch

private const val GITHUB_CLASSIC_TOKEN_URL =
  "https://github.com/settings/tokens/new?scopes=repo,workflow&description=DeviceGuard-APK-Builder"
private const val GITHUB_FINE_GRAINED_TOKEN_URL =
  "https://github.com/settings/personal-access-tokens/new"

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
  val context = LocalContext.current
  var githubToken by rememberSaveable { mutableStateOf(savedGithubToken) }
  var repoName by rememberSaveable { mutableStateOf("deviceguard-apk-builder") }
  var rememberToken by rememberSaveable { mutableStateOf(true) }
  var showToken by rememberSaveable { mutableStateOf(false) }
  var showTermuxScript by rememberSaveable { mutableStateOf(false) }
  var showGitHubHelpDialog by rememberSaveable { mutableStateOf(false) }

  val openUrl: (String) -> Unit = { url ->
    runCatching {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
    }.onFailure {
      Toast.makeText(context, "Could not open browser. Link copied instead.", Toast.LENGTH_SHORT).show()
      val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
      cm?.setPrimaryClip(ClipData.newPlainText("GitHub Token URL", url))
    }
  }

  val copyUrl: (String) -> Unit = { url ->
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("GitHub Token URL", url))
    Toast.makeText(context, "GitHub token link copied!", Toast.LENGTH_SHORT).show()
  }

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
          GuardIconButton(
            onClick = { showGitHubHelpDialog = true },
            modifier = Modifier.testTag("zip_github_help_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.HelpOutline,
              contentDescription = "How to set up GitHub APK Builder",
              tint = MaterialTheme.colorScheme.primary,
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

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          GuardOutlinedButton(
            onClick = { openUrl(GITHUB_CLASSIC_TOKEN_URL) },
            modifier = Modifier
              .weight(1f)
              .testTag("zip_get_github_token_link"),
          ) {
            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            ButtonLabel("Get GitHub Token")
            Spacer(modifier = Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
          }
          GuardTextButton(
            onClick = { showGitHubHelpDialog = true },
            modifier = Modifier.testTag("zip_github_setup_guide_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            ButtonLabel("Setup Help")
          }
        }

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

          val downloadScope = rememberCoroutineScope()
          var isDownloading by remember(builtApk.apkFile.absolutePath) { mutableStateOf(false) }
          var downloadedPath by remember(builtApk.apkFile.absolutePath) { mutableStateOf<String?>(null) }

          GuardButton(
            onClick = {
              isDownloading = true
              downloadScope.launch {
                ApkDownloadHelper.saveToDownloads(context, builtApk.apkFile, builtApk.fileName)
                  .onSuccess { res ->
                    downloadedPath = res.displayPath
                    Toast.makeText(context, "Saved to ${res.displayPath}", Toast.LENGTH_LONG).show()
                  }
                  .onFailure { err ->
                    if (err.message == "USE_SAF_PICKER") {
                      onSaveBuiltApk()
                    } else {
                      Toast.makeText(context, err.localizedMessage ?: "Download failed — try Save As.", Toast.LENGTH_LONG).show()
                    }
                  }
                isDownloading = false
              }
            },
            enabled = !isDownloading,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("zip_download_built_apk_button"),
          ) {
            if (isDownloading) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Downloading to Downloads…")
            } else {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel(if (downloadedPath != null) "Downloaded ✓ (Tap to save again)" else "Download APK")
            }
          }

          if (downloadedPath != null) {
            Text(
              text = "Saved to: $downloadedPath",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = palette.pass,
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GuardOutlinedButton(
              onClick = onSaveBuiltApk,
              modifier = Modifier
                .weight(1f)
                .testTag("zip_save_built_apk_button"),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Save As…")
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
              color = palette.warnContainer.copy(alpha = 0.55f),
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, palette.warn.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.WarningAmber,
                  contentDescription = null,
                  tint = palette.warn,
                  modifier = Modifier.padding(top = 1.dp).size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Do NOT paste this script into the built-in VM terminal — tools like pkg, gradle, and keytool only exist inside Termux / PRoot Ubuntu / Linux PC. To build right inside this app, use \"Compile ZIP → APK on GitHub\" above, or run 'zip2apk' inside the built-in VM to inspect & generate build kits.",
                  style = MaterialTheme.typography.bodySmall,
                  color = palette.onWarnContainer,
                )
              }
            }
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
              ButtonLabel("Copy build-apk-local.sh (for Termux / Linux)")
            }
          }
        }
      }
    }
  }

  if (showGitHubHelpDialog) {
    GitHubApkBuilderHelpDialog(
      onOpenClassicToken = { openUrl(GITHUB_CLASSIC_TOKEN_URL) },
      onOpenFineGrainedToken = { openUrl(GITHUB_FINE_GRAINED_TOKEN_URL) },
      onCopyTokenLink = { copyUrl(GITHUB_CLASSIC_TOKEN_URL) },
      onDismiss = { showGitHubHelpDialog = false },
    )
  }
}

@Composable
private fun GitHubApkBuilderHelpDialog(
  onOpenClassicToken: () -> Unit,
  onOpenFineGrainedToken: () -> Unit,
  onCopyTokenLink: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.Key,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = "GitHub APK Builder Setup",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Android phones cannot bundle full JDK + AAPT2 compilers inside an app sandbox. Using a free GitHub account lets DeviceGuard compile your ZIP into a real, signed debug .apk in ~2–4 minutes.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        GuardButton(
          onClick = onOpenClassicToken,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("github_help_open_token_page_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          ButtonLabel("Get GitHub Token (Pre-Filled)")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          GuardOutlinedButton(
            onClick = onCopyTokenLink,
            modifier = Modifier
              .weight(1f)
              .testTag("github_help_copy_link_button"),
          ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            ButtonLabel("Copy Link")
          }
          GuardOutlinedButton(
            onClick = onOpenFineGrainedToken,
            modifier = Modifier
              .weight(1f)
              .testTag("github_help_fine_grained_button"),
          ) {
            ButtonLabel("Fine-Grained")
          }
        }

        HorizontalDivider()

        Text("Step-by-Step Setup", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        SetupStepRow("1", "Tap \"Get GitHub Token\" above and sign in to GitHub.")
        SetupStepRow("2", "Make sure both \"repo\" and \"workflow\" boxes are checked (the pre-filled link checks them for you), choose an expiration, and tap \"Generate token\".")
        SetupStepRow("3", "Copy the token starting with ghp_ (GitHub only shows it once) and paste it back into DeviceGuard. Leave \"Save encrypted\" checked so you don't need to re-enter it.")
        SetupStepRow("4", "Leave the repo name as \"deviceguard-apk-builder\" (or pick your own), turn Offline Mode OFF, and tap \"Compile ZIP → APK on GitHub\".")

        HorizontalDivider()

        Text(
          text = "Using Fine-Grained tokens (github_pat_)? Grant Repository permissions: Contents, Actions, Workflows, and Administration (Read & Write).",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "Troubleshooting: If a build fails with 403, re-check the \"workflow\" scope on your token. Never share your token with anyone.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Got It")
      }
    },
  )
}

@Composable
private fun SetupStepRow(number: String, body: String) {
  Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Surface(
      color = MaterialTheme.colorScheme.primaryContainer,
      shape = RoundedCornerShape(999.dp),
      modifier = Modifier.size(22.dp),
    ) {
      androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
        Text(
          text = number,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
    }
    Text(
      text = body,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
  }
}
