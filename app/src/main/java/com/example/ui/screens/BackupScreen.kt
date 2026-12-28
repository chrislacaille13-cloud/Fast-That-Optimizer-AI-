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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.auth.LocalAccount
import com.example.data.cloud.CloudBackup
import com.example.data.cloud.CloudBackupsStreamState
import com.example.ui.BackupUiState
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.GuardTextButton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIntegrityColors
import com.google.firebase.auth.FirebaseUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(
  currentUser: FirebaseUser?,
  localAccount: LocalAccount? = null,
  isGoogleAvailable: Boolean = true,
  uiState: BackupUiState,
  cloudState: CloudBackupsStreamState,
  onBack: () -> Unit,
  onSignInClick: () -> Unit,
  onSignOut: () -> Unit,
  onBackupToGoogleAccount: (String) -> Unit,
  onRestoreCloudBackup: (CloudBackup) -> Unit,
  onDeleteCloudBackup: (CloudBackup) -> Unit,
  onExportAppZipLocal: (android.net.Uri) -> Unit,
  onShareAppBackupToDrive: () -> Unit,
  onBackupPhoneFolder: (android.net.Uri) -> Unit,
  onSavePendingFolderZip: (android.net.Uri) -> Unit,
  onSharePendingFolderZip: () -> Unit,
  onRestoreFromLocalZip: (android.net.Uri) -> Unit,
  onDismissBanner: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val integrityColors = LocalIntegrityColors.current
  var customLabel by remember { mutableStateOf("") }
  var pendingDeleteBackup by remember { mutableStateOf<CloudBackup?>(null) }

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
              text = "Account & Backup",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Google account cloud sync, local ZIP & Drive backup",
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
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(18.dp),
                )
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
          StatusBanner(
            text = uiState.statusMessage,
            isError = false,
            onDismiss = onDismissBanner,
          )
        }
      }
      if (uiState.errorMessage != null) {
        item {
          StatusBanner(
            text = uiState.errorMessage,
            isError = true,
            onDismiss = onDismissBanner,
          )
        }
      }

      // Google Account Card
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, integrityColors.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val photoUrl = currentUser?.photoUrl
            if (photoUrl != null) {
              AsyncImage(
                model = photoUrl,
                contentDescription = "Google profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(52.dp)
                  .clip(CircleShape),
              )
            } else {
              Box(
                modifier = Modifier
                  .size(52.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.AccountCircle,
                  contentDescription = "Google account",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(32.dp),
                )
              }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = when {
                  currentUser != null -> currentUser.displayName?.ifBlank { "Google User" } ?: "Google User"
                  localAccount != null -> localAccount.displayName
                  else -> "Not signed in"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = when {
                  currentUser != null -> "${currentUser.email ?: "Google Account"} • Cloud Ready"
                  localAccount != null -> "${localAccount.identifier} • Local Account (Offline)"
                  else -> "Guest mode — sign in or use ZIP backup"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            if (currentUser != null || localAccount != null) {
              GuardOutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("sign_out_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Logout,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                ButtonLabel(text = "Sign Out")
              }
            } else {
              GuardButton(
                onClick = onSignInClick,
                modifier = Modifier.testTag("backup_sign_in_button"),
              ) {
                ButtonLabel(text = "Sign In")
              }
            }
          }
        }
      }

      // Section: Save App to Google Account (Firestore)
      item { SectionHeader(eyebrow = "CLOUD SYNC", title = "Google Account Cloud Backup") }

      if (currentUser != null) {
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, integrityColors.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Filled.CloudUpload,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Save Everything in This App",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = "Syncs scans, virus logs, checklists, settings & AI chat history securely to your private Google account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              OutlinedTextField(
                value = customLabel,
                onValueChange = { customLabel = it.take(80) },
                label = { Text("Backup label (optional)") },
                placeholder = { Text("e.g. Before Gaming Mode tweak") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("cloud_backup_label_input"),
              )

              GuardButton(
                onClick = {
                  onBackupToGoogleAccount(customLabel)
                  customLabel = ""
                },
                enabled = !uiState.isBusy,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("backup_to_google_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Backup,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                ButtonLabel(text = "Back Up App to Google Account")
              }
            }
          }
        }
      }

      // Saved Cloud Backups List
      when (cloudState) {
        is CloudBackupsStreamState.SignedOut -> {
          item {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, integrityColors.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Filled.CloudQueue,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = if (isGoogleAvailable) {
                      "Google Account cloud backup is optional. Sign in anytime to save and sync your data across devices — or use Local, Drive & OneDrive ZIP backups below without Google."
                    } else {
                      "This APK build does not include Google/Firebase config (google-services.json), so Google Cloud Sync is disabled here. Your Local Account plus Local ZIP, Phone Folder Archive, and Drive/OneDrive Share below all work completely offline."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (isGoogleAvailable) {
                  GuardOutlinedButton(
                    onClick = onSignInClick,
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("cloud_section_sign_in_button"),
                  ) {
                    Icon(imageVector = Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    ButtonLabel(text = "Sign In with Google for Cloud Backup")
                  }
                }
              }
            }
          }
        }
        is CloudBackupsStreamState.Loading -> {
          item {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "Loading cloud backups…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        is CloudBackupsStreamState.Error -> {
          item {
            StatusBanner(
              text = cloudState.message,
              isError = true,
              onDismiss = null,
            )
          }
        }
        is CloudBackupsStreamState.Success -> {
          if (cloudState.backups.isEmpty()) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, integrityColors.cardBorder),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Filled.CloudQueue,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Text(
                    text = "No cloud backups saved yet. Tap above to save your first snapshot to Google.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else {
            items(cloudState.backups, key = { it.id }) { backup ->
              CloudBackupItemCard(
                backup = backup,
                enabled = !uiState.isBusy,
                onRestore = { onRestoreCloudBackup(backup) },
                onDelete = { pendingDeleteBackup = backup },
              )
            }
          }
        }
      }

      // Section: Local Storage, Phone Folder & Google Drive / OneDrive
      item { SectionHeader(eyebrow = "DEVICE & DRIVES", title = "Local, Google Drive & OneDrive") }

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
              text = "Android prevents non-root apps from dumping other apps' private /data/data folders or OS system images. Here you can back up any phone folder you choose (Photos, Documents, Downloads) plus all Fast-Test Optimizer (AI) data into a verified ZIP for local storage, Google Drive, or OneDrive.",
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
              text = "App Backup ZIP",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            GuardOutlinedButton(
              onClick = {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                saveAppZipLauncher.launch("FastTestOptimizer_Backup_$stamp.zip")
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
              onClick = onShareAppBackupToDrive,
              enabled = !uiState.isBusy,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("share_cloud_drive_button"),
            ) {
              Icon(imageVector = Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              ButtonLabel(text = "Send to Google Drive / OneDrive")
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

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
              text = "Phone Folder Backup (Zero Permission)",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Pick any phone folder (Documents, DCIM, Downloads, Music) to archive it with SHA-256 checksums + your app data.",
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
                    .testTag("share_folder_zip_cloud_button"),
                ) {
                  ButtonLabel(text = "Drive / OneDrive")
                }
              }
            }
          }
        }
      }
    }
  }

  pendingDeleteBackup?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDeleteBackup = null },
      title = { Text("Delete Cloud Backup?") },
      text = {
        Text("Remove \"${target.label}\" from your Google account? This cannot be undone.")
      },
      confirmButton = {
        GuardButton(
          onClick = {
            pendingDeleteBackup = null
            onDeleteCloudBackup(target)
          },
          modifier = Modifier.testTag("confirm_delete_backup_button"),
        ) {
          ButtonLabel(text = "Delete")
        }
      },
      dismissButton = {
        GuardTextButton(onClick = { pendingDeleteBackup = null }) {
          ButtonLabel(text = "Cancel")
        }
      },
    )
  }
}

