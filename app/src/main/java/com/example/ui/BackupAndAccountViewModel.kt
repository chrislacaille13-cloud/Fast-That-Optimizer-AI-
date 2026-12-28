package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.backup.CloudSyncClient
import com.example.core.backup.LocalBackupManager
import com.example.core.scanner.RemediationExecutor
import com.example.data.CloudProviderMode
import com.example.data.UserPreferencesRepository
import com.example.data.UserSettings
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CloudConfigDraft(
  val mode: CloudProviderMode,
  val githubToken: String = "",
  val githubGistId: String = "",
  val githubRepo: String = "",
  val githubBranch: String = "main",
  val githubPath: String = "backups/deviceguard_cloud_backup.json",
  val customUrl: String = "",
  val customUsernameOrTable: String = "",
  val customSecret: String = "",
  val customSlotOrHeader: String = "primary",
)

data class BackupUiState(
  val isBusy: Boolean = false,
  val busyMessage: String = "",
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val pendingSaveFolderZip: File? = null,
  val lastFolderBackupSummary: String? = null,
  val settings: UserSettings = UserSettings(),
  val cloudTestBanner: String? = null,
)

/**
 * Manages on-device ZIP backups plus optional user-owned Cloud Sync
 * (GitHub Private Gist, GitHub Private Repo, WebDAV, Supabase REST, and Custom HTTPS).
 */
