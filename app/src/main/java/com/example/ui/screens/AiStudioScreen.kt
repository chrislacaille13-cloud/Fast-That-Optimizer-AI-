package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.AiConversationEntity
import com.example.data.local.AiMessageEntity
import com.example.ui.AiStudioMode
import com.example.ui.AiStudioUiState
import com.example.ui.ImageAspectChoice
import com.example.ui.components.AiHistorySheet
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.theme.LocalIntegrityColors
import java.io.File

@Composable
fun AiStudioScreen(
  uiState: AiStudioUiState,
  conversations: List<AiConversationEntity>,
  messages: List<AiMessageEntity>,
  integrityContextProvider: () -> String?,
  virusContextProvider: () -> String?,
  zipContextProvider: () -> String?,
  onSelectMode: (AiStudioMode) -> Unit,
  onSelectAspect: (ImageAspectChoice) -> Unit,
  onDraftChange: (String) -> Unit,
  onSend: () -> Unit,
  onStop: () -> Unit,
  onRegenerate: () -> Unit,
  onNewChat: () -> Unit,
  onOpenConversation: (AiConversationEntity) -> Unit,
  onRenameConversation: (Long, String) -> Unit,
  onDeleteConversation: (Long) -> Unit,
  onClearAllChats: () -> Unit,
  onSearchChange: (String) -> Unit,
  onExportCurrentChat: () -> Unit,
  onAttachImageUri: (android.net.Uri) -> Unit,
  onClearPendingImage: () -> Unit,
  onAttachContext: (String, String) -> Unit,
  onClearAttachment: () -> Unit,
  onSaveImageToGallery: (String) -> Unit,
  onShareImageFile: (File, String, String) -> Unit,
  onCopyText: (String) -> Unit,
  onShareText: (String) -> Unit,
  onOpenSettings: () -> Unit,
  onBack: (() -> Unit)? = null,
  resetTick: Int = 0,
  modifier: Modifier = Modifier,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }

  val palette = LocalIntegrityColors.current
  var showHistorySheet by remember { mutableStateOf(false) }
  var showAttachMenu by remember { mutableStateOf(false) }
  val listState = rememberLazyListState()

  LaunchedEffect(resetTick) {
    if (resetTick > 0) {
      showHistorySheet = false
      showAttachMenu = false
      listState.scrollToItem(0)
    }
  }

  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) onAttachImageUri(uri)
  }

  // Zero-permission speech-to-text via system RecognizerIntent
  val voiceLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data
        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
      if (!spoken.isNullOrBlank()) {
        val next = if (uiState.pendingInputDraft.isBlank()) spoken else "${uiState.pendingInputDraft} $spoken"
        onDraftChange(next)
      }
    }
  }

  val isBusy = uiState.isGenerating || uiState.isGeneratingImage

  LaunchedEffect(messages.size, uiState.streamingText.length) {
    val total = messages.size + if (uiState.streamingText.isNotEmpty() || uiState.isGeneratingImage) 1 else 0
    if (total > 0) {
      listState.animateScrollToItem(total)
    }
  }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier.fillMaxSize(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
    ) {
      // Compact Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = if (onBack != null) 4.dp else 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
      ) {
        if (onBack != null) {
          GuardIconButton(
            onClick = onBack,
            modifier = Modifier.testTag("ai_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          Spacer(modifier = Modifier.width(2.dp))
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(38.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
        ) {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Fast-Test Optimizer (AI) Studio",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = palette.pass, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Private on-device history • ${conversations.size} chat(s)",
              style = MaterialTheme.typography.labelSmall,
              color = palette.pass,
            )
          }
        }
        GuardIconButton(onClick = onNewChat, modifier = Modifier.testTag("ai_new_chat_button")) {
          Icon(Icons.Filled.AddComment, contentDescription = "New private chat", tint = MaterialTheme.colorScheme.primary)
        }
        GuardIconButton(onClick = { showHistorySheet = true }, modifier = Modifier.testTag("ai_open_history")) {
          Icon(Icons.Filled.History, contentDescription = "Private chat history", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GuardIconButton(onClick = onOpenSettings, modifier = Modifier.testTag("ai_open_settings")) {
          Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }

      // Mode Selector Strip
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 4.dp),
      ) {
        AiStudioMode.entries.forEach { mode ->
          FilterChip(
            selected = uiState.activeMode == mode,
            onClick = { onSelectMode(mode) },
            label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
            modifier = Modifier.testTag("ai_mode_${mode.id}"),
          )
        }
      }

      // Aspect ratio picker when in Image Studio
      if (uiState.activeMode == AiStudioMode.IMAGE_STUDIO) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        ) {
          Text("Ratio:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          ImageAspectChoice.entries.forEach { choice ->
            FilterChip(
              selected = uiState.aspectChoice == choice,
              onClick = { onSelectAspect(choice) },
              label = { Text(choice.label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
      }

      // Messages / Empty Starters Area
      LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        if (messages.isEmpty() && !isBusy) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                  text = uiState.activeMode.label,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = uiState.activeMode.shortHint,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "TRY A QUICK PROMPT",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.secondary,
                )
                uiState.activeMode.starters.forEach { (title, prompt) ->
                  GuardOutlinedButton(
                    onClick = { onDraftChange(prompt) },
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    ButtonLabel(title)
                  }
                }
              }
            }
          }
        }

        items(messages, key = { it.id }) { msg ->
          AiMessageBubble(
            message = msg,
            isLastModel = msg == messages.lastOrNull { it.role == "model" } && !isBusy,
            onCopy = onCopyText,
            onShare = onShareText,
            onRegenerate = onRegenerate,
            onSaveImage = onSaveImageToGallery,
            onShareImage = { path ->
              onShareImageFile(File(path), "image/png", "Fast-Test Optimizer (AI) Generated Image")
            },
          )
        }

        if (uiState.isGenerating) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Thinking & streaming…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (uiState.streamingText.isNotEmpty()) {
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = uiState.streamingText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                }
              }
            }
          }
        }

        if (uiState.isGeneratingImage) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp),
              ) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                  text = "Generating image (may take 30–60s)…",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                )
              }
            }
          }
        }

        if (uiState.errorMessage != null) {
          item {
            Surface(
              color = palette.failContainer,
              shape = MaterialTheme.shapes.medium,
              border = BorderStroke(1.dp, palette.fail.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = palette.fail, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(uiState.errorMessage, style = MaterialTheme.typography.bodySmall, color = palette.onFailContainer)
              }
            }
          }
        }
      }

      // Composer Dock
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
          // Pending attachment chips
          if (uiState.pendingAttachment != null || uiState.pendingImagePath != null) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            ) {
              uiState.pendingAttachment?.let { att ->
                InputChip(
                  selected = true,
                  onClick = onClearAttachment,
                  label = { Text(att.label, style = MaterialTheme.typography.labelSmall) },
                  trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove attachment", modifier = Modifier.size(14.dp)) },
                )
              }
              uiState.pendingImagePath?.let { path ->
                InputChip(
                  selected = true,
                  onClick = onClearPendingImage,
                  leadingIcon = {
                    AsyncImage(
                      model = File(path),
                      contentDescription = "Attached photo preview",
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)),
                    )
                  },
                  label = { Text("Image attached", style = MaterialTheme.typography.labelSmall) },
                  trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove image", modifier = Modifier.size(14.dp)) },
                )
              }
            }
          }

          Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
            // Context attach menu
            Box {
              GuardIconButton(onClick = { showAttachMenu = true }, modifier = Modifier.testTag("ai_attach_menu_button")) {
                Icon(Icons.Filled.AttachFile, contentDescription = "Attach scan report", tint = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }) {
                DropdownMenuItem(
                  text = { Text("Attach Integrity Scan") },
                  onClick = {
                    showAttachMenu = false
                    val ctx = integrityContextProvider()
                    if (ctx != null) onAttachContext("Integrity Scan", ctx)
                  },
                )
                DropdownMenuItem(
                  text = { Text("Attach Virus Scan Report") },
                  onClick = {
                    showAttachMenu = false
                    val ctx = virusContextProvider()
                    if (ctx != null) onAttachContext("Virus Scan", ctx)
                  },
                )
                DropdownMenuItem(
                  text = { Text("Attach ZIP Analysis Report") },
                  onClick = {
                    showAttachMenu = false
                    val ctx = zipContextProvider()
                    if (ctx != null) onAttachContext("ZIP Analysis", ctx)
                  },
                )
                DropdownMenuItem(
                  text = { Text("Attach Photo / Screenshot") },
                  leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                  onClick = {
                    showAttachMenu = false
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                  },
                )
              }
            }

            // Voice input (zero RECORD_AUDIO permission via RecognizerIntent)
            GuardIconButton(
              onClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                  putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                  putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your prompt")
                }
                runCatching { voiceLauncher.launch(intent) }
              },
              modifier = Modifier.testTag("ai_voice_button"),
            ) {
              Icon(Icons.Filled.Mic, contentDescription = "Voice input", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            OutlinedTextField(
              value = uiState.pendingInputDraft,
              onValueChange = onDraftChange,
              placeholder = {
                Text(
                  if (uiState.activeMode == AiStudioMode.IMAGE_STUDIO) "Describe an image to generate…"
                  else "Ask ${uiState.activeMode.label}…",
                  style = MaterialTheme.typography.bodySmall,
                )
              },
              maxLines = 4,
              modifier = Modifier
                .weight(1f)
                .testTag("ai_prompt_input"),
            )

            Spacer(modifier = Modifier.width(6.dp))

            if (isBusy) {
              GuardIconButton(onClick = onStop, modifier = Modifier.testTag("ai_stop_button")) {
                Icon(Icons.Filled.Stop, contentDescription = "Stop generating", tint = palette.fail)
              }
            } else {
              GuardIconButton(
                onClick = onSend,
                enabled = uiState.pendingInputDraft.isNotBlank() || uiState.pendingAttachment != null || uiState.pendingImagePath != null,
                modifier = Modifier.testTag("ai_send_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Send,
                  contentDescription = "Send prompt",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showHistorySheet) {
    AiHistorySheet(
      conversations = conversations,
      activeConversationId = uiState.activeConversationId,
      searchQuery = uiState.searchQuery,
      onSearchChange = onSearchChange,
      onSelectConversation = onOpenConversation,
      onNewChat = onNewChat,
      onRenameConversation = onRenameConversation,
      onDeleteConversation = onDeleteConversation,
      onExportCurrent = onExportCurrentChat,
      onClearAll = onClearAllChats,
      onDismiss = { showHistorySheet = false },
    )
  }
}

@Composable
private fun AiMessageBubble(
  message: AiMessageEntity,
  isLastModel: Boolean,
  onCopy: (String) -> Unit,
  onShare: (String) -> Unit,
  onRegenerate: () -> Unit,
  onSaveImage: (String) -> Unit,
  onShareImage: (String) -> Unit,
) {
  val palette = LocalIntegrityColors.current
  val isUser = message.role == "user"

  Row(
    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
      shape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (isUser) 16.dp else 4.dp,
        bottomEnd = if (isUser) 4.dp else 16.dp,
      ),
      border = BorderStroke(
        1.dp,
        if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else palette.cardBorder,
      ),
      modifier = Modifier.widthIn(max = 580.dp),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!message.attachmentSummary.isNullOrBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = "Context: ${message.attachmentSummary}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }

        if (!message.imagePath.isNullOrBlank() && File(message.imagePath).exists()) {
          AsyncImage(
            model = File(message.imagePath),
            contentDescription = if (isUser) "Attached image" else "AI generated image",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 320.dp)
              .clip(RoundedCornerShape(10.dp)),
          )
          if (!isUser) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              GuardIconButton(onClick = { onSaveImage(message.imagePath) }) {
                Icon(Icons.Filled.Download, contentDescription = "Save image to gallery", modifier = Modifier.size(18.dp))
              }
              GuardIconButton(onClick = { onShareImage(message.imagePath) }) {
                Icon(Icons.Filled.Share, contentDescription = "Share image", modifier = Modifier.size(18.dp))
              }
            }
          }
        }

        Text(
          text = message.content,
          style = MaterialTheme.typography.bodyMedium,
          color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onBackground,
        )

        if (!isUser) {
          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            GuardIconButton(onClick = { onCopy(message.content) }) {
              Icon(Icons.Filled.ContentCopy, contentDescription = "Copy response", modifier = Modifier.size(16.dp))
            }
            GuardIconButton(onClick = { onShare(message.content) }) {
              Icon(Icons.Filled.Share, contentDescription = "Share response", modifier = Modifier.size(16.dp))
            }
            if (isLastModel) {
              GuardIconButton(onClick = onRegenerate) {
                Icon(Icons.Filled.Refresh, contentDescription = "Regenerate response", modifier = Modifier.size(16.dp))
              }
            }
          }
        }
      }
    }
  }
}