@Composable
private fun CloudBackupItemCard(
  backup: CloudBackup,
  enabled: Boolean,
  onRestore: () -> Unit,
  onDelete: () -> Unit,
) {
  val integrityColors = LocalIntegrityColors.current
  val dateStr = backup.createdAt?.toDate()?.let {
    SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(it)
  } ?: "Syncing timestamp…"
  val kb = (backup.sizeBytes / 1024.0).coerceAtLeast(0.1)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, integrityColors.cardBorder),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("cloud_backup_card_${backup.id}"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = backup.label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "$dateStr • ${backup.deviceLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = String.format(Locale.US, "%.1f KB", kb),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = "${backup.scanCount} scans • ${backup.malwareLogCount} virus logs • ${backup.chatCount} chats • ${backup.checklistCount} checklist",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        GuardOutlinedButton(
          onClick = onRestore,
          enabled = enabled,
          modifier = Modifier
            .weight(1f)
            .testTag("restore_cloud_${backup.id}"),
        ) {
          Icon(imageVector = Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          ButtonLabel(text = "Restore")
        }
        GuardIconButton(
          onClick = onDelete,
          enabled = enabled,
          modifier = Modifier.testTag("delete_cloud_${backup.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Delete backup",
            tint = integrityColors.fail,
          )
        }
      }
    }
  }
}

@Composable
private fun StatusBanner(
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
