package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val deviceModel: String = "",
  val lastBackupAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudBackup(
  @DocumentId val id: String = "",
  val userId: String = "",
  val label: String = "",
  val deviceLabel: String = "",
  val appVersion: String = "",
  val scanCount: Int = 0,
  val malwareLogCount: Int = 0,
  val chatCount: Int = 0,
  val checklistCount: Int = 0,
  val payloadJson: String = "",
  val checksumSha256: String = "",
  val sizeBytes: Int = 0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)
