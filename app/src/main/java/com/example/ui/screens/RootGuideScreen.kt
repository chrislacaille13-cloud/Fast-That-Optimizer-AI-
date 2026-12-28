package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIntegrityColors

private data class RootStepGuide(
  val number: Int,
  val title: String,
  val detail: String,
  val command: String? = null,
)

private val RootSteps = listOf(
  RootStepGuide(
    number = 1,
    title = "Back Up Everything First",
    detail = "Unlocking the bootloader ALWAYS performs a full factory wipe of user data, photos, and app logins. Save a complete backup before starting.",
  ),
  RootStepGuide(
    number = 2,
    title = "Enable Developer Options, OEM Unlocking & USB Debugging",
    detail = "Open Settings → About phone → tap Build number 7 times. Then open Developer Options and turn on OEM Unlocking and USB Debugging.",
  ),
  RootStepGuide(
    number = 3,
    title = "Reboot to Bootloader (Fastboot Mode)",
    detail = "Connect your phone to a computer with Android Platform Tools installed, accept the USB debugging prompt, and reboot to bootloader.",
    command = "adb reboot bootloader",
  ),
  RootStepGuide(
    number = 4,
    title = "Unlock the Bootloader",
    detail = "Confirm the unlock prompt on your phone screen using Volume & Power keys. On Samsung use Download Mode; on Xiaomi use the official Mi Unlock tool.",
    command = "fastboot flashing unlock",
  ),
  RootStepGuide(
    number = 5,
    title = "Extract Matching Stock Boot Image",
    detail = "Download the exact factory firmware matching your device's current build number. Extract boot.img (older devices) or init_boot.img (Pixel 7+ / Android 13+).",
  ),
  RootStepGuide(
    number = 6,
    title = "Patch the Image with Official Magisk",
    detail = "Install official Magisk from GitHub releases, copy boot.img / init_boot.img to your phone, tap Install → Select and Patch a File, and transfer the generated magisk_patched.img back to your PC.",
  ),
  RootStepGuide(
    number = 7,
    title = "Flash the Patched Image & Reboot",
    detail = "Flash ONLY the partition you patched. Use init_boot for Pixel 7+/Android 13+ devices, or boot for older devices.",
    command = "fastboot flash boot magisk_patched.img",
  ),
  RootStepGuide(
    number = 8,
    title = "Pixel 7+ / Android 13+ Variant",
    detail = "If your firmware uses init_boot.img instead of boot.img, run this command instead before rebooting with `fastboot reboot`.",
    command = "fastboot flash init_boot magisk_patched.img",
  ),
)

private val PreRootChecklist = listOf(
  "pre_backup" to "All photos, contacts & app data are backed up off-device",
  "pre_battery" to "Phone battery is charged to at least 70%",
  "pre_oem" to "OEM Unlocking & USB Debugging are enabled",
  "pre_build" to "Downloaded exact matching factory firmware build",
  "pre_stock_img" to "Kept an untouched copy of stock boot.img / init_boot.img",
)

private val OemUnlockNotes = listOf(
  "Google Pixel" to "Easiest unlock path: toggle OEM Unlocking (non-carrier devices) and run `fastboot flashing unlock`.",
  "Samsung Galaxy" to "No standard fastboot. Uses Download Mode + Odin to flash AP tar patched with Magisk. Permanently trips Knox e-fuse (breaks Samsung Pay/Secure Folder).",
  "OnePlus / Nothing" to "Generally supports `fastboot flashing unlock` directly after enabling OEM Unlocking in Developer Options.",
  "Xiaomi / POCO / Redmi" to "Requires binding a Mi Account, waiting period, and unlocking via the official Mi Unlock Windows tool.",
  "Motorola" to "Supports fastboot unlock using a unique unlock key requested from Motorola's developer portal (voids warranty on most regions).",
)

