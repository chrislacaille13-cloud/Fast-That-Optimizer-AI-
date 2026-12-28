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
import com.example.core.ai.AppBuildStack
import com.example.core.ai.OfflineAiEngine
import com.example.core.ai.OfflineAppProjectBuilder
import com.example.core.ai.OfflineArtSynth
import com.example.core.ai.OfflineBrainStats
import com.example.core.ai.OnlineAiClient
import com.example.data.SecurityAndAiRepository
import com.example.data.UserPreferencesRepository
import com.example.data.local.AiConversationEntity
import com.example.data.local.AiMessageEntity
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AiStudioViewModel"
private const val MAX_IMAGE_DIM_PX = 1280

data class AiStudioUiState(
  val activeConversationId: Long? = null,
  val activeMode: AiStudioMode = AiStudioMode.PRIVATE_CHAT,
  val selectedBuildStack: AppBuildStack = AppBuildStack.WEB_IN_APP,
  val aspectChoice: ImageAspectChoice = ImageAspectChoice.SQUARE,
  val isGenerating: Boolean = false,
  val isGeneratingImage: Boolean = false,
  val streamingText: String = "",
  val errorMessage: String? = null,
  val pendingAttachment: PendingAttachment? = null,
  val pendingImagePath: String? = null,
  val pendingInputDraft: String = "",
  val searchQuery: String = "",
  val brainStats: OfflineBrainStats? = null,
  val offlineMode: Boolean = false,
  val onlineAiEnabled: Boolean = false,
  val onlineAiApiKey: String = "",
  val onlineAiModel: String = "gemini-2.5-flash",
  val liveDeviceSummary: String? = null,
)

