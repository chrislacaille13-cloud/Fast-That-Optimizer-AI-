package com.example.ui

import android.app.Application
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SecurityAndAiRepository
import com.example.data.local.AiConversationEntity
import com.example.data.local.AiMessageEntity
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "AiStudioViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L
private const val MAX_IMAGE_DIM_PX = 1280

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
  "unavailable", "overloaded", "high demand", "resource exhausted",
  "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

data class AiStudioUiState(
  val activeConversationId: Long? = null,
  val activeMode: AiStudioMode = AiStudioMode.PRIVATE_CHAT,
  val aspectChoice: ImageAspectChoice = ImageAspectChoice.SQUARE,
  val isGenerating: Boolean = false,
  val isGeneratingImage: Boolean = false,
  val streamingText: String = "",
  val errorMessage: String? = null,
  val pendingAttachment: PendingAttachment? = null,
  val pendingImagePath: String? = null,
  val pendingInputDraft: String = "",
  val searchQuery: String = "",
)

class AiStudioViewModel(
  application: Application,
  private val repository: SecurityAndAiRepository,
) : AndroidViewModel(application) {

  private val aiImagesDir: File by lazy {
    File(getApplication<Application>().filesDir, "ai_images").apply { mkdirs() }
  }

  private val _uiState = MutableStateFlow(AiStudioUiState())
  val uiState: StateFlow<AiStudioUiState> = _uiState.asStateFlow()

  val conversations: StateFlow<List<AiConversationEntity>> = repository
    .observeConversations()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

  @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
  val messages: StateFlow<List<AiMessageEntity>> = _uiState
    .flatMapLatest { state ->
      val convId = state.activeConversationId
      if (convId == null) flowOf(emptyList()) else repository.observeMessages(convId)
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val events: SharedFlow<String> = _events.asSharedFlow()

  private var generationJob: Job? = null

  private fun isFirebaseConfigured(): Boolean =
    runCatching { FirebaseApp.getApps(getApplication()).isNotEmpty() }.getOrDefault(false)

  private fun createTextModel(modelName: String, level: ThinkingLevel, mode: AiStudioMode): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = content { text(mode.systemInstruction) },
    )

  private fun createImageModel(aspectChoice: ImageAspectChoice): GenerativeModel {
    val ratio = when (aspectChoice) {
      ImageAspectChoice.SQUARE -> AspectRatio.SQUARE_1x1
      ImageAspectChoice.LANDSCAPE -> AspectRatio.LANDSCAPE_16x9
      ImageAspectChoice.PORTRAIT -> AspectRatio.PORTRAIT_9x16
    }
    return Firebase.ai.generativeModel(
      // Latest Firebase AI Logic image generation model; omit ThinkingLevel.LOW for image models.
      modelName = "gemini-nano-banana-2.1",
      generationConfig = generationConfig {
        responseModalities = listOf(ResponseModality.IMAGE)
        imageConfig = ImageConfig.builder()
          .setAspectRatio(ratio)
          .setImageSize(ImageSize.SIZE_1K)
          .build()
      },
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase()
      if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
      return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
    }
    return false
  }

  private suspend fun <T> runTextWithFallback(mode: AiStudioMode, block: suspend (GenerativeModel) -> T): T {
    val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, mode)
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary model transient error; falling back", e)
    }
    val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, mode)
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  fun selectMode(mode: AiStudioMode) {
    _uiState.update { it.copy(activeMode = mode, errorMessage = null) }
    val convId = _uiState.value.activeConversationId
    if (convId != null) {
      viewModelScope.launch { repository.updateConversationMode(convId, mode.id) }
    }
  }

  fun selectAspect(choice: ImageAspectChoice) {
    _uiState.update { it.copy(aspectChoice = choice) }
  }

  fun updateDraft(text: String) {
    _uiState.update { it.copy(pendingInputDraft = text) }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun attachContext(label: String, content: String) {
    _uiState.update { it.copy(pendingAttachment = PendingAttachment(label, content)) }
    _events.tryEmit("Attached: $label")
  }

  fun clearAttachment() {
    _uiState.update { it.copy(pendingAttachment = null) }
  }

  fun clearPendingImage() {
    val old = _uiState.value.pendingImagePath
    _uiState.update { it.copy(pendingImagePath = null) }
    if (old != null) {
      viewModelScope.launch(Dispatchers.IO) { runCatching { File(old).delete() } }
    }
  }

  fun attachImageUri(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        val ctx = getApplication<Application>()
        val bitmap = decodeAndScaleBitmap(ctx, uri, MAX_IMAGE_DIM_PX)
          ?: error("Could not decode the selected image.")
        val dest = File(aiImagesDir, "attach_${System.currentTimeMillis()}.jpg")
        FileOutputStream(dest).use { fos ->
          bitmap.compress(Bitmap.CompressFormat.JPEG, 86, fos)
        }
        dest.absolutePath
      }.onSuccess { path ->
        _uiState.update { it.copy(pendingImagePath = path, errorMessage = null) }
        _events.tryEmit("Image attached")
      }.onFailure { err ->
        _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed to attach image.") }
      }
    }
  }

  fun openConversation(conv: AiConversationEntity) {
    cancelGeneration()
    _uiState.update {
      it.copy(
        activeConversationId = conv.id,
        activeMode = AiStudioMode.fromId(conv.mode),
        errorMessage = null,
        streamingText = "",
      )
    }
  }

  fun startNewChat(mode: AiStudioMode = _uiState.value.activeMode) {
    cancelGeneration()
    _uiState.update {
      it.copy(
        activeConversationId = null,
        activeMode = mode,
        errorMessage = null,
        streamingText = "",
        pendingAttachment = null,
        pendingImagePath = null,
      )
    }
  }

  fun launchWithContext(mode: AiStudioMode, attachmentLabel: String, attachmentBody: String, suggestedPrompt: String) {
    cancelGeneration()
    _uiState.update {
      it.copy(
        activeConversationId = null,
        activeMode = mode,
        pendingAttachment = PendingAttachment(attachmentLabel, attachmentBody),
        pendingInputDraft = suggestedPrompt,
        errorMessage = null,
        streamingText = "",
      )
    }
  }

  fun renameConversation(id: Long, title: String) {
    viewModelScope.launch { repository.renameConversation(id, title) }
  }

  fun deleteConversation(id: Long) {
    viewModelScope.launch {
      repository.deleteConversation(id)
      if (_uiState.value.activeConversationId == id) {
        _uiState.update { it.copy(activeConversationId = null, streamingText = "") }
      }
      _events.tryEmit("Chat deleted privately from device")
    }
  }

  fun clearAllChats() {
    cancelGeneration()
    viewModelScope.launch {
      repository.clearAllConversations(aiImagesDir)
      _uiState.update {
        it.copy(activeConversationId = null, streamingText = "", pendingAttachment = null, pendingImagePath = null)
      }
      _events.tryEmit("All private AI chats cleared")
    }
  }

  fun exportCurrentChat(onReady: (String, String) -> Unit) {
    val convId = _uiState.value.activeConversationId ?: return
    viewModelScope.launch {
      val md = repository.exportConversationAsMarkdown(convId)
      onReady("Fast-Test Optimizer (AI) Private Chat", md)
    }
  }

  fun cancelGeneration() {
    generationJob?.cancel()
    generationJob = null
    _uiState.update { it.copy(isGenerating = false, isGeneratingImage = false, streamingText = "") }
  }

  fun sendMessage(rawPrompt: String? = null) {
    val state = _uiState.value
    if (state.isGenerating || state.isGeneratingImage) return
    val promptText = (rawPrompt ?: state.pendingInputDraft).trim()
    val attachment = state.pendingAttachment
    val imagePath = state.pendingImagePath

    if (promptText.isEmpty() && imagePath == null && attachment == null) {
      _uiState.update { it.copy(errorMessage = "Enter a message, attach a photo, or select a report.") }
      return
    }

    val effectiveUserDisplay = if (promptText.isNotEmpty()) promptText else "Please analyze the attached item."
    val fullPrompt = buildString {
      if (attachment != null) {
        appendLine("=== ATTACHED CONTEXT: ${attachment.label} ===")
        appendLine(attachment.content)
        appendLine("=== END CONTEXT ===")
        appendLine()
      }
      append(effectiveUserDisplay)
    }

    _uiState.update {
      it.copy(
        pendingInputDraft = "",
        pendingAttachment = null,
        pendingImagePath = null,
        errorMessage = null,
      )
    }

    if (state.activeMode == AiStudioMode.IMAGE_STUDIO) {
      generateImageTurn(
        existingConvId = state.activeConversationId,
        promptText = effectiveUserDisplay,
        inputImagePath = imagePath,
        aspectChoice = state.aspectChoice,
      )
    } else {
      generateTextTurn(
        existingConvId = state.activeConversationId,
        mode = state.activeMode,
        displayUserText = effectiveUserDisplay,
        fullPrompt = fullPrompt,
        attachmentSummary = attachment?.label,
        imagePath = imagePath,
      )
    }
  }

  fun regenerateLastResponse() {
    val currentMsgs = messages.value
    val lastUser = currentMsgs.lastOrNull { it.role == "user" } ?: return
    val lastModel = currentMsgs.lastOrNull { it.role == "model" }
    val convId = _uiState.value.activeConversationId ?: return
    viewModelScope.launch {
      if (lastModel != null && lastModel.timestamp >= lastUser.timestamp) {
        repository.deleteMessage(lastModel.id)
      }
      if (_uiState.value.activeMode == AiStudioMode.IMAGE_STUDIO) {
        generateImageTurn(convId, lastUser.content, lastUser.imagePath, _uiState.value.aspectChoice, skipInsertUser = true)
      } else {
        generateTextTurn(
          existingConvId = convId,
          mode = _uiState.value.activeMode,
          displayUserText = lastUser.content,
          fullPrompt = lastUser.content,
          attachmentSummary = lastUser.attachmentSummary,
          imagePath = lastUser.imagePath,
          skipInsertUser = true,
        )
      }
    }
  }

  private fun generateTextTurn(
    existingConvId: Long?,
    mode: AiStudioMode,
    displayUserText: String,
    fullPrompt: String,
    attachmentSummary: String?,
    imagePath: String?,
    skipInsertUser: Boolean = false,
  ) {
    if (!isFirebaseConfigured()) {
      _uiState.update {
        it.copy(
          errorMessage = "Cloud AI isn't configured in this APK build (missing google-services.json). All local optimizer, scanner, app manager, and ZIP backup tools work offline.",
        )
      }
      return
    }
    generationJob = viewModelScope.launch {
      _uiState.update { it.copy(isGenerating = true, streamingText = "", errorMessage = null) }
      try {
        val convId = existingConvId ?: repository.createConversation(
          title = displayUserText.take(42).ifBlank { mode.label },
          mode = mode.id,
        )
        _uiState.update { it.copy(activeConversationId = convId) }

        val priorHistory = repository.getMessages(convId)
          .filter { it.imagePath == null || it.role == "user" }
          .takeLast(14)
          .map { msg ->
            content(if (msg.role == "user") "user" else "model") { text(msg.content) }
          }

        if (!skipInsertUser) {
          repository.addMessage(
            conversationId = convId,
            role = "user",
            content = displayUserText,
            imagePath = imagePath,
            attachmentSummary = attachmentSummary,
          )
        }

        val attachedBitmap = imagePath?.let { path ->
          withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path) }
        }

        val replyText = runTextWithFallback(mode) { model ->
          val chat = model.startChat(history = priorHistory)
          val buffer = StringBuilder()
          val requestContent: Content = content("user") {
            if (attachedBitmap != null) image(attachedBitmap)
            text(fullPrompt)
          }
          chat.sendMessageStream(requestContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
              buffer.append(delta)
              _uiState.update { it.copy(streamingText = buffer.toString()) }
            }
          }
          buffer.toString()
        }

        if (replyText.isNotBlank()) {
          repository.addMessage(
            conversationId = convId,
            role = "model",
            content = replyText,
          )
        } else {
          _uiState.update { it.copy(errorMessage = "AI returned an empty response. Please try again.") }
        }
      } catch (e: TimeoutCancellationException) {
        _uiState.update { it.copy(errorMessage = "Response timed out. Please retry with a shorter prompt.") }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "AI text generation failed", e)
        _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Generation failed. Check connection and try again.") }
      } finally {
        _uiState.update { it.copy(isGenerating = false, streamingText = "") }
      }
    }
  }

  private fun generateImageTurn(
    existingConvId: Long?,
    promptText: String,
    inputImagePath: String?,
    aspectChoice: ImageAspectChoice,
    skipInsertUser: Boolean = false,
  ) {
    if (!isFirebaseConfigured()) {
      _uiState.update {
        it.copy(
          errorMessage = "AI image generation isn't configured in this APK build (missing google-services.json). All local optimizer, scanner, app manager, and ZIP backup tools work offline.",
        )
      }
      return
    }
    generationJob = viewModelScope.launch {
      _uiState.update { it.copy(isGeneratingImage = true, errorMessage = null) }
      try {
        val convId = existingConvId ?: repository.createConversation(
          title = "Image: ${promptText.take(30)}",
          mode = AiStudioMode.IMAGE_STUDIO.id,
        )
        _uiState.update { it.copy(activeConversationId = convId) }

        if (!skipInsertUser) {
          repository.addMessage(
            conversationId = convId,
            role = "user",
            content = promptText,
            imagePath = inputImagePath,
          )
        }

        val inputBitmap = inputImagePath?.let { path ->
          withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path) }
        }

        val generatedBitmap = withTimeout(IMAGE_TIMEOUT_MS) {
          val model = createImageModel(aspectChoice)
          val response = if (inputBitmap != null) {
            model.generateContent(
              content {
                image(inputBitmap)
                text(promptText)
              }
            )
          } else {
            model.generateContent(promptText)
          }
          response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
            ?.image
        }

        if (generatedBitmap != null) {
          val savedPath = withContext(Dispatchers.IO) {
            val outFile = File(aiImagesDir, "gen_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
              generatedBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            outFile.absolutePath
          }
          repository.addMessage(
            conversationId = convId,
            role = "model",
            content = "Generated image (${aspectChoice.label}) for: $promptText",
            imagePath = savedPath,
          )
        } else {
          _uiState.update { it.copy(errorMessage = "No image was returned by the model.") }
        }
      } catch (e: TimeoutCancellationException) {
        _uiState.update { it.copy(errorMessage = "Image generation timed out after 60 seconds.") }
      } catch (e: QuotaExceededException) {
        _uiState.update {
          it.copy(
            errorMessage = "Image generation quota exceeded. Note: gemini-nano-banana-2.1 requires the Firebase Blaze pay-as-you-go plan."
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Image generation failed", e)
        _uiState.update {
          it.copy(
            errorMessage = e.localizedMessage
              ?: "Image generation failed. Verify Firebase Blaze plan & App Check are active."
          )
        }
      } finally {
        _uiState.update { it.copy(isGeneratingImage = false) }
      }
    }
  }

  fun saveImageToGallery(imagePath: String) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        val src = File(imagePath)
        require(src.exists()) { "Image file no longer exists." }
        val resolver = getApplication<Application>().contentResolver
        val values = ContentValues().apply {
          put(MediaStore.Images.Media.DISPLAY_NAME, "FastTestOptimizer_${System.currentTimeMillis()}.png")
          put(MediaStore.Images.Media.MIME_TYPE, "image/png")
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/FastTestOptimizer")
            put(MediaStore.Images.Media.IS_PENDING, 1)
          }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
          ?: error("Could not create gallery entry.")
        resolver.openOutputStream(uri)?.use { out ->
          src.inputStream().use { it.copyTo(out) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          values.clear()
          values.put(MediaStore.Images.Media.IS_PENDING, 0)
          resolver.update(uri, values, null, null)
        }
      }.onSuccess {
        _events.tryEmit("Image saved to Pictures/FastTestOptimizer")
      }.onFailure { err ->
        _events.tryEmit(err.localizedMessage ?: "Could not save image to gallery.")
      }
    }
  }

  private fun decodeAndScaleBitmap(context: Application, uri: Uri, maxDim: Int): Bitmap? {
    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
      val out = ByteArrayOutputStream()
      input.copyTo(out)
      out.toByteArray()
    } ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
      sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
  }

  class Factory(
    private val application: Application,
    private val repository: SecurityAndAiRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      AiStudioViewModel(application, repository) as T
  }
}