@Composable
fun RootGuideScreen(
  onBack: () -> Unit,
  onCopyCommand: (String) -> Unit,
  onOpenDeveloperSettings: () -> Unit,
  onOpenRestorePlaybooks: () -> Unit,
  onOpenBackup: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val palette = LocalIntegrityColors.current
  val checkedMap = remember { mutableStateMapOf<String, Boolean>() }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier.fillMaxSize(),
  ) {
    LazyColumn(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
    ) {
      // Top Bar
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          GuardIconButton(
            onClick = onBack,
            modifier = Modifier.testTag("root_guide_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Navigate back",
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
          Spacer(Modifier.width(4.dp))
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(40.dp)
              .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(12.dp)),
          ) {
            Icon(
              imageVector = Icons.Outlined.AdminPanelSettings,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.size(22.dp),
            )
          }
          Spacer(Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "ADVANCED SUPERUSER GUIDE",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
              text = "Root & Bootloader",
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
        }
      }

      // Honest OS Safety Boundary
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
              modifier = Modifier.padding(top = 2.dp).size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
              text = "Android prevents normal apps from executing kernel exploits, flashing partitions, or unlocking bootloaders automatically. This dedicated page gives you the safe, official fastboot + Magisk boot-patching method without risky one-click root malware.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Quick Actions Row
      item {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          GuardButton(
            onClick = onOpenBackup,
            modifier = Modifier.weight(1f).testTag("root_guide_backup_button"),
          ) {
            ButtonLabel("Back Up First")
          }
          GuardOutlinedButton(
            onClick = onOpenDeveloperSettings,
            modifier = Modifier.weight(1f).testTag("root_guide_dev_options_button"),
          ) {
            Icon(Icons.Filled.DeveloperMode, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            ButtonLabel("Dev Options")
          }
        }
      }

      // Why Root & Trade-offs
      item {
        SectionHeader(eyebrow = "Overview", title = "Why People Root & Trade-Offs")
      }
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "Why people generally root:",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = palette.pass,
            )
            Text(
              text = "• Full app + data backups (e.g., Neo Backup / Swift Backup)\n" +
                "• System-wide firewall & DNS/ad blocking (AFWall+, AdAway)\n" +
                "• Custom kernels, undervolting, battery charge limits & debloating\n" +
                "• Custom ROMs and deeper privacy/permission control",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider(color = palette.cardBorder)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = palette.warn, modifier = Modifier.size(16.dp))
              Text(
                text = "Important risks & trade-offs:",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.warn,
              )
            }
            Text(
              text = "• Full data wipe during bootloader unlock\n" +
                "• Breaks hardware Play Integrity (STRONG_INTEGRITY) — some banking apps, Wallet, and games may block rooted devices\n" +
                "• May void manufacturer warranty (Samsung Knox trips permanently)\n" +
                "• Granting root to untrusted apps compromises the entire device",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Pre-Root Safety Checklist
      item {
        SectionHeader(eyebrow = "Safety Check", title = "Pre-Root Checklist")
      }
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            PreRootChecklist.forEach { (id, label) ->
              val checked = checkedMap[id] ?: false
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { checkedMap[id] = !checked }
                  .padding(vertical = 2.dp),
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = { checkedMap[id] = it },
                )
                Text(
                  text = label,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }

      // Step-by-Step Guide
      item {
        SectionHeader(eyebrow = "Safe Method", title = "Step-by-Step Magisk + Fastboot Guide")
      }
      items(RootSteps.size) { idx ->
        val step = RootSteps[idx]
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(28.dp)
                  .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)),
              ) {
                Text(
                  text = step.number.toString(),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
              Text(
                text = step.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
              )
            }
            Text(
              text = step.detail,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (step.command != null) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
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
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                  )
                  GuardIconButton(onClick = { onCopyCommand(step.command) }) {
                    Icon(
                      imageVector = Icons.Filled.ContentCopy,
                      contentDescription = "Copy command",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // OEM Quick Reference
      item {
        SectionHeader(eyebrow = "Device Differences", title = "OEM Unlocking Notes")
      }
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OemUnlockNotes.forEachIndexed { i, (oem, note) ->
              if (i > 0) HorizontalDivider(color = palette.cardBorder)
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = oem,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = note,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Play Integrity & Safe Unrooting
      item {
        SectionHeader(eyebrow = "After Rooting / Going Back", title = "Play Integrity & Safe Unroot")
      }
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.Security, contentDescription = null, tint = palette.info, modifier = Modifier.size(18.dp))
              Text(
                text = "Restoring Stock Firmware & Relocking Safely",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
            Text(
              text = "Never run `fastboot flashing lock` while Magisk or a custom ROM is installed — doing so can hard-brick your phone. Always flash 100% unmodified stock firmware first, confirm it boots cleanly, and then relock.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerHighest,
              shape = MaterialTheme.shapes.small,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
              ) {
                Text(
                  text = "fastboot flashing lock",
                  style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                  color = palette.warn,
                  modifier = Modifier.weight(1f),
                )
                GuardIconButton(onClick = { onCopyCommand("fastboot flashing lock") }) {
                  Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy relock command",
                    tint = palette.warn,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
            GuardOutlinedButton(
              onClick = onOpenRestorePlaybooks,
              modifier = Modifier.fillMaxWidth().testTag("root_guide_open_restore_button"),
            ) {
              Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              ButtonLabel("Open OEM Stock Restore Playbooks")
            }
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}
