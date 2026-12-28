package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.ai.AppBuildStack
import com.example.data.local.AiConversationEntity
import com.example.data.local.AiMessageEntity
import com.example.ui.AiStudioMode
import com.example.ui.AiStudioUiState
import com.example.ui.ImageAspectChoice
import com.example.ui.components.AiHistorySheet
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.GuardTextButton
import com.example.ui.components.InAppWebPreviewDialog
import com.example.ui.theme.LocalIntegrityColors
import java.io.File

private data class BuildZipCardInfo(
  val zipPath: String,
  val appName: String,
  val fileCount: Int,
  val stack: AppBuildStack,
)

@Composable
fun AiStudioScreen(
  uiState: AiStudioUiState,
  conversations: List<AiConversationEntity>,
  messages: List<AiMessageEntity>,
  integrityContextProvider: () -> String?,
  virusContextProvider: () -> String?,
  zipContextProvider: () -> String?,
  onSelectMode: (AiStudioMode) -> Unit,
  onSelectBuildStack: (AppBuildStack) -> Unit = {},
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
  onAttachImageUri: (Uri) -> Unit,
  onClearPendingImage: () -> Unit,
  onAttachContext: (String, String) -> Unit,
  onClearAttachment: () -> Unit,
  onSaveImageToGallery: (String) -> Unit,
  onShareImageFile: (File, String, String) -> Unit,
  onSaveGeneratedZip: (String, Uri) -> Unit = { _, _ -> },
  onSaveProjectToLibrary: (File, String) -> Unit = { _, _ -> },
  onAuditGeneratedZip: (File) -> Unit = {},
  onUpdateOnlineAiConfig: (Boolean, String, String) -> Unit = { _, _, _ -> },
  onCopyText: (String) -> Unit,
  onShareText: (String) -> Unit,
  onOpenSettings: () -> Unit,
  onTrainModel: (String, String) -> Unit = { _, _ -> },
  onClearCustomTraining: () -> Unit = {},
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
  var showTrainBrainDialog by remember { mutableStateOf(false) }
  var showOnlineAiDialog by remember { mutableStateOf(false) }
  var previewWebTarget by remember { mutableStateOf<Pair<File, String>?>(null) }
  var pendingSaveZipPath by remember { mutableStateOf<String?>(null) }
  val listState = rememberLazyListState()

  val saveZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip")
  ) { uri ->
    val srcPath = pendingSaveZipPath
    pendingSaveZipPath = null
    if (uri != null && !srcPath.isNullOrBlank()) {
      onSaveGeneratedZip(srcPath, uri)
    }
  }

  LaunchedEffect(resetTick) {
    if (resetTick > 0) {
      showHistorySheet = false
      showAttachMenu = false
      showTrainBrainDialog = false
      showOnlineAiDialog = false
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
  val onlineActive = uiState.onlineAiEnabled && !uiState.offlineMode && uiState.onlineAiApiKey.isNotBlank()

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
            text = if (onlineActive) "DeviceGuard - APK Builder AI (Online)" else "Offline Neural AI",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          val stats = uiState.brainStats
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = if (onlineActive) Icons.Filled.Cloud else Icons.Filled.Lock,
              contentDescription = null,
              tint = if (onlineActive) palette.info else palette.pass,
              modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = when {
                onlineActive -> "${uiState.onlineAiModel} active • Zero Firebase"
                stats != null -> "100% Local • ${stats.totalKnowledgeChunks} vectors • ${stats.vocabularySize} vocab"
                else -> "100% Local • ${conversations.size} chat(s)"
              },
              style = MaterialTheme.typography.labelSmall,
              color = if (onlineActive) palette.info else palette.pass,
            )
          }
        }
        GuardIconButton(onClick = { showTrainBrainDialog = true }, modifier = Modifier.testTag("ai_train_brain_button")) {
          Icon(Icons.Filled.Psychology, contentDescription = "Inspect and train local AI brain", tint = MaterialTheme.colorScheme.secondary)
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

      // Engine status & Optional Online AI (OFF by default) chips
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 2.dp),
      ) {
        FilterChip(
          selected = !onlineActive,
          onClick = { showTrainBrainDialog = true },
          label = { Text("Offline Neural Brain (Train)", style = MaterialTheme.typography.labelSmall) },
          leadingIcon = { Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(14.dp)) },
          modifier = Modifier.testTag("ai_engine_offline_chip"),
        )
        FilterChip(
          selected = uiState.onlineAiEnabled && !uiState.offlineMode,
          onClick = { showOnlineAiDialog = true },
          label = {
            Text(
              text = when {
                uiState.offlineMode -> "Online AI: Blocked (Offline Mode)"
                uiState.onlineAiEnabled -> "Online AI: ON (${uiState.onlineAiModel})"
                else -> "Online AI: OFF (Optional)"
              },
              style = MaterialTheme.typography.labelSmall,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = if (onlineActive) Icons.Filled.Cloud else Icons.Filled.CloudOff,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
            )
          },
          modifier = Modifier.testTag("ai_online_toggle_chip"),
        )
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
            label = {
              Text(
                text = if (mode == AiStudioMode.APP_BUILDER) "★ ${mode.label}" else mode.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (mode == AiStudioMode.APP_BUILDER || uiState.activeMode == mode) FontWeight.Bold else FontWeight.Medium,
              )
            },
            modifier = Modifier.testTag("ai_mode_${mode.id}"),
          )
        }
      }

      if (uiState.activeMode != AiStudioMode.APP_BUILDER && messages.isEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onSelectMode(AiStudioMode.APP_BUILDER) }
            .testTag("ai_spotlight_app_builder"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.AutoAwesome,
              contentDescription = "Switch to Full App Builder",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Full App Builder (AI → ZIP → APK)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "Tap to build In-App Web/PWA, Android Gradle, Flutter, or React Native projects.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // App Build Stack picker when in Full App Builder mode (defaults to In-App Web / PWA)
      if (uiState.activeMode == AiStudioMode.APP_BUILDER) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("ai_build_stack_card"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "App Engine / Stack",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Surface(
                color = if (uiState.selectedBuildStack.isInAppCompatible) palette.passContainer else MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = uiState.selectedBuildStack.badge,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = if (uiState.selectedBuildStack.isInAppCompatible) palette.pass else MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            ) {
              AppBuildStack.entries.forEach { stack ->
                FilterChip(
                  selected = uiState.selectedBuildStack == stack,
                  onClick = { onSelectBuildStack(stack) },
                  label = {
                    Text(
                      text = stack.shortLabel,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = if (uiState.selectedBuildStack == stack) FontWeight.Bold else FontWeight.Normal,
                    )
                  },
                  modifier = Modifier.testTag("ai_stack_${stack.id}"),
                )
              }
            }
            Text(
              text = uiState.selectedBuildStack.description,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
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
            val isBuilder = uiState.activeMode == AiStudioMode.APP_BUILDER
            Surface(
              color = if (isBuilder) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f) else MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(if (isBuilder) 1.2.dp else 1.dp, if (isBuilder) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else palette.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                  text = if (isBuilder) "★ ${uiState.activeMode.label} (AI → ZIP → APK)" else uiState.activeMode.label,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = if (isBuilder) {
                    "Generates complete multi-file Android Studio + Jetpack Compose + GitHub Actions .zip project builds right on your device, ready for 1-tap APK compilation in APK Lab."
                  } else {
                    uiState.activeMode.shortHint
                  },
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
              onShareImageFile(File(path), "image/png", "DeviceGuard - APK Builder Art Synth Image")
            },
            onSaveBuildZip = { path, suggestedName ->
              pendingSaveZipPath = path
              saveZipLauncher.launch("${suggestedName.replace(" ", "_")}_Project.zip")
            },
            onShareBuildZip = { file, appName ->
              onShareImageFile(file, "application/zip", "DeviceGuard - APK Builder App Build — $appName")
            },
            onSaveBuildZipToLibrary = onSaveProjectToLibrary,
            onAuditBuildZip = onAuditGeneratedZip,
            onRunInApp = { file, appName -> previewWebTarget = file to appName },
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
                  Text(
                    text = if (uiState.activeMode == AiStudioMode.APP_BUILDER) "Building project files & ZIP…" else "Thinking & streaming…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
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
                  text = "Synthesizing offline procedural art…",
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
                  when (uiState.activeMode) {
                    AiStudioMode.IMAGE_STUDIO -> "Describe an image to generate…"
                    AiStudioMode.APP_BUILDER -> "Describe an app to build into a .zip…"
                    else -> "Ask ${uiState.activeMode.label}…"
                  },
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

  if (showTrainBrainDialog) {
    TrainBrainDialog(
      stats = uiState.brainStats,
      onTrain = onTrainModel,
      onClearCustom = onClearCustomTraining,
      onDismiss = { showTrainBrainDialog = false },
    )
  }

  if (showOnlineAiDialog) {
    OnlineAiConfigDialog(
      enabled = uiState.onlineAiEnabled,
      offlineMode = uiState.offlineMode,
      initialApiKey = uiState.onlineAiApiKey,
      initialModel = uiState.onlineAiModel,
      onSave = { enabled, key, model ->
        onUpdateOnlineAiConfig(enabled, key, model)
        showOnlineAiDialog = false
      },
      onDismiss = { showOnlineAiDialog = false },
    )
  }

  previewWebTarget?.let { (zipFile, appName) ->
    InAppWebPreviewDialog(
      zipFile = zipFile,
      appName = appName,
      onDismiss = { previewWebTarget = null },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnlineAiConfigDialog(
  enabled: Boolean,
  offlineMode: Boolean,
  initialApiKey: String,
  initialModel: String,
  onSave: (Boolean, String, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val freeKeyUrl = "https://aistudio.google.com/apikey"
  var isEnabled by remember(enabled) { mutableStateOf(enabled) }
  var apiKey by remember(initialApiKey) { mutableStateOf(initialApiKey) }
  var model by remember(initialModel) { mutableStateOf(initialModel.ifBlank { "gemini-2.5-flash" }) }
  var showSetupHelp by remember { mutableStateOf(initialApiKey.isBlank()) }
  val palette = LocalIntegrityColors.current

  val openFreeKeyPage: () -> Unit = {
    runCatching {
      context.startActivity(
        Intent(Intent.ACTION_VIEW, Uri.parse(freeKeyUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
      )
    }.onFailure {
      val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
      cm?.setPrimaryClip(ClipData.newPlainText("Gemini API Key URL", freeKeyUrl))
      Toast.makeText(context, "Could not open browser. Link copied instead!", Toast.LENGTH_SHORT).show()
    }
  }

  val copyFreeKeyLink = {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("Gemini API Key URL", freeKeyUrl))
    Toast.makeText(context, "Google AI Studio link copied!", Toast.LENGTH_SHORT).show()
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Optional Online AI Boost (OFF by Default)") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Offline Neural AI works with zero keys. Turn this ON only if you want optional cloud Gemini responses & custom multi-file App Builder generation. Uses pure HTTPS with zero Firebase so GitHub APK builds stay 100% clean.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (offlineMode) {
          Surface(
            color = palette.warnContainer.copy(alpha = 0.4f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, palette.warn),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "App Offline Mode is currently ON — outbound Online AI calls stay blocked until Offline Mode is turned off in Settings.",
              style = MaterialTheme.typography.labelSmall,
              color = palette.warn,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { isEnabled = !isEnabled },
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Enable Online AI Boost", style = MaterialTheme.typography.titleSmall)
            Text(
              text = if (isEnabled) "ON — uses your key below (falls back offline on error)" else "OFF — 100% Offline Neural Brain only",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = isEnabled,
            onCheckedChange = { isEnabled = it },
            modifier = Modifier.testTag("online_ai_switch"),
          )
        }
        OutlinedTextField(
          value = apiKey,
          onValueChange = { apiKey = it },
          label = { Text("Free Gemini API Key (Stored Locally)") },
          placeholder = { Text("AIza...") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth().testTag("online_ai_key_input"),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          GuardOutlinedButton(
            onClick = openFreeKeyPage,
            modifier = Modifier.weight(1f).testTag("online_ai_get_free_key_button"),
          ) {
            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            ButtonLabel("Get Free Key")
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
          }
          GuardTextButton(
            onClick = { showSetupHelp = !showSetupHelp },
            modifier = Modifier.testTag("online_ai_setup_help_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            ButtonLabel(if (showSetupHelp) "Hide Help" else "Setup Help")
          }
        }
        if (showSetupHelp) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "How to Get a Free Gemini API Key (2 min)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "1. Tap \"Get Free Key\" above to open aistudio.google.com/apikey.\n" +
                  "2. Sign in with any Google account (no credit card needed for the free tier).\n" +
                  "3. Click \"Create API key\" → choose a project → copy the key starting with AIza…\n" +
                  "4. Paste it above, flip \"Enable Online AI Boost\" ON, pick gemini-2.5-flash (fastest free tier), and tap Save.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GuardOutlinedButton(
                  onClick = copyFreeKeyLink,
                  modifier = Modifier.testTag("online_ai_copy_link_button"),
                ) {
                  Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(Modifier.width(4.dp))
                  ButtonLabel("Copy Link")
                }
              }
              Text(
                text = "Tip: If you see HTTP 429 (rate limit), wait a minute or switch to gemini-2.5-flash. Your key stays strictly on this device. Never share it.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        Text("Model:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash").forEach { m ->
            FilterChip(
              selected = model == m,
              onClick = { model = m },
              label = { Text(m, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
      }
    },
    confirmButton = {
      GuardButton(
        onClick = { onSave(isEnabled, apiKey, model) },
        modifier = Modifier.testTag("online_ai_save_button"),
      ) {
        ButtonLabel("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
private fun TrainBrainDialog(
  stats: com.example.core.ai.OfflineBrainStats?,
  onTrain: (String, String) -> Unit,
  onClearCustom: () -> Unit,
  onDismiss: () -> Unit,
) {
  var topicTitle by remember { mutableStateOf("") }
  var rawBody by remember { mutableStateOf("") }
  val palette = LocalIntegrityColors.current

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Local Neural Brain & Training") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (stats != null) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = "Architecture: ${stats.embeddingDims}-dim Subword Vector + BM25 + Softmax + Trigram LM",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "• Indexed chunks: ${stats.totalKnowledgeChunks} (${stats.userTrainedChunks} custom trained)",
                style = MaterialTheme.typography.bodySmall,
              )
              Text(
                text = "• Vocabulary: ${stats.vocabularySize} terms • Trigram states: ${stats.trigramStates}",
                style = MaterialTheme.typography.bodySmall,
              )
              Text(
                text = "• Last run: ${stats.lastIntentLabel} (${stats.lastLatencyMs}ms)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        Text(
          text = "Teach this offline AI your own guides, commands, notes, or code snippets. Everything is vectorized & stored strictly inside filesDir/offline_ai/.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = topicTitle,
          onValueChange = { topicTitle = it },
          label = { Text("Topic / Title") },
          placeholder = { Text("e.g. My ReVanced Patches") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ai_train_title_input"),
        )
        OutlinedTextField(
          value = rawBody,
          onValueChange = { rawBody = it },
          label = { Text("Knowledge Content (min 12 chars)") },
          placeholder = { Text("Paste documentation, formulas, shell scripts, or personal notes…") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier.fillMaxWidth().testTag("ai_train_body_input"),
        )
        if ((stats?.userTrainedChunks ?: 0) > 0) {
          GuardOutlinedButton(
            onClick = onClearCustom,
            modifier = Modifier.fillMaxWidth().testTag("ai_clear_training_button"),
          ) {
            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            ButtonLabel("Clear Custom Training (${stats?.userTrainedChunks ?: 0})")
          }
        }
      }
    },
    confirmButton = {
      GuardButton(
        onClick = {
          onTrain(topicTitle, rawBody)
          topicTitle = ""
          rawBody = ""
        },
        enabled = rawBody.trim().length >= 12,
        modifier = Modifier.testTag("ai_train_submit_button"),
      ) {
        ButtonLabel("Train & Embed")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close")
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiMessageBubble(
  message: AiMessageEntity,
  isLastModel: Boolean,
  onCopy: (String) -> Unit,
  onShare: (String) -> Unit,
  onRegenerate: () -> Unit,
  onSaveImage: (String) -> Unit,
  onShareImage: (String) -> Unit,
  onSaveBuildZip: (String, String) -> Unit = { _, _ -> },
  onShareBuildZip: (File, String) -> Unit = { _, _ -> },
  onSaveBuildZipToLibrary: (File, String) -> Unit = { _, _ -> },
  onAuditBuildZip: (File) -> Unit = {},
  onRunInApp: (File, String) -> Unit = { _, _ -> },
) {
  val palette = LocalIntegrityColors.current
  val isUser = message.role == "user"
  val buildInfo = remember(message.attachmentSummary) {
    val raw = message.attachmentSummary
    if (raw != null && raw.startsWith("BUILD_ZIP::")) {
      val parts = raw.split("::")
      BuildZipCardInfo(
        zipPath = parts.getOrNull(1).orEmpty(),
        appName = parts.getOrNull(2).orEmpty().ifBlank { "GeneratedApp" },
        fileCount = parts.getOrNull(3)?.toIntOrNull() ?: 0,
        stack = AppBuildStack.fromId(parts.getOrNull(4)),
      )
    } else null
  }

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
        if (!message.attachmentSummary.isNullOrBlank() && buildInfo == null) {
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

        if (buildInfo != null) {
          val zipPath = buildInfo.zipPath
          val appName = buildInfo.appName
          val fileCount = buildInfo.fileCount
          val stack = buildInfo.stack
          val zipFile = File(zipPath)
          if (zipFile.exists()) {
            Surface(
              color = palette.pass.copy(alpha = 0.08f),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, palette.pass.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Filled.FolderZip, contentDescription = null, tint = palette.pass, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = "$appName • ${stack.label} ($fileCount files)",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.pass,
                  )
                }
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (stack.isInAppCompatible) {
                    GuardButton(
                      onClick = { onRunInApp(zipFile, appName) },
                      modifier = Modifier.testTag("ai_run_in_app_button"),
                    ) {
                      Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(4.dp))
                      ButtonLabel("Run In-App")
                    }
                  }
                  GuardButton(
                    onClick = { onSaveBuildZip(zipPath, appName) },
                    modifier = Modifier.testTag("ai_save_build_zip_button"),
                  ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    ButtonLabel("Save .zip")
                  }
                  GuardOutlinedButton(
                    onClick = { onShareBuildZip(zipFile, appName) },
                    modifier = Modifier.testTag("ai_share_build_zip_button"),
                  ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    ButtonLabel("Share .zip")
                  }
                  GuardOutlinedButton(
                    onClick = { onSaveBuildZipToLibrary(zipFile, appName) },
                    modifier = Modifier.testTag("ai_save_project_library_button"),
                  ) {
                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    ButtonLabel("Save Project")
                  }
                  GuardOutlinedButton(
                    onClick = { onAuditBuildZip(zipFile) },
                    modifier = Modifier.testTag("ai_audit_build_zip_button"),
                  ) {
                    Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    ButtonLabel("ZIP → APK Kit")
                  }
                }
              }
            }
          }
        }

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
