package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.CloudProviderMode
import com.example.data.UserSettings
import com.example.ui.CloudConfigDraft
import com.example.ui.theme.LocalIntegrityColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SUPABASE_SETUP_SQL = """create table if not exists deviceguard_backups (
  slot_id text primary key,
  app_name text,
  checksum_sha256 text,
  updated_at_millis bigint,
  payload_json text not null
);"""

@Composable
fun CloudSyncSection(
  settings: UserSettings,
  isBusy: Boolean,
  cloudTestBanner: String?,
  onSelectProvider: (CloudProviderMode) -> Unit,
  onSaveConfig: (CloudConfigDraft) -> Unit,
  onTestConnection: (CloudConfigDraft) -> Unit,
  onPushCloudBackup: (CloudConfigDraft) -> Unit,
  onRestoreFromCloud: (CloudConfigDraft) -> Unit,
  onClearCredentials: () -> Unit,
  onCopyText: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val integrityColors = LocalIntegrityColors.current

  var githubToken by rememberSaveable { mutableStateOf(settings.githubToken) }
  var githubGistId by rememberSaveable { mutableStateOf(settings.githubGistId) }
  var githubRepo by rememberSaveable { mutableStateOf(settings.githubRepoOwnerSlashName) }
  var githubBranch by rememberSaveable { mutableStateOf(settings.githubRepoBranch.ifBlank { "main" }) }
  var githubPath by rememberSaveable {
    mutableStateOf(settings.githubRepoPath.ifBlank { "backups/deviceguard_cloud_backup.json" })
  }
  var customUrl by rememberSaveable { mutableStateOf(settings.customCloudUrl) }
  var customUsernameOrTable by rememberSaveable { mutableStateOf(settings.customCloudUsername) }
  var customSecret by rememberSaveable { mutableStateOf(settings.customCloudSecret) }
  var customSlotOrHeader by rememberSaveable {
    mutableStateOf(settings.customCloudSlotOrHeader.ifBlank { "primary" })
  }
  var showSecret by rememberSaveable { mutableStateOf(false) }

  // Sync draft when DataStore clears or updates Gist ID automatically
  LaunchedEffect(settings.githubGistId, settings.githubToken, settings.customCloudSecret, settings.customCloudUrl) {
    if (settings.githubGistId.isNotBlank() && githubGistId != settings.githubGistId) {
      githubGistId = settings.githubGistId
    }
    if (settings.githubToken.isNotBlank() && githubToken.isEmpty()) {
      githubToken = settings.githubToken
    }
    if (settings.customCloudSecret.isNotBlank() && customSecret.isEmpty()) {
      customSecret = settings.customCloudSecret
    }
    if (settings.customCloudUrl.isNotBlank() && customUrl.isEmpty()) {
      customUrl = settings.customCloudUrl
    }
  }

  val mode = settings.cloudProviderMode
  val currentDraft = remember(
    mode,
    githubToken,
    githubGistId,
    githubRepo,
    githubBranch,
    githubPath,
    customUrl,
    customUsernameOrTable,
    customSecret,
    customSlotOrHeader,
  ) {
    CloudConfigDraft(
      mode = mode,
      githubToken = githubToken,
      githubGistId = githubGistId,
      githubRepo = githubRepo,
      githubBranch = githubBranch,
      githubPath = githubPath,
      customUrl = customUrl,
      customUsernameOrTable = customUsernameOrTable,
      customSecret = customSecret,
      customSlotOrHeader = customSlotOrHeader,
    )
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, integrityColors.cardBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.CloudSync,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "GitHub & Custom Cloud Save",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Pure-HTTPS sync (zero Firebase/GMS). Tokens are AES-256 encrypted on-device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (settings.offlineMode && mode != CloudProviderMode.NONE) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = integrityColors.warnContainer.copy(alpha = 0.7f),
          border = BorderStroke(1.dp, integrityColors.warn.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.WifiOff,
              contentDescription = "Offline Mode active",
              tint = integrityColors.warn,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Offline Mode is ON — outbound Cloud Sync is blocked until you re-enable networking.",
              style = MaterialTheme.typography.bodySmall,
              color = integrityColors.onWarnContainer,
            )
          }
        }
      }

      // Provider Selector Chips
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CloudProviderMode.entries.forEach { option ->
          FilterChip(
            selected = mode == option,
            onClick = { onSelectProvider(option) },
            label = { Text(option.label, style = MaterialTheme.typography.labelMedium) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("cloud_provider_${option.name.lowercase()}"),
          )
        }
      }

      Text(
        text = mode.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      when (mode) {
        CloudProviderMode.NONE -> Unit

        CloudProviderMode.GITHUB_GIST, CloudProviderMode.GITHUB_REPO -> {
          OutlinedTextField(
            value = githubToken,
            onValueChange = { githubToken = it },
            label = { Text("GitHub Personal Access Token (PAT)") },
            placeholder = { Text("github_pat_… or ghp_…") },
            singleLine = true,
            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              GuardIconButton(onClick = { showSecret = !showSecret }) {
                Icon(
                  imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = if (showSecret) "Hide token" else "Show token",
                )
              }
            },
            supportingText = {
              Text(
                if (mode == CloudProviderMode.GITHUB_GIST) {
                  "Create a classic PAT with 'gist' scope. Leave Gist ID blank on first save — it auto-creates a private Gist."
                } else {
                  "Use a Fine-Grained PAT with Contents: Read & Write on your chosen private repo."
                }
              )
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cloud_github_token_input"),
          )

          if (mode == CloudProviderMode.GITHUB_GIST) {
            OutlinedTextField(
              value = githubGistId,
              onValueChange = { githubGistId = it },
              label = { Text("Private Gist ID (optional)") },
              placeholder = { Text("Auto-filled on push or auto-found on restore") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("cloud_github_gist_id_input"),
            )
          } else {
            OutlinedTextField(
              value = githubRepo,
              onValueChange = { githubRepo = it },
              label = { Text("Private Repository (owner/repo)") },
              placeholder = { Text("yourname/deviceguard-backups") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("cloud_github_repo_input"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = githubBranch,
                onValueChange = { githubBranch = it },
                label = { Text("Branch") },
                singleLine = true,
                modifier = Modifier.weight(0.4f),
              )
              OutlinedTextField(
                value = githubPath,
                onValueChange = { githubPath = it },
                label = { Text("File path") },
                singleLine = true,
                modifier = Modifier.weight(0.6f),
              )
            }
          }
        }

        CloudProviderMode.WEBDAV -> {
          OutlinedTextField(
            value = customUrl,
            onValueChange = { customUrl = it },
            label = { Text("WebDAV Folder or File URL") },
            placeholder = { Text("https://cloud.example.com/remote.php/dav/files/user/DeviceGuard/") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cloud_webdav_url_input"),
          )
          OutlinedTextField(
            value = customUsernameOrTable,
            onValueChange = { customUsernameOrTable = it },
            label = { Text("Username (leave blank for Bearer token)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = customSecret,
            onValueChange = { customSecret = it },
            label = { Text("App Password or Bearer Token") },
            singleLine = true,
            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              GuardIconButton(onClick = { showSecret = !showSecret }) {
                Icon(
                  imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = if (showSecret) "Hide secret" else "Show secret",
                )
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cloud_webdav_secret_input"),
          )
        }

        CloudProviderMode.SUPABASE -> {
          OutlinedTextField(
            value = customUrl,
            onValueChange = { customUrl = it },
            label = { Text("Supabase Project URL") },
            placeholder = { Text("https://yourproject.supabase.co") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cloud_supabase_url_input"),
          )
          OutlinedTextField(
            value = customSecret,
            onValueChange = { customSecret = it },
            label = { Text("Supabase API Key (anon or service_role)") },
            singleLine = true,
            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              GuardIconButton(onClick = { showSecret = !showSecret }) {
                Icon(
                  imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = if (showSecret) "Hide key" else "Show key",
                )
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cloud_supabase_key_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = customUsernameOrTable,
              onValueChange = { customUsernameOrTable = it },
              label = { Text("Table name") },
              placeholder = { Text("deviceguard_backups") },
              singleLine = true,
              modifier = Modifier.weight(0.55f),
            )
            OutlinedTextField(
              value = customSlotOrHeader,
              onValueChange = { customSlotOrHeader = it },
              label = { Text("Slot ID") },
              placeholder = { Text("primary") },
              singleLine = true,
              modifier = Modifier.weight(0.45f),
            )
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, integrityColors.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Supabase SQL Schema",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                GuardOutlinedButton(
                  onClick = { onCopyText(SUPABASE_SETUP_SQL) },
                  modifier = Modifier.testTag("copy_supabase_sql_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy Supabase SQL",
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  ButtonLabel("Copy SQL")
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = SUPABASE_SETUP_SQL,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        CloudProviderMode.CUSTOM_REST -> {
          OutlinedTextField(
            value = customUrl,
            onValueChange = { customUrl = it },
            label = { Text("Custom HTTPS Backup Endpoint URL") },
            placeholder = { Text("https://api.yourdomain.com/deviceguard/backup") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cloud_custom_url_input"),
          )
          OutlinedTextField(
            value = customSecret,
            onValueChange = { customSecret = it },
            label = { Text("Bearer Token / Secret (optional)") },
            singleLine = true,
            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              GuardIconButton(onClick = { showSecret = !showSecret }) {
                Icon(
                  imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = if (showSecret) "Hide secret" else "Show secret",
                )
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cloud_custom_secret_input"),
          )
          OutlinedTextField(
            value = customSlotOrHeader,
            onValueChange = { customSlotOrHeader = it },
            label = { Text("Auth Header Name (default: Bearer)") },
            placeholder = { Text("primary = Authorization: Bearer … or X-API-Key") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      if (mode != CloudProviderMode.NONE) {
        if (!cloudTestBanner.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = integrityColors.passContainer.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, integrityColors.pass.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = integrityColors.pass,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = cloudTestBanner,
                style = MaterialTheme.typography.bodySmall,
                color = integrityColors.onPassContainer,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          GuardOutlinedButton(
            onClick = { onSaveConfig(currentDraft) },
            enabled = !isBusy,
            modifier = Modifier
              .weight(1f)
              .testTag("cloud_save_config_button"),
          ) {
            ButtonLabel("Save Config")
          }
          GuardOutlinedButton(
            onClick = { onTestConnection(currentDraft) },
            enabled = !isBusy && !settings.offlineMode,
            modifier = Modifier
              .weight(1f)
              .testTag("cloud_test_connection_button"),
          ) {
            ButtonLabel("Test Link")
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          GuardButton(
            onClick = { onPushCloudBackup(currentDraft) },
            enabled = !isBusy && !settings.offlineMode,
            modifier = Modifier
              .weight(1f)
              .testTag("cloud_push_backup_button"),
          ) {
            Icon(imageVector = Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            ButtonLabel("Cloud Save")
          }
          GuardOutlinedButton(
            onClick = { onRestoreFromCloud(currentDraft) },
            enabled = !isBusy && !settings.offlineMode,
            modifier = Modifier
              .weight(1f)
              .testTag("cloud_pull_restore_button"),
          ) {
            Icon(imageVector = Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            ButtonLabel("Cloud Restore")
          }
        }

        if (settings.lastCloudSyncAtMillis > 0L && settings.lastCloudSyncSummary.isNotBlank()) {
          HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
          val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
          Text(
            text = "Last sync (${fmt.format(Date(settings.lastCloudSyncAtMillis))}): ${settings.lastCloudSyncSummary}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        GuardTextButton(
          onClick = {
            githubToken = ""
            githubGistId = ""
            githubRepo = ""
            customUrl = ""
            customUsernameOrTable = ""
            customSecret = ""
            customSlotOrHeader = "primary"
            onClearCredentials()
          },
          enabled = !isBusy,
          modifier = Modifier.testTag("cloud_clear_credentials_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = null,
            tint = integrityColors.fail,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          ButtonLabel("Clear Saved Cloud Credentials", color = integrityColors.fail)
        }
      }
    }
  }
}