class AiStudioViewModel(
  application: Application,
  private val repository: SecurityAndAiRepository,
  private val offlineAiEngine: OfflineAiEngine,
  private val appProjectBuilder: OfflineAppProjectBuilder,
  private val onlineAiClient: OnlineAiClient,
  private val preferencesRepository: UserPreferencesRepository,
) : AndroidViewModel(application) {

  private val aiImagesDir: File by lazy {
    File(getApplication<Application>().filesDir, "ai_images").apply { mkdirs() }
  }

  private val _uiState = MutableStateFlow(AiStudioUiState())
  val uiState: StateFlow<AiStudioUiState> = _uiState.asStateFlow()

  init {
    refreshBrainStats()
    viewModelScope.launch {
      preferencesRepository.userSettings.collect { settings ->
        _uiState.update {
          it.copy(
            offlineMode = settings.offlineMode,
            onlineAiEnabled = settings.onlineAiEnabled,
            onlineAiApiKey = settings.onlineAiApiKey,
            onlineAiModel = settings.onlineAiModel,
          )
        }
      }
    }
  }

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

  fun selectBuildStack(stack: AppBuildStack) {
    _uiState.update { it.copy(selectedBuildStack = stack) }
  }

  fun updateDraft(text: String) {
    _uiState.update { it.copy(pendingInputDraft = text) }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun setOfflineMode(offline: Boolean) {
    _uiState.update { it.copy(offlineMode = offline) }
  }

  fun setLiveDeviceSummary(summary: String?) {
    _uiState.update { it.copy(liveDeviceSummary = summary) }
  }

  fun updateOnlineAiConfig(enabled: Boolean, apiKey: String, model: String) {
    viewModelScope.launch {
      preferencesRepository.setOnlineAiConfig(enabled, apiKey, model)
      _events.tryEmit(
        if (enabled) "Online AI Boost ON ($model)"
        else "Online AI turned OFF (100% Offline Neural Brain active)"
      )
    }
  }

  fun refreshBrainStats() {
    viewModelScope.launch {
      val stats = offlineAiEngine.getBrainStats()
      _uiState.update { it.copy(brainStats = stats) }
    }
  }

  fun trainModelOnText(title: String, rawText: String) {
    if (rawText.trim().length < 12) {
      _events.tryEmit("Enter at least 12 characters to train local memory.")
      return
    }
    viewModelScope.launch {
      val stats = offlineAiEngine.trainOnDocument(title, rawText)
      _uiState.update { it.copy(brainStats = stats) }
      _events.tryEmit("Trained local vectors (${stats.userTrainedChunks} custom chunk(s) active)")
    }
  }

  fun clearCustomTraining() {
    viewModelScope.launch {
      val stats = offlineAiEngine.clearUserTraining()
      _uiState.update { it.copy(brainStats = stats) }
      _events.tryEmit("Custom AI training memory cleared")
    }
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
      onReady("DeviceGuard - APK Builder Private Chat", md)
    }
  }

  fun exportGeneratedBuildToUri(zipPath: String, destUri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        val src = File(zipPath)
        require(src.exists()) { "Generated project ZIP no longer exists." }
        val out = getApplication<Application>().contentResolver.openOutputStream(destUri)
          ?: error("Could not open destination URI.")
        src.inputStream().use { input ->
          out.use { output -> input.copyTo(output) }
        }
      }.onSuccess {
        _events.tryEmit("Project ZIP saved successfully!")
      }.onFailure { err ->
        _events.tryEmit(err.localizedMessage ?: "Failed to save project ZIP.")
      }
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
    val stateSnapshot = _uiState.value

    generationJob = viewModelScope.launch {
      _uiState.update { it.copy(isGenerating = true, streamingText = "", errorMessage = null) }
      try {
        val convId = existingConvId ?: repository.createConversation(
          title = displayUserText.take(42).ifBlank { mode.label },
          mode = mode.id,
        )
        _uiState.update { it.copy(activeConversationId = convId) }

        val priorMsgs = repository.getMessages(convId)
          .filter { it.imagePath == null || it.role == "user" }
          .takeLast(14)

        if (!skipInsertUser) {
          repository.addMessage(
            conversationId = convId,
            role = "user",
            content = displayUserText,
            imagePath = imagePath,
            attachmentSummary = attachmentSummary,
          )
        }

        val historyPairs = priorMsgs.map { it.role to it.content }
        val settings = preferencesRepository.userSettings.first()
        val canUseOnline = settings.onlineAiEnabled && !settings.offlineMode && settings.onlineAiApiKey.isNotBlank()

        var modelContent = ""
        var buildTag: String? = null

        if (canUseOnline) {
          _uiState.update { it.copy(streamingText = "Contacting optional Online AI (${settings.onlineAiModel})…") }
          val stackSystemSuffix = if (mode == AiStudioMode.APP_BUILDER) {
            when (stateSnapshot.selectedBuildStack) {
              AppBuildStack.WEB_IN_APP -> "\nTARGET STACK: In-App Web / PWA (HTML/CSS/JS). Output files using === FILE: index.html ===, === FILE: styles.css ===, === FILE: app.js ===. Make it clean, dark-mode, responsive, mobile-friendly, and 100% offline with zero CDN dependencies."
              AppBuildStack.GRADLE_COMPOSE -> "\nTARGET STACK: Native Android Kotlin + Jetpack Compose Gradle project. Output === FILE: app/src/main/java/.../MainActivity.kt === with Material 3."
              AppBuildStack.FLUTTER -> "\nTARGET STACK: Flutter (Dart Material 3). Output === FILE: pubspec.yaml === and === FILE: lib/main.dart ===."
              AppBuildStack.REACT_NATIVE -> "\nTARGET STACK: React Native / Expo. Output === FILE: package.json === and === FILE: App.js ===."
            }
          } else ""
          val onlineRes = onlineAiClient.generateContent(
            apiKey = settings.onlineAiApiKey,
            model = settings.onlineAiModel,
            systemInstruction = mode.systemInstruction + stackSystemSuffix,
            prompt = buildString {
              if (!stateSnapshot.liveDeviceSummary.isNullOrBlank()) {
                appendLine("[Host Telemetry: ${stateSnapshot.liveDeviceSummary}]")
              }
              append(fullPrompt)
            },
            historyPairs = historyPairs,
            isAppBuilderMode = mode == AiStudioMode.APP_BUILDER,
          )
          if (onlineRes.isSuccess) {
            val res = onlineRes.getOrThrow()
            if (mode == AiStudioMode.APP_BUILDER) {
              val project = withContext(Dispatchers.IO) {
                appProjectBuilder.packageOnlineResponseIntoZip(displayUserText, res.text, stateSnapshot.selectedBuildStack)
              }
              modelContent = "[Online AI (${res.modelUsed}) • ${res.latencyMs}ms]\n\n${project.summaryMarkdown}"
              buildTag = "BUILD_ZIP::${project.zipFile.absolutePath}::${project.appName}::${project.filePaths.size}::${project.stack.id}"
            } else {
              modelContent = "[Online AI (${res.modelUsed}) • ${res.latencyMs}ms]\n\n${res.text}"
            }
          } else {
            val errMsg = onlineRes.exceptionOrNull()?.localizedMessage ?: "Network unavailable"
            _events.tryEmit("Online AI failed ($errMsg) — falling back to Offline Neural Brain")
          }
        }

        if (modelContent.isBlank()) {
          val response = offlineAiEngine.generateResponse(
            modeId = mode.id,
            prompt = fullPrompt,
            historyPairs = historyPairs,
            liveDeviceSummary = stateSnapshot.liveDeviceSummary,
            appBuildStack = stateSnapshot.selectedBuildStack,
          ) { partial ->
            _uiState.update { it.copy(streamingText = partial) }
          }
          modelContent = response.text
          response.generatedProject?.let { project ->
            buildTag = "BUILD_ZIP::${project.zipFile.absolutePath}::${project.appName}::${project.filePaths.size}::${project.stack.id}"
          }
        }

        val updatedStats = offlineAiEngine.getBrainStats()
        _uiState.update { it.copy(brainStats = updatedStats) }

        if (modelContent.isNotBlank()) {
          repository.addMessage(
            conversationId = convId,
            role = "model",
            content = modelContent,
            attachmentSummary = buildTag,
          )
        } else {
          _uiState.update { it.copy(errorMessage = "AI returned an empty response. Please try again.") }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "AI text generation failed", e)
        _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "AI generation failed. Please try again.") }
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
    generationJob = viewModelScope.launch {
      _uiState.update { it.copy(isGeneratingImage = true, errorMessage = null) }
      try {
        val convId = existingConvId ?: repository.createConversation(
          title = "Art: ${promptText.take(32)}",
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

        val (w, h) = when (aspectChoice) {
          ImageAspectChoice.SQUARE -> 768 to 768
          ImageAspectChoice.LANDSCAPE -> 960 to 540
          ImageAspectChoice.PORTRAIT -> 540 to 960
        }
        val generatedBitmap = withContext(Dispatchers.Default) {
          OfflineArtSynth.synthesizeImage(promptText, w, h)
        }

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
          content = "Synthesized offline art (${aspectChoice.label}) for: $promptText",
          imagePath = savedPath,
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Offline image synthesis failed", e)
        _uiState.update {
          it.copy(errorMessage = e.localizedMessage ?: "Offline image synthesis failed.")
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
          put(MediaStore.Images.Media.DISPLAY_NAME, "DeviceGuardVMAI_${System.currentTimeMillis()}.png")
          put(MediaStore.Images.Media.MIME_TYPE, "image/png")
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/DeviceGuardVMAI")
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
        _events.tryEmit("Image saved to Pictures/DeviceGuardVMAI")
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
    private val offlineAiEngine: OfflineAiEngine,
    private val appProjectBuilder: OfflineAppProjectBuilder,
    private val onlineAiClient: OnlineAiClient,
    private val preferencesRepository: UserPreferencesRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      AiStudioViewModel(
        application,
        repository,
        offlineAiEngine,
        appProjectBuilder,
        onlineAiClient,
        preferencesRepository,
      ) as T
  }
}