class BackupAndAccountViewModel(
  private val localBackupManager: LocalBackupManager,
  private val remediationExecutor: RemediationExecutor,
  private val preferencesRepository: UserPreferencesRepository,
  private val cloudSyncClient: CloudSyncClient,
) : ViewModel() {

  private val _uiState = MutableStateFlow(BackupUiState())
  val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      preferencesRepository.userSettings.collect { userSettings ->
        _uiState.update { it.copy(settings = userSettings) }
      }
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(statusMessage = null, errorMessage = null, cloudTestBanner = null) }
  }

  fun selectCloudProvider(mode: CloudProviderMode) {
    viewModelScope.launch {
      preferencesRepository.setCloudProviderMode(mode)
      _uiState.update { it.copy(cloudTestBanner = null, errorMessage = null) }
    }
  }

  fun saveCloudConfig(draft: CloudConfigDraft) {
    viewModelScope.launch {
      persistDraft(draft)
      _uiState.update {
        it.copy(
          statusMessage = "Saved ${draft.mode.label} sync configuration securely on-device.",
          errorMessage = null,
        )
      }
    }
  }

  fun testCloudConnection(draft: CloudConfigDraft) {
    if (_uiState.value.isBusy) return
    viewModelScope.launch {
      persistDraft(draft)
      val current = preferencesRepository.userSettings.first()
      _uiState.update {
        it.copy(
          isBusy = true,
          busyMessage = "Testing ${draft.mode.label} connection…",
          statusMessage = null,
          errorMessage = null,
          cloudTestBanner = null,
        )
      }
      cloudSyncClient.testConnection(current)
        .onSuccess { res ->
          _uiState.update {
            it.copy(
              isBusy = false,
              cloudTestBanner = res.detail,
              statusMessage = res.detail,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = err.message ?: "Cloud connection test failed.",
            )
          }
        }
    }
  }

  fun pushCloudBackup(draft: CloudConfigDraft) {
    if (_uiState.value.isBusy) return
    viewModelScope.launch {
      persistDraft(draft)
      val current = preferencesRepository.userSettings.first()
      if (current.offlineMode) {
        _uiState.update {
          it.copy(errorMessage = "Offline Mode is ON. Disable Offline Mode in Settings or Verify before syncing.")
        }
        return@launch
      }
      _uiState.update {
        it.copy(
          isBusy = true,
          busyMessage = "Encrypting snapshot & uploading to ${draft.mode.label}…",
          statusMessage = null,
          errorMessage = null,
        )
      }
      val bundle = localBackupManager.buildAppBackupBundle(forCloud = true)
      cloudSyncClient.pushBackup(current, bundle)
        .onSuccess { res ->
          if (!res.updatedGistId.isNullOrBlank() && res.updatedGistId != current.githubGistId) {
            preferencesRepository.updateGitHubGistId(res.updatedGistId)
          }
          preferencesRepository.recordCloudSyncResult(res.summary)
          _uiState.update {
            it.copy(
              isBusy = false,
              statusMessage = res.summary,
              cloudTestBanner = res.summary,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = err.message ?: "Cloud upload failed.",
            )
          }
        }
    }
  }

  fun restoreFromCloudBackup(draft: CloudConfigDraft) {
    if (_uiState.value.isBusy) return
    viewModelScope.launch {
      persistDraft(draft)
      val current = preferencesRepository.userSettings.first()
      if (current.offlineMode) {
        _uiState.update {
          it.copy(errorMessage = "Offline Mode is ON. Disable Offline Mode before pulling from cloud.")
        }
        return@launch
      }
      _uiState.update {
        it.copy(
          isBusy = true,
          busyMessage = "Downloading & verifying backup from ${draft.mode.label}…",
          statusMessage = null,
          errorMessage = null,
        )
      }
      cloudSyncClient.pullBackup(current)
        .onSuccess { pulled ->
          localBackupManager.restoreFromCloudEnvelopeOrRaw(pulled.rawJson)
            .onSuccess { s ->
              val checkLabel = if (s.verifiedChecksum) "SHA-256 verified" else "imported"
              val msg = "Cloud restored: ${s.scansRestored} scans, ${s.malwareLogsRestored} virus logs, ${s.chatsRestored} chats & ${s.checklistRestored} checklist items ($checkLabel)."
              preferencesRepository.recordCloudSyncResult(msg)
              _uiState.update {
                it.copy(
                  isBusy = false,
                  statusMessage = msg,
                  cloudTestBanner = pulled.summary,
                )
              }
            }
            .onFailure { err ->
              _uiState.update {
                it.copy(
                  isBusy = false,
                  errorMessage = err.message ?: "Downloaded cloud payload failed integrity verification.",
                )
              }
            }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = err.message ?: "Cloud restore failed.",
            )
          }
        }
    }
  }

  fun clearCloudCredentials() {
    viewModelScope.launch {
      preferencesRepository.clearCloudCredentials()
      _uiState.update {
        it.copy(
          statusMessage = "Cleared saved cloud tokens and endpoint settings from this device.",
          errorMessage = null,
          cloudTestBanner = null,
        )
      }
    }
  }

  private suspend fun persistDraft(draft: CloudConfigDraft) {
    when (draft.mode) {
      CloudProviderMode.NONE -> preferencesRepository.setCloudProviderMode(CloudProviderMode.NONE)
      CloudProviderMode.GITHUB_GIST, CloudProviderMode.GITHUB_REPO -> {
        preferencesRepository.saveGitHubCloudConfig(
          mode = draft.mode,
          token = draft.githubToken,
          gistId = draft.githubGistId,
          repoOwnerSlashName = draft.githubRepo,
          branch = draft.githubBranch,
          path = draft.githubPath,
        )
      }
      CloudProviderMode.WEBDAV, CloudProviderMode.SUPABASE, CloudProviderMode.CUSTOM_REST -> {
        preferencesRepository.saveCustomCloudConfig(
          mode = draft.mode,
          url = draft.customUrl,
          usernameOrTable = draft.customUsernameOrTable,
          secret = draft.customSecret,
          slotOrHeader = draft.customSlotOrHeader,
        )
      }
    }
  }

  fun exportAppBackupLocally(destUri: Uri) {
    if (_uiState.value.isBusy) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(isBusy = true, busyMessage = "Writing local backup ZIP…", statusMessage = null, errorMessage = null)
      }
      localBackupManager.writeAppBackupZipToUri(destUri)
        .onSuccess { bundle ->
          val kb = (bundle.sizeBytes / 1024.0).coerceAtLeast(0.1)
          _uiState.update {
            it.copy(
              isBusy = false,
              statusMessage = "Saved app backup ZIP locally (${bundle.scanCount} scans, ${bundle.chatCount} chats, ${String.format(Locale.US, "%.1f KB", kb)}).",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(isBusy = false, errorMessage = err.message ?: "Failed to save local backup.")
          }
        }
    }
  }

  fun shareAppBackupZip() {
    if (_uiState.value.isBusy) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(isBusy = true, busyMessage = "Preparing backup ZIP to save or share…", statusMessage = null, errorMessage = null)
      }
      localBackupManager.createShareableAppBackupZip()
        .onSuccess { (file, _) ->
          remediationExecutor.shareFile(
            file = file,
            mimeType = "application/zip",
            subject = "DeviceGuard - APK Builder Local Backup ZIP",
          )
          _uiState.update {
            it.copy(
              isBusy = false,
              statusMessage = "Backup ZIP ready! Pick Files or any destination in the share sheet.",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(isBusy = false, errorMessage = err.message ?: "Could not prepare backup ZIP.")
          }
        }
    }
  }

  fun backupPhoneFolder(treeUri: Uri) {
    if (_uiState.value.isBusy) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isBusy = true,
          busyMessage = "Archiving selected phone folder + app data…",
          statusMessage = null,
          errorMessage = null,
          pendingSaveFolderZip = null,
        )
      }
      localBackupManager.createFolderBackupZip(treeUri)
        .onSuccess { res ->
          val mb = res.totalBytes / (1024.0 * 1024.0)
          val summary = "${res.fileCount} files • ${String.format(Locale.US, "%.2f MB", mb)} • SHA-256 ${res.checksumSha256.take(10)}…"
          _uiState.update {
            it.copy(
              isBusy = false,
              pendingSaveFolderZip = res.zipFile,
              lastFolderBackupSummary = summary,
              statusMessage = "Folder archive ready ($summary). Save it to your phone or share the ZIP.",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(isBusy = false, errorMessage = err.message ?: "Could not archive selected folder.")
          }
        }
    }
  }

  fun savePendingFolderZipToUri(destUri: Uri) {
    val file = _uiState.value.pendingSaveFolderZip ?: return
    viewModelScope.launch {
      _uiState.update {
        it.copy(isBusy = true, busyMessage = "Saving folder backup ZIP…", statusMessage = null, errorMessage = null)
      }
      localBackupManager.copyFileToUri(file, destUri)
        .onSuccess {
          _uiState.update {
            it.copy(
              isBusy = false,
              statusMessage = "Phone folder backup ZIP saved to your chosen location.",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(isBusy = false, errorMessage = err.message ?: "Could not save folder backup ZIP.")
          }
        }
    }
  }

  fun sharePendingFolderZip() {
    val file = _uiState.value.pendingSaveFolderZip ?: return
    remediationExecutor.shareFile(
      file = file,
      mimeType = "application/zip",
      subject = "DeviceGuard - APK Builder Phone Folder Backup ZIP",
    )
    _uiState.update {
      it.copy(statusMessage = "Backup ZIP ready! Pick any local folder or app in the share sheet.")
    }
  }

  fun restoreFromLocalZip(zipUri: Uri) {
    if (_uiState.value.isBusy) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(isBusy = true, busyMessage = "Verifying ZIP & restoring app data…", statusMessage = null, errorMessage = null)
      }
      localBackupManager.restoreFromBackupZipUri(zipUri)
        .onSuccess { s ->
          val checkLabel = if (s.verifiedChecksum) "checksum verified" else "imported"
          _uiState.update {
            it.copy(
              isBusy = false,
              statusMessage = "Restored ${s.scansRestored} scans, ${s.malwareLogsRestored} virus logs, ${s.chatsRestored} chats & ${s.checklistRestored} checklist items ($checkLabel).",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(isBusy = false, errorMessage = err.message ?: "Selected ZIP is not a valid backup.")
          }
        }
    }
  }

  class Factory(
    private val localBackupManager: LocalBackupManager,
    private val remediationExecutor: RemediationExecutor,
    private val preferencesRepository: UserPreferencesRepository,
    private val cloudSyncClient: CloudSyncClient,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return BackupAndAccountViewModel(
        localBackupManager = localBackupManager,
        remediationExecutor = remediationExecutor,
        preferencesRepository = preferencesRepository,
        cloudSyncClient = cloudSyncClient,
      ) as T
    }
  }
}
