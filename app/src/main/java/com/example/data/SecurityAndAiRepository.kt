package com.example.data

import com.example.data.local.AiConversationEntity
import com.example.data.local.AiMessageEntity
import com.example.data.local.DeviceGuardDao
import com.example.data.local.MalwareScanEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class SecurityAndAiRepository(private val dao: DeviceGuardDao) {

  // --- Private On-Device AI Conversations ---

  fun observeConversations(): Flow<List<AiConversationEntity>> = dao.observeAiConversations()

  fun observeMessages(conversationId: Long): Flow<List<AiMessageEntity>> =
    dao.observeMessagesForConversation(conversationId)

  suspend fun getMessages(conversationId: Long): List<AiMessageEntity> =
    dao.getMessagesForConversation(conversationId)

  suspend fun createConversation(title: String, mode: String): Long {
    val now = System.currentTimeMillis()
    return dao.insertAiConversation(
      AiConversationEntity(
        title = title.trim().ifEmpty { "New Chat" },
        mode = mode,
        createdAt = now,
        updatedAt = now,
      )
    )
  }

  suspend fun renameConversation(id: Long, newTitle: String) {
    val clean = newTitle.trim().take(60)
    if (clean.isNotEmpty()) {
      dao.renameAiConversation(id, clean)
    }
  }

  suspend fun updateConversationMode(id: Long, mode: String) {
    dao.updateAiConversationMode(id, mode)
  }

  suspend fun addMessage(
    conversationId: Long,
    role: String,
    content: String,
    imagePath: String? = null,
    attachmentSummary: String? = null,
  ): Long {
    val id = dao.insertAiMessage(
      AiMessageEntity(
        conversationId = conversationId,
        role = role,
        content = content,
        imagePath = imagePath,
        attachmentSummary = attachmentSummary,
        timestamp = System.currentTimeMillis(),
      )
    )
    dao.touchAiConversation(conversationId)
    return id
  }

  suspend fun deleteMessage(id: Long) {
    dao.deleteAiMessageById(id)
  }

  suspend fun deleteConversation(id: Long) {
    val messages = dao.getMessagesForConversation(id)
    withContext(Dispatchers.IO) {
      messages.mapNotNull { it.imagePath }.forEach { path ->
        runCatching { File(path).delete() }
      }
    }
    dao.deleteAiConversationById(id)
  }

  suspend fun clearAllConversations(aiImagesDir: File) {
    withContext(Dispatchers.IO) {
      runCatching {
        aiImagesDir.listFiles()?.forEach { it.delete() }
      }
    }
    dao.clearAllAiConversations()
  }

  suspend fun exportConversationAsMarkdown(conversationId: Long): String {
    val conv = dao.getAiConversationById(conversationId)
    val msgs = dao.getMessagesForConversation(conversationId)
    return buildString {
      appendLine("# ${conv?.title ?: "DeviceGuard - APK Builder Private AI Chat"}")
      appendLine("Mode: ${conv?.mode ?: "Chat"} • Stored privately on-device")
      appendLine()
      msgs.forEach { msg ->
        val speaker = if (msg.role == "user") "You" else "DeviceGuard - APK Builder AI"
        appendLine("## $speaker")
        if (!msg.attachmentSummary.isNullOrBlank()) {
          appendLine("> Attached context: ${msg.attachmentSummary}")
          appendLine()
        }
        if (!msg.imagePath.isNullOrBlank()) {
          appendLine("_[Image attachment: ${File(msg.imagePath).name}]_")
          appendLine()
        }
        appendLine(msg.content)
        appendLine()
      }
    }
  }

  // --- Local Malware Scan Logs ---

  fun observeMalwareHistory(): Flow<List<MalwareScanEntity>> = dao.observeMalwareHistory()

  suspend fun saveMalwareScan(
    targetLabel: String,
    targetType: String,
    riskScore: Int,
    verdict: String,
    findingsCount: Int,
    sha256: String,
    summary: String,
  ): Long = dao.insertMalwareScan(
    MalwareScanEntity(
      timestampMillis = System.currentTimeMillis(),
      targetLabel = targetLabel,
      targetType = targetType,
      riskScore = riskScore,
      verdict = verdict,
      findingsCount = findingsCount,
      sha256 = sha256,
      summary = summary,
    )
  )

  suspend fun deleteMalwareScan(id: Long) = dao.deleteMalwareScanById(id)

  suspend fun clearAllMalwareScans() = dao.clearAllMalwareScans()
}
