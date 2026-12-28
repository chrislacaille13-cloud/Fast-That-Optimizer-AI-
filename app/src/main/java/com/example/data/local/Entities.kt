package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "scan_records")
data class ScanRecordEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val timestampMillis: Long,
  val score: Int,
  val verdict: String,
  val passCount: Int,
  val warnCount: Int,
  val failCount: Int,
  val infoCount: Int,
  val rootSignalsFound: Int,
  val durationMs: Long,
  val deviceLabel: String,
  val androidRelease: String,
  val securityPatch: String,
  val verifiedBootState: String,
  val keystoreLevel: String,
  val checksJson: String,
)

@Entity(tableName = "checklist_steps")
data class ChecklistStepStateEntity(
  @PrimaryKey val stepId: String,
  val isCompleted: Boolean,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "ai_conversations")
data class AiConversationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val mode: String,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "ai_messages",
  foreignKeys = [
    ForeignKey(
      entity = AiConversationEntity::class,
      parentColumns = ["id"],
      childColumns = ["conversationId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["conversationId"])],
)
data class AiMessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val conversationId: Long,
  val role: String, // "user" or "model"
  val content: String,
  val imagePath: String? = null,
  val attachmentSummary: String? = null,
  val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "malware_scan_records")
data class MalwareScanEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val timestampMillis: Long,
  val targetLabel: String,
  val targetType: String, // "APPS_DEEP" or "FILE_INSPECT"
  val riskScore: Int,
  val verdict: String,
  val findingsCount: Int,
  val sha256: String,
  val summary: String,
)
