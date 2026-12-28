package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceGuardDao {

  @Query("SELECT * FROM scan_records ORDER BY timestampMillis DESC")
  fun observeAllScans(): Flow<List<ScanRecordEntity>>

  @Query("SELECT * FROM scan_records ORDER BY timestampMillis DESC LIMIT 1")
  suspend fun getLatestScan(): ScanRecordEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertScan(record: ScanRecordEntity): Long

  @Query("DELETE FROM scan_records WHERE id = :id")
  suspend fun deleteScanById(id: Long)

  @Query("DELETE FROM scan_records")
  suspend fun clearAllScans()

  @Query("SELECT * FROM checklist_steps")
  fun observeChecklistStates(): Flow<List<ChecklistStepStateEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertChecklistState(state: ChecklistStepStateEntity)

  @Query("DELETE FROM checklist_steps WHERE stepId IN (:stepIds)")
  suspend fun deleteChecklistStates(stepIds: List<String>)

  // Private on-device AI Conversations
  @Query("SELECT * FROM ai_conversations ORDER BY updatedAt DESC")
  fun observeAiConversations(): Flow<List<AiConversationEntity>>

  @Query("SELECT * FROM ai_conversations WHERE id = :id LIMIT 1")
  suspend fun getAiConversationById(id: Long): AiConversationEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAiConversation(conversation: AiConversationEntity): Long

  @Query("UPDATE ai_conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
  suspend fun renameAiConversation(id: Long, title: String, updatedAt: Long = System.currentTimeMillis())

  @Query("UPDATE ai_conversations SET mode = :mode, updatedAt = :updatedAt WHERE id = :id")
  suspend fun updateAiConversationMode(id: Long, mode: String, updatedAt: Long = System.currentTimeMillis())

  @Query("UPDATE ai_conversations SET updatedAt = :updatedAt WHERE id = :id")
  suspend fun touchAiConversation(id: Long, updatedAt: Long = System.currentTimeMillis())

  @Query("DELETE FROM ai_conversations WHERE id = :id")
  suspend fun deleteAiConversationById(id: Long)

  @Query("DELETE FROM ai_conversations")
  suspend fun clearAllAiConversations()

  // AI Messages
  @Query("SELECT * FROM ai_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
  fun observeMessagesForConversation(conversationId: Long): Flow<List<AiMessageEntity>>

  @Query("SELECT * FROM ai_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
  suspend fun getMessagesForConversation(conversationId: Long): List<AiMessageEntity>

  @Query("SELECT COUNT(*) FROM ai_messages WHERE conversationId = :conversationId")
  suspend fun countMessagesForConversation(conversationId: Long): Int

  @Query("SELECT * FROM ai_messages WHERE imagePath IS NOT NULL")
  suspend fun getAllMessagesWithImages(): List<AiMessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAiMessage(message: AiMessageEntity): Long

  @Query("DELETE FROM ai_messages WHERE id = :id")
  suspend fun deleteAiMessageById(id: Long)

  // Malware Scan Records
  @Query("SELECT * FROM malware_scan_records ORDER BY timestampMillis DESC LIMIT 50")
  fun observeMalwareHistory(): Flow<List<MalwareScanEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMalwareScan(record: MalwareScanEntity): Long

  @Query("DELETE FROM malware_scan_records WHERE id = :id")
  suspend fun deleteMalwareScanById(id: Long)

  @Query("DELETE FROM malware_scan_records")
  suspend fun clearAllMalwareScans()

  // One-shot Backup Export / Restore Helpers
  @Query("SELECT * FROM scan_records ORDER BY timestampMillis DESC")
  suspend fun getAllScansOnce(): List<ScanRecordEntity>

  @Query("SELECT * FROM checklist_steps")
  suspend fun getAllChecklistStatesOnce(): List<ChecklistStepStateEntity>

  @Query("SELECT * FROM malware_scan_records ORDER BY timestampMillis DESC")
  suspend fun getAllMalwareScansOnce(): List<MalwareScanEntity>

  @Query("SELECT * FROM ai_conversations ORDER BY updatedAt DESC")
  suspend fun getAllConversationsOnce(): List<AiConversationEntity>

  @Query("SELECT * FROM ai_messages ORDER BY timestamp ASC, id ASC")
  suspend fun getAllMessagesOnce(): List<AiMessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertScans(records: List<ScanRecordEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMalwareScans(records: List<MalwareScanEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertChecklistStates(states: List<ChecklistStepStateEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertConversations(conversations: List<AiConversationEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMessages(messages: List<AiMessageEntity>)
}
