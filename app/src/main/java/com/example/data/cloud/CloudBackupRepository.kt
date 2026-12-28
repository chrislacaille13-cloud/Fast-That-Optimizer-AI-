package com.example.data.cloud

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.R
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

sealed interface CloudBackupsStreamState {
  data object SignedOut : CloudBackupsStreamState
  data object Loading : CloudBackupsStreamState
  data class Success(val backups: List<CloudBackup>) : CloudBackupsStreamState
  data class Error(val message: String) : CloudBackupsStreamState
}

class CloudBackupRepository(private val context: Context) {

  private fun isFirebaseReady(): Boolean =
    runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

  private fun safeCurrentUser() =
    if (isFirebaseReady()) runCatching { Firebase.auth.currentUser }.getOrNull() else null

  private val firestore: FirebaseFirestore by lazy {
    if (!isFirebaseReady()) {
      throw IllegalStateException("Cloud backup is not configured for this build.")
    }
    val resId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
    val dbId = if (resId != 0) runCatching { context.getString(resId) }.getOrDefault("") else ""
    if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else throw IllegalStateException("Cloud backup is not configured for this build.")
  }

  private fun requireUserId(): String =
    safeCurrentUser()?.uid ?: throw IllegalStateException("Please sign in with Google first.")

  private fun deviceModelLabel(): String =
    "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android Device" }.take(120)

  suspend fun upsertUserProfile(displayName: String?): Result<Unit> {
    return try {
      val uid = requireUserId()
      val path = "users/$uid"
      val ref = firestore.collection("users").document(uid)
      val snap = ref.get().await()
      val safeName = displayName?.trim()?.take(120)?.ifBlank { "Google User" } ?: "Google User"
      val model = deviceModelLabel()
      if (!snap.exists()) {
        val data = hashMapOf<String, Any?>(
          "userId" to uid,
          "displayName" to safeName,
          "deviceModel" to model,
          "lastBackupAt" to null,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        ref.set(data).await()
      } else {
        val updates = hashMapOf<String, Any>(
          "displayName" to safeName,
          "deviceModel" to model,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        ref.update(updates).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/${safeCurrentUser()?.uid}")
      Result.failure(e)
    }
  }

  fun observeBackups(): Flow<CloudBackupsStreamState> {
    val uid = safeCurrentUser()?.uid
      ?: return kotlinx.coroutines.flow.flowOf(CloudBackupsStreamState.SignedOut)

    val path = "users/$uid/backups"
    return firestore.collection("users")
      .document(uid)
      .collection("backups")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(25)
      .snapshots()
      .map<_, CloudBackupsStreamState> { snapshot ->
        val items = snapshot.documents.mapNotNull { doc ->
          runCatching {
            doc.toObject(CloudBackup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          }.getOrNull()
        }
        CloudBackupsStreamState.Success(items)
      }
      .catch { error ->
        val fsError = generateSequence<Throwable>(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (error is CancellationException && fsError == null) throw error
        handleFirestoreError(error as? Exception ?: Exception(error), OperationType.LIST, path)
        emit(
          CloudBackupsStreamState.Error(
            fsError?.message ?: error.message ?: "Unable to sync cloud backups."
          )
        )
      }
  }

  suspend fun saveCloudBackup(
    label: String,
    payloadJson: String,
    checksumSha256: String,
    scanCount: Int,
    malwareLogCount: Int,
    chatCount: Int,
    checklistCount: Int,
  ): Result<String> {
    return try {
      val uid = requireUserId()
      val bytesLen = payloadJson.toByteArray(Charsets.UTF_8).size
      require(bytesLen in 2..900_000) { "Cloud backup payload must be under 900 KB." }
      require(checksumSha256.length == 64) { "Invalid backup integrity checksum." }

      val backupId = "bk_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
      val backupPath = "users/$uid/backups/$backupId"
      val backupRef = firestore.collection("users")
        .document(uid)
        .collection("backups")
        .document(backupId)

      val data = hashMapOf<String, Any>(
        "userId" to uid,
        "label" to label.trim().ifBlank { "App Backup" }.take(120),
        "deviceLabel" to deviceModelLabel(),
        "appVersion" to BuildConfig.VERSION_NAME.ifBlank { "1.0" }.take(32),
        "scanCount" to scanCount.coerceIn(0, 10_000),
        "malwareLogCount" to malwareLogCount.coerceIn(0, 10_000),
        "chatCount" to chatCount.coerceIn(0, 10_000),
        "checklistCount" to checklistCount.coerceIn(0, 10_000),
        "payloadJson" to payloadJson,
        "checksumSha256" to checksumSha256,
        "sizeBytes" to bytesLen,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )

      backupRef.set(data).await()

      // Best-effort update profile lastBackupAt
      runCatching {
        val profileRef = firestore.collection("users").document(uid)
        val snap = profileRef.get().await()
        if (snap.exists()) {
          profileRef.update(
            mapOf(
              "lastBackupAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        } else {
          upsertUserProfile(safeCurrentUser()?.displayName)
          profileRef.update(
            mapOf(
              "lastBackupAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      }

      Result.success(backupId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "users/${safeCurrentUser()?.uid}/backups")
      Result.failure(e)
    }
  }

  suspend fun renameBackup(backupId: String, newLabel: String): Result<Unit> {
    return try {
      val uid = requireUserId()
      val safeLabel = newLabel.trim().ifBlank { "App Backup" }.take(120)
      firestore.collection("users")
        .document(uid)
        .collection("backups")
        .document(backupId)
        .update(
          mapOf(
            "label" to safeLabel,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/${safeCurrentUser()?.uid}/backups/$backupId")
      Result.failure(e)
    }
  }

  suspend fun deleteBackup(backupId: String): Result<Unit> {
    return try {
      val uid = requireUserId()
      firestore.collection("users")
        .document(uid)
        .collection("backups")
        .document(backupId)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "users/${safeCurrentUser()?.uid}/backups/$backupId")
      Result.failure(e)
    }
  }
}
