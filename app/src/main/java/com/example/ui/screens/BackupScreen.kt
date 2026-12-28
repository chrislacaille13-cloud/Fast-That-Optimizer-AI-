package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CloudProviderMode
import com.example.ui.BackupUiState
import com.example.ui.CloudConfigDraft
import com.example.ui.components.ButtonLabel
import com.example.ui.components.CloudSyncSection
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.GuardTextButton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIntegrityColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(
  uiState: BackupUiState,
  onBack: () -> Unit,
  onExportAppZipLocal: (android.net.Uri) -> Unit,
  onShareAppBackupZip: () -> Unit,
  onBackupPhoneFolder: (android.net.Uri) -> Unit,
  onSavePendingFolderZip: (android.net.Uri) -> Unit,
  onSharePendingFolderZip: () -> Unit,
  onRestoreFromLocalZip: (android.net.Uri) -> Unit,
  onSelectCloudProvider: (CloudProviderMode) -> Unit,
  onSaveCloudConfig: (CloudConfigDraft) -> Unit,
  onTestCloudConnection: (CloudConfigDraft) -> Unit,
  onPushCloudBackup: (CloudConfigDraft) -> Unit,
  onRestoreFromCloud: (CloudConfigDraft) -> Unit,
  onClearCloudCredentials: () -> Unit,
  onCopyText: (String) -> Unit,
  onDismissBanner: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val integrityColors = LocalIntegrityColors.current

  val saveAppZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip")
  ) { uri ->
    if (uri != null) onExportAppZipLocal(uri)
  }

  val saveFolderZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip")
  ) { uri ->
    if (uri != null) onSavePendingFolderZip(uri)
  }

  val pickFolderLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree()
  ) { uri ->
    if (uri != null) onBackupPhoneFolder(uri)
  }

  val restoreZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) onRestoreFromLocalZip(uri)
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Top Back Bar
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          GuardIconButton(
            onClick = onBack,
            modifier = Modifier.testTag("backup_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Backup & Cloud Sync",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Local ZIP archives + GitHub, WebDAV & Supabase sync",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Busy progress banner
      if (uiState.isBusy) {
        item {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = uiState.busyMessage.ifBlank { "Working…" },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
              Spacer(modifier = Modifier.height(8.dp))
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
          }
        }
      }

      // Status / Error banners
      if (uiState.statusMessage != null) {
        item {
          BackupStatusBanner(
            text = uiState.statusMessage,
            isError = false,
            onDismiss = onDismissBanner,
          )
        }
      }
      if (uiState.errorMessage != null) {
        item {
          BackupStatusBanner(
            text = uiState.errorMessage,
            isError = true,
            onDismiss = onDismissBanner,
          )
        }
      }

      // Local-Only Privacy Card
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, integrityColors.pass.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(integrityColors.passContainer),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "Local backup only",
                tint = integrityColors.pass,
                modifier = Modifier.size(26.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "User-Owned Backup — Zero Account Lock-In",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Save locally as SHA-256 ZIP archives, or optionally sync over pure HTTPS to your own GitHub Gist/Repo, WebDAV, Supabase, or custom endpoint — zero Firebase or Google Sign-In.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item { SectionHeader(eyebrow = "GITHUB & CUSTOM CLOUD", title = "Cloud Save & Restore") }

      item {
        CloudSyncSection(
          settings = uiState.settings,
          isBusy = uiState.isBusy,
          cloudTestBanner = uiState.cloudTestBanner,
          onSelectProvider = onSelectCloudProvider,
          onSaveConfig = onSaveCloudConfig,
          onTestConnection = onTestCloudConnection,
          onPushCloudBackup = onPushCloudBackup,
          onRestoreFromCloud = onRestoreFromCloud,
          onClearCredentials = onClearCloudCredentials,
          onCopyText = onCopyText,
        )
      }

      item { SectionHeader(eyebrow = "APP SNAPSHOT", title = "App Backup ZIP") }

      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, integrityColors.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Exports your scans, virus logs, checklists, settings & saved local records with a SHA-256 integrity checksum.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            GuardButton(
              onClick = {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                saveAppZipLauncher.launch("DeviceGuard_APK_Builder_Backup_$stamp.zip")
              },
              enabled = !uiState.isBusy,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("save_local_backup_button"),
            ) {
              Icon(imageVector = Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              ButtonLabel(text = "Save App Backup Locally (ZIP)")
            }

            GuardOutlinedButton(
              onClick = {
                restoreZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
              },
              enabled = !uiState.isBusy,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("restore_local_zip_button"),
            ) {
              Icon(imageVector = Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              ButtonLabel(text = "Restore App from Backup ZIP")
            }

            GuardOutlinedButton(
              onClick = onShareAppBackupZip,
              enabled = !uiState.isBusy,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("share_local_zip_button"),
            ) {
              Icon(imageVector = Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              ButtonLabel(text = "Share Backup ZIP")
            }
          }
        }
      }

      item { SectionHeader(eyebrow = "PHONE STORAGE", title = "Phone Folder Archive") }

      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = integrityColors.infoContainer,
          border = BorderStroke(1.dp, integrityColors.info.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Filled.Info,
              contentDescription = "Android backup info",
              tint = integrityColors.info,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "Android blocks non-root apps from reading other apps' private /data/data folders. Here you can pick any accessible phone folder (Photos, Documents, Downloads, Music) and archive it offline with SHA-256 checksums + your app data.",
              style = MaterialTheme.typography.bodySmall,
              color = integrityColors.onInfoContainer,
            )
          }
        }
      }

      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, integrityColors.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Zero-Permission Folder ZIP",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Uses Android's built-in folder picker — no broad storage permissions requested.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            GuardButton(
              onClick = { pickFolderLauncher.launch(null) },
              enabled = !uiState.isBusy,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("backup_phone_folder_button"),
            ) {
              Icon(imageVector = Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              ButtonLabel(text = "Pick Phone Folder to Archive")
            }

            if (uiState.pendingSaveFolderZip != null) {
              HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
              uiState.lastFolderBackupSummary?.let { summary ->
                Text(
                  text = "Ready: $summary",
                  style = MaterialTheme.typography.labelSmall,
                  color = integrityColors.pass,
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                GuardOutlinedButton(
                  onClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    saveFolderZipLauncher.launch("PhoneFolder_Backup_$stamp.zip")
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("save_folder_zip_local_button"),
                ) {
                  ButtonLabel(text = "Save Local")
                }
                GuardButton(
                  onClick = onSharePendingFolderZip,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("share_folder_zip_button"),
                ) {
                  ButtonLabel(text = "Share ZIP")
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
private fun BackupStatusBanner(
  text: String,
  isError: Boolean,
  onDismiss: (() -> Unit)?,
) {
  val integrityColors = LocalIntegrityColors.current
  val bg = if (isError) integrityColors.failContainer else integrityColors.passContainer
  val fg = if (isError) integrityColors.onFailContainer else integrityColors.onPassContainer
  val icon = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle
  val iconTint = if (isError) integrityColors.fail else integrityColors.pass

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = bg,
    border = BorderStroke(1.dp, iconTint.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = if (isError) "Error" else "Success",
        tint = iconTint,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = fg,
        modifier = Modifier.weight(1f),
      )
      if (onDismiss != null) {
        GuardTextButton(onClick = onDismiss) {
          ButtonLabel(text = "OK", color = fg)
        }
      }
    }
  }
}
