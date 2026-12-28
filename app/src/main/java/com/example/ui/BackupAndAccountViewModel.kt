package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.backup.LocalBackupManager
import com.example.core.scanner.RemediationExecutor
import com.example.data.cloud.CloudBackup
import com.example.data.cloud.CloudBackupRepository
import com.example.data.cloud.CloudBackupsStreamState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupUiState(
  val isBusy: Boolean = false,
  val busyMessage: String = "",
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val pendingSaveFolderZip: File? = null,
  val lastFolderBackupSummary: String? = null,
  val lastCloudBackupLabel: String? = null,
)

class BackupAndAccountViewModel(
  private val cloudBackupRepository: CloudBackupRepository,
  private val localBackupManager: LocalBackupManager,
  private val remediationExecutor: RemediationExecutor,
) : ViewModel() {

  private val _uiState = MutableStateFlow(BackupUiState())
  val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

  private fun safeCurrentUser() = runCatching { Firebase.auth.currentUser }.getOrNull()

  val cloudBackupsState: StateFlow<CloudBackupsStreamState> =
    cloudBackupRepository.observeBackups()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = if (safeCurrentUser() != null) {
          CloudBackupsStreamState.Loading
        } else {
          CloudBackupsStreamState.SignedOut
        },
      )

  init {
    viewModelScope.launch {
      val user = safeCurrentUser()
      if (user != null) {
        cloudBackupRepository.upsertUserProfile(user.displayName)
      }
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
  }

  fun clearPendingFolderZip() {
    _uiState.update { it.copy(pendingSaveFolderZip = null) }
  }

  fun backupAppToGoogleAccount(customLabel: String = "") {
    if (_uiState.value.isBusy) return
    if (safeCurrentUser() == null) {
      _uiState.update {
        it.copy(errorMessage = "Sign in with Google first to save backups to your Google account.")
      }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isBusy = true,
          busyMessage = "Preparing encrypted cloud snapshot…",
          statusMessage = null,
          errorMessage = null,
        )
      }
      val bundleResult = runCatching { localBackupManager.buildAppBackupBundle(forCloud = true) }
      val bundle = bundleResult.getOrElse { err ->
        _uiState.update {
          it.copy(isBusy = false, errorMessage = err.message ?: "Failed to collect app data.")
        }
        return@launch
      }

      val defaultLabel = "Cloud Backup " +
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
      val label = customLabel.trim().ifBlank { defaultLabel }

      val saveResult = cloudBackupRepository.saveCloudBackup(
        label = label,
        payloadJson = bundle.json,
        checksumSha256 = bundle.checksumSha256,
        scanCount = bundle.scanCount,
        malwareLogCount = bundle.malwareLogCount,
        chatCount = bundle.chatCount,
        checklistCount = bundle.checklistCount,
      )

      saveResult
        .onSuccess {
          val kb = (bundle.sizeBytes / 1024.0).coerceAtLeast(0.1)
          _uiState.update {
            it.copy(
              isBusy = false,
              lastCloudBackupLabel = label,
              statusMessage = "Saved \"$label\" to your Google account (${String.format(Locale.US, "%.1f KB", kb)}).",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = err.message ?: "Could not upload backup to Google account.",
            )
          }
        }
    }
  }

  fun restoreFromCloudBackup(backup: CloudBackup) {
    if (_uiState.value.isBusy) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isBusy = true,
          busyMessage = "Verifying checksum & restoring backup…",
          statusMessage = null,
          errorMessage = null,
        )
      }
      val result = runCatching {
        localBackupManager.restoreFromJsonPayload(
          payloadJson = backup.payloadJson,
          expectedChecksumSha256 = backup.checksumSha256,
        )
      }
      result
        .onSuccess { s ->
          _uiState.update {
            it.copy(
              isBusy = false,
              statusMessage = "Restored ${s.scansRestored} scans, ${s.malwareLogsRestored} virus logs, ${s.chatsRestored} chats & ${s.checklistRestored} checklist items (SHA-256 verified).",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(isBusy = false, errorMessage = err.message ?: "Could not restore cloud backup.")
          }
        }
    }
  }

  fun deleteCloudBackup(backup: CloudBackup) {
    if (_uiState.value.isBusy) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(isBusy = true, busyMessage = "Deleting cloud backup…", statusMessage = null, errorMessage = null)
      }
      cloudBackupRepository.deleteBackup(backup.id)
        .onSuccess {
          _uiState.update {
            it.copy(isBusy = false, statusMessage = "Deleted \"${backup.label}\" from your Google account.")
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(isBusy = false, errorMessage = err.message ?: "Failed to delete backup.")
          }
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

  fun shareAppBackupToCloudDrive() {
    if (_uiState.value.isBusy) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(isBusy = true, busyMessage = "Creating ZIP for Google Drive / OneDrive…", statusMessage = null, errorMessage = null)
      }
      localBackupManager.createShareableAppBackupZip()
        .onSuccess { (file, _) ->
          remediationExecutor.shareFile(
            file = file,
            mimeType = "application/zip",
            subject = "Fast-Test Optimizer (AI) Backup — Choose Google Drive or OneDrive",
          )
          _uiState.update {
            it.copy(
              isBusy = false,
              statusMessage = "Backup ZIP ready! Pick Google Drive, OneDrive, or Files in the share sheet.",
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
              statusMessage = "Folder archive ready ($summary). Save it locally or upload to Google Drive / OneDrive.",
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

  fun sharePendingFolderZipToCloud() {
    val file = _uiState.value.pendingSaveFolderZip ?: return
    remediationExecutor.shareFile(
      file = file,
      mimeType = "application/zip",
      subject = "Fast-Test Optimizer (AI) Phone Folder Backup — Google Drive / OneDrive",
    )
    _uiState.update {
      it.copy(statusMessage = "Choose Google Drive, OneDrive, or any destination in the share sheet.")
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
    private val cloudBackupRepository: CloudBackupRepository,
    private val localBackupManager: LocalBackupManager,
    private val remediationExecutor: RemediationExecutor,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return BackupAndAccountViewModel(
        cloudBackupRepository = cloudBackupRepository,
        localBackupManager = localBackupManager,
        remediationExecutor = remediationExecutor,
      ) as T
    }
  }
}
