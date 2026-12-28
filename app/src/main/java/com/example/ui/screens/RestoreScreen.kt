package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.model.PlaybookStep
import com.example.core.model.RemediationActionType
import com.example.core.scanner.OemPlaybookProvider
import com.example.ui.IntegrityUiState
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.GuardTextButton
import com.example.ui.components.RescanPromptBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalIntegrityColors

@Composable
fun RestoreScreen(
  uiState: IntegrityUiState,
  completedStepIds: Set<String>,
  onExecuteAction: (RemediationActionType, String?) -> Unit,
  onSelectPlaybook: (String) -> Unit,
  onToggleStep: (String, Boolean) -> Unit,
  onResetPlaybook: (String) -> Unit,
  onCopyCommand: (String) -> Unit,
  onRunScan: () -> Unit,
  onDismissRescanPrompt: () -> Unit,
  onBack: (() -> Unit)? = null,
  resetTick: Int = 0,
  modifier: Modifier = Modifier,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }

  val palette = LocalIntegrityColors.current
  val listState = rememberLazyListState()
  LaunchedEffect(resetTick) {
    if (resetTick > 0) {
      listState.scrollToItem(0)
    }
  }

  val playbook = OemPlaybookProvider.getById(uiState.selectedPlaybookId)
  val completedInBook = playbook.steps.count { it.id in completedStepIds }
  val bookProgress = if (playbook.steps.isEmpty()) 0f else completedInBook.toFloat() / playbook.steps.size.toFloat()
  val detectedFixes = uiState.priorityIssues.filter {
    it.actionType != RemediationActionType.NONE && it.actionType != RemediationActionType.VIEW_OEM_PLAYBOOK
  }

  val bannerPreview = if (LocalInspectionMode.current) {
    painterResource(R.drawable.img_restore_banner)
  } else {
    null
  }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier.fillMaxSize(),
  ) {
    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
    ) {
      if (onBack != null) {
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            GuardIconButton(
              onClick = onBack,
              modifier = Modifier.testTag("restore_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = stringResource(R.string.nav_restore),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
        }
      }

      // Hero Banner with generated artwork
      item {
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = Color(0xFF0B1017),
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .aspectRatio(16f / 8.5f),
          ) {
            AsyncImage(
              model = R.drawable.img_restore_banner,
              contentDescription = stringResource(R.string.cd_restore_banner),
              placeholder = bannerPreview,
              error = bannerPreview,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.horizontalGradient(
                    colorStops = arrayOf(
                      0.0f to Color(0xF00B1017),
                      0.55f to Color(0xC20B1017),
                      1.0f to Color(0x330B1017),
                    )
                  )
                ),
            )
            Column(
              verticalArrangement = Arrangement.Center,
              modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            ) {
              Text(
                text = stringResource(R.string.restore_banner_eyebrow),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF00E59B),
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = stringResource(R.string.restore_banner_title),
                style = MaterialTheme.typography.headlineSmall,
                color = Color(0xFFEAF1F8),
                modifier = Modifier.fillMaxWidth(0.75f),
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = stringResource(R.string.restore_banner_desc),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFCBD5E1),
                modifier = Modifier.fillMaxWidth(0.78f),
              )
            }
          }
        }
      }

      // Smart re-scan prompt when returning from Settings
      item {
        AnimatedVisibility(
          visible = uiState.showRescanPrompt,
          enter = expandVertically() + fadeIn(),
          exit = shrinkVertically() + fadeOut(),
        ) {
          RescanPromptBanner(
            onRescan = onRunScan,
            onDismiss = onDismissRescanPrompt,
          )
        }
      }

      // Detected Issues Direct Fix Queue
      if (detectedFixes.isNotEmpty()) {
        item {
          SectionHeader(
            eyebrow = "From Latest Scan",
            title = stringResource(R.string.section_detected_fixes),
          )
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            detectedFixes.forEach { issue ->
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, palette.warn.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(14.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(status = issue.status)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = issue.title,
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onBackground,
                      modifier = Modifier.weight(1f),
                    )
                  }
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = issue.remediationHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.height(10.dp))

                  if (issue.targetPackages.isNotEmpty()) {
                    issue.targetPackages.forEach { pkg ->
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                          .fillMaxWidth()
                          .padding(vertical = 2.dp),
                      ) {
                        Text(
                          text = pkg,
                          style = MaterialTheme.typography.labelMedium,
                          color = palette.fail,
                          modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        GuardButton(
                          onClick = { onExecuteAction(RemediationActionType.UNINSTALL_PACKAGE, pkg) },
                          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                          ButtonLabel(stringResource(R.string.action_uninstall))
                        }
                      }
                    }
                  } else {
                    GuardButton(
                      onClick = { onExecuteAction(issue.actionType, null) },
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      ButtonLabel(
                        text = when (issue.actionType) {
                          RemediationActionType.OPEN_DEVELOPER_OPTIONS -> "Open Developer Options"
                          RemediationActionType.SET_SCREEN_LOCK -> "Configure Lock Screen"
                          RemediationActionType.OPEN_SYSTEM_UPDATE -> "Check System Update"
                          RemediationActionType.RESET_APP_KEYSTORE -> "Regenerate Hardware Key"
                          else -> "Apply Fix"
                        }
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // System & App Tools
      item {
        SectionHeader(
          eyebrow = "Live Remediation",
          title = stringResource(R.string.section_quick_tools),
        )
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          QuickToolRow(
            icon = Icons.Filled.Key,
            title = "Reset Hardware Keystore",
            subtitle = "Delete & regenerate DeviceGuard VM + AI EC key in TEE/StrongBox, then re-verify",
            actionLabel = stringResource(R.string.action_apply),
            accent = palette.info,
            onClick = { onExecuteAction(RemediationActionType.RESET_APP_KEYSTORE, null) },
            testTag = "tool_reset_keystore",
          )
          QuickToolRow(
            icon = Icons.Filled.CleaningServices,
            title = "Clear Diagnostic Cache",
            subtitle = "Purge temporary local diagnostic files stored by DeviceGuard VM + AI",
            actionLabel = stringResource(R.string.action_apply),
            accent = palette.pass,
            onClick = { onExecuteAction(RemediationActionType.CLEAR_APP_CACHE, null) },
            testTag = "tool_clear_cache",
          )
          QuickToolRow(
            icon = Icons.Filled.DeveloperMode,
            title = "Developer Options & ADB",
            subtitle = "Turn off USB Debugging and Developer Options to harden runtime",
            actionLabel = "Open",
            accent = palette.warn,
            onClick = { onExecuteAction(RemediationActionType.OPEN_DEVELOPER_OPTIONS, null) },
            testTag = "tool_dev_options",
          )
          QuickToolRow(
            icon = Icons.Filled.Lock,
            title = "Screen Lock & Biometrics",
            subtitle = "Set a PIN, password, or biometric credential to protect keystore keys",
            actionLabel = "Open",
            accent = palette.info,
            onClick = { onExecuteAction(RemediationActionType.SET_SCREEN_LOCK, null) },
            testTag = "tool_screen_lock",
          )
          QuickToolRow(
            icon = Icons.Filled.SystemUpdate,
            title = "Official System Updates",
            subtitle = "Check for OEM security patches and firmware updates",
            actionLabel = "Open",
            accent = palette.pass,
            onClick = { onExecuteAction(RemediationActionType.OPEN_SYSTEM_UPDATE, null) },
            testTag = "tool_system_update",
          )
          QuickToolRow(
            icon = Icons.Filled.VerifiedUser,
            title = "Google Play Protect",
            subtitle = "Open Play Store to verify Play Protect app scanning",
            actionLabel = "Open",
            accent = palette.pass,
            onClick = { onExecuteAction(RemediationActionType.OPEN_PLAY_PROTECT, null) },
            testTag = "tool_play_protect",
          )
          QuickToolRow(
            icon = Icons.Filled.DeleteForever,
            title = "Factory Data Reset",
            subtitle = "Open Android Reset options for deep device wipe (last resort)",
            actionLabel = "Open",
            accent = palette.fail,
            onClick = { onExecuteAction(RemediationActionType.OPEN_FACTORY_RESET, null) },
            testTag = "tool_factory_reset",
          )
        }
      }

      // Honest OS Boundary Note
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(14.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Info,
              contentDescription = null,
              tint = palette.info,
              modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = stringResource(R.string.oem_honest_note),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Master Rooting & Bootloader Unlocking Guide
      item {
        SectionHeader(
          eyebrow = "Advanced Superuser & Root Guide",
          title = "How to Root & Unlock Safely",
        )
      }

      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.DeveloperMode,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = "Why Root & Complete Step-by-Step Guide",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
            Text(
              text = "Why people root: Full superuser access to /system & /vendor, system-wide root ad-blocking, deep local app/APK backups, custom ROMs, and advanced kernel/GPU tuning.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = palette.cardBorder)
            Text(
              text = "Safe Step-by-Step Rooting & Unlocking Workflow:",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "1. Unlock Bootloader: Enable Developer Options (tap Build Number 7 times). Turn on OEM Unlocking & USB Debugging. Connect to PC and run `adb reboot bootloader` -> `fastboot flashing unlock` (Note: Wipes user data!).\n" +
                "2. Extract Stock Boot Image: Download official factory firmware matching your exact build number. Extract boot.img (or init_boot.img on Android 13+).\n" +
                "3. Patch Boot Image: Install Magisk APK on your phone, tap Install -> Select and Patch a File, and select your boot.img.\n" +
                "4. Flash Patched Boot: Reboot phone to fastboot mode (`adb reboot bootloader`) and run `fastboot flash boot magisk_patched.img`.\n" +
                "5. Verify & Mitigate: Open Magisk or DeviceGuard VM + AI to verify root access. Configure DenyList and install Play Integrity Fix to keep banking apps working.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      // OEM Playbook Section
      item {
        SectionHeader(
          eyebrow = "Full Unroot & Relock",
          title = stringResource(R.string.section_oem_playbook),
          trailing = {
            if (completedInBook > 0) {
              GuardTextButton(
                onClick = { onResetPlaybook(playbook.id) },
                modifier = Modifier.testTag("reset_playbook_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                ButtonLabel(stringResource(R.string.action_reset_progress))
              }
            }
          },
        )
      }

      // OEM Selector Chips
      item {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        ) {
          OemPlaybookProvider.allPlaybooks.forEach { book ->
            FilterChip(
              selected = book.id == playbook.id,
              onClick = { onSelectPlaybook(book.id) },
              label = { Text(book.displayName, style = MaterialTheme.typography.labelMedium) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("playbook_${book.id}"),
            )
          }
        }
      }

      // Playbook Summary & Progress Card
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Filled.Restore,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = playbook.toolName,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
              }
              Text(
                text = "$completedInBook / ${playbook.steps.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = playbook.summary,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
              progress = { bookProgress },
              color = MaterialTheme.colorScheme.primary,
              trackColor = palette.gaugeTrack,
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
              color = palette.warnContainer.copy(alpha = 0.7f),
              shape = MaterialTheme.shapes.small,
              border = BorderStroke(1.dp, palette.warn.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.WarningAmber,
                  contentDescription = null,
                  tint = palette.warn,
                  modifier = Modifier
                    .padding(top = 1.dp)
                    .size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = playbook.wipeWarning,
                  style = MaterialTheme.typography.bodySmall,
                  color = palette.onWarnContainer,
                )
              }
            }
          }
        }
      }

      // Playbook Steps
      itemsIndexed(playbook.steps, key = { _, step -> step.id }) { index, step ->
        PlaybookStepCard(
          index = index + 1,
          step = step,
          checked = step.id in completedStepIds,
          onToggle = { onToggleStep(step.id, it) },
          onCopyCommand = { cmd -> onCopyCommand(cmd) },
        )
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }
}

@Composable
private fun QuickToolRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String,
  accent: Color,
  onClick: () -> Unit,
  testTag: String,
) {
  val palette = LocalIntegrityColors.current
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, palette.cardBorder),
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onClick)
      .testTag(testTag),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(40.dp)
          .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      GuardOutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
      ) {
        ButtonLabel(
          text = actionLabel,
          color = accent,
        )
        if (actionLabel == "Open") {
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun PlaybookStepCard(
  index: Int,
  step: PlaybookStep,
  checked: Boolean,
  onToggle: (Boolean) -> Unit,
  onCopyCommand: (String) -> Unit,
) {
  val palette = LocalIntegrityColors.current
  Surface(
    color = if (checked) palette.passContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(
      width = 1.dp,
      color = if (checked) palette.pass.copy(alpha = 0.4f) else palette.cardBorder,
    ),
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .clickable { onToggle(!checked) },
  ) {
    Column(modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
      Row(verticalAlignment = Alignment.Top) {
        Checkbox(
          checked = checked,
          onCheckedChange = onToggle,
          modifier = Modifier.testTag("step_checkbox_${step.id}"),
        )
        Column(
          modifier = Modifier
            .weight(1f)
            .padding(top = 10.dp),
        ) {
          Text(
            text = "STEP $index",
            style = MaterialTheme.typography.labelSmall,
            color = if (checked) palette.pass else MaterialTheme.colorScheme.secondary,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = step.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = step.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          if (!step.command.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              shape = MaterialTheme.shapes.small,
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
              ) {
                Text(
                  text = step.command,
                  style = MaterialTheme.typography.labelMedium,
                  color = palette.info,
                  modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                GuardOutlinedButton(
                  onClick = { onCopyCommand(step.command) },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = stringResource(R.string.action_copy_command),
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  ButtonLabel("Copy")
                }
              }
            }
          }

          if (!step.warning.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Note: ${step.warning}",
              style = MaterialTheme.typography.bodySmall,
              color = palette.warn,
            )
          }
        }
      }
    }
  }
}
