package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.AiStudioMode
import com.example.ui.theme.LocalIntegrityColors

enum class QuickFinderTarget {
  RUN_DEEP_SCAN,
  CHECKS_ALL,
  VIRUS_SCANNER,
  ZIP_TO_APK,
  AI_CHAT,
  AI_VIRUS,
  AI_CODE,
  AI_BUILDER,
  AI_ART,
  CARE_GAMING,
  APPS_MICROG,
  RESTORE_PLAYBOOKS,
  BACKUP_LOCAL,
  VM_SANDBOX,
  THEME_STUDIO,
  AUDIT_HISTORY,
  REPLAY_TOUR,
  ROOT_GUIDE,
}

private enum class QuickFinderCategory(val label: String) {
  ALL("All"),
  SECURITY("Security"),
  AI("AI & Code"),
  CARE("Care & Apps"),
  SANDBOX("Backup & VMs"),
  CUSTOMIZE("Theme & Tour"),
}

private data class QuickFinderEntry(
  val target: QuickFinderTarget,
  val category: QuickFinderCategory,
  val title: String,
  val subtitle: String,
  val keywords: String,
  val icon: ImageVector,
)

private val QuickFinderEntries = listOf(
  QuickFinderEntry(
    target = QuickFinderTarget.RUN_DEEP_SCAN,
    category = QuickFinderCategory.SECURITY,
    title = "Run 24-Probe Integrity Scan",
    subtitle = "Audit root signals, Verified Boot, bootloader & StrongBox/TEE",
    keywords = "scan verify root integrity bootloader safetynet play keystore",
    icon = Icons.Filled.Radar,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.CHECKS_ALL,
    category = QuickFinderCategory.SECURITY,
    title = "Inspect All Integrity Checks",
    subtitle = "Filter Passed, Warnings & Failed evidence logs",
    keywords = "checks filter passed failed warnings evidence selinux",
    icon = Icons.Filled.Checklist,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.VIRUS_SCANNER,
    category = QuickFinderCategory.SECURITY,
    title = "Malware, APK & File Scanner",
    subtitle = "Scan installed apps or inspect APK/ZIP hashes, entropy & EICAR",
    keywords = "virus malware apk scanner sha256 entropy eicar security lab",
    icon = Icons.Filled.BugReport,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.RESTORE_PLAYBOOKS,
    category = QuickFinderCategory.SECURITY,
    title = "Fix & OEM Stock Restore Playbooks",
    subtitle = "Regenerate keystore, clear cache & unroot guides for Pixel/Samsung",
    keywords = "fix restore unroot oem pixel samsung oneplus xiaomi playbook",
    icon = Icons.Filled.Build,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.ROOT_GUIDE,
    category = QuickFinderCategory.SECURITY,
    title = "Rooting & Bootloader Unlock Guide",
    subtitle = "Why root, safe fastboot unlock, Magisk boot.img patch & Play Integrity",
    keywords = "root rooting bootloader unlock magisk patch fastboot adb twrp superuser su",
    icon = Icons.Filled.Build,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.AUDIT_HISTORY,
    category = QuickFinderCategory.SECURITY,
    title = "Audit History & Trust Score Trend",
    subtitle = "Compare past local security scans & share reports",
    keywords = "history trend score export report",
    icon = Icons.Filled.History,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.AI_CHAT,
    category = QuickFinderCategory.AI,
    title = "Offline AI — Private Chat & Brain",
    subtitle = "Local vector RAG, math/algebra solver, summarizer & custom training",
    keywords = "ai chat offline neural rag math solver summarize train brain",
    icon = Icons.Filled.Psychology,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.AI_VIRUS,
    category = QuickFinderCategory.AI,
    title = "Offline AI — Virus Analyst",
    subtitle = "Triage malware logs, hashes & permission red flags offline",
    keywords = "ai virus analyst malware triage apk permission",
    icon = Icons.Filled.AutoAwesome,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.AI_CODE,
    category = QuickFinderCategory.AI,
    title = "Offline AI — Code & Gradle Fixer",
    subtitle = "Debug Kotlin, Android Studio, Manifest & GitHub APK workflows",
    keywords = "ai code fixer gradle kotlin yaml debugger",
    icon = Icons.Filled.Code,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.AI_BUILDER,
    category = QuickFinderCategory.AI,
    title = "Offline AI — Compose App Builder",
    subtitle = "Generate Kotlin & Material 3 app blueprints locally",
    keywords = "ai app builder compose blueprint template",
    icon = Icons.Filled.AutoAwesome,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.AI_ART,
    category = QuickFinderCategory.AI,
    title = "Offline AI — Procedural Art Synth",
    subtitle = "Create offline Julia fractals, cyber shields & gradient emblems",
    keywords = "ai image art fractal synth wallpaper generator",
    icon = Icons.Filled.Palette,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.CARE_GAMING,
    category = QuickFinderCategory.CARE,
    title = "Device Care, 90–144Hz Gaming & FPS",
    subtitle = "RAM boost, thermal/battery monitor, Hz booster, FPS & benchmark",
    keywords = "care ram battery temperature gaming fps hz refresh benchmark ping",
    icon = Icons.Filled.SportsEsports,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.APPS_MICROG,
    category = QuickFinderCategory.CARE,
    title = "App Manager & microG-RE Setup Hub",
    subtitle = "Inspect installed/Play/system apps + microG GmsCore & ReVanced guides",
    keywords = "apps package microg revanced gmscore setup guide",
    icon = Icons.Filled.Apps,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.ZIP_TO_APK,
    category = QuickFinderCategory.SANDBOX,
    title = "ZIP-to-APK Analyzer & Build Kit",
    subtitle = "Detect project errors & export ready GitHub Actions APK workflows",
    keywords = "zip apk github actions compiler kit build",
    icon = Icons.Filled.FolderZip,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.BACKUP_LOCAL,
    category = QuickFinderCategory.SANDBOX,
    title = "Local Backup & Phone Folder Archive",
    subtitle = "Save or restore SHA-256 verified app & folder ZIP snapshots",
    keywords = "backup restore zip folder archive local",
    icon = Icons.Filled.FolderZip,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.VM_SANDBOX,
    category = QuickFinderCategory.SANDBOX,
    title = "Isolated Desktop Sandboxes (VM Lab)",
    subtitle = "Full-screen Android, Linux, Windows & Scratch VMs + AVF/Termux guides",
    keywords = "vm virtual machine sandbox android linux windows termux avf",
    icon = Icons.Filled.Memory,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.THEME_STUDIO,
    category = QuickFinderCategory.CUSTOMIZE,
    title = "Theme Studio & UI Density Scale",
    subtitle = "Resize whole UI (75–130%), presets, accent colors, grids & typography",
    keywords = "theme preset color accent background gradient dark light font scale size density compact spacious resize",
    icon = Icons.Filled.Palette,
  ),
  QuickFinderEntry(
    target = QuickFinderTarget.REPLAY_TOUR,
    category = QuickFinderCategory.CUSTOMIZE,
    title = "Replay Interactive Welcome Tour",
    subtitle = "Walk through all DeviceGuard - APK Builder pillars with live theme switcher",
    keywords = "tour guide onboarding welcome intro help",
    icon = Icons.Filled.RocketLaunch,
  ),
)

@Composable
fun QuickFinderDialog(
  onDismiss: () -> Unit,
  onSelectTarget: (QuickFinderTarget) -> Unit,
) {
  var query by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf(QuickFinderCategory.ALL) }
  val palette = LocalIntegrityColors.current

  val filtered = remember(query, selectedCategory) {
    val q = query.trim().lowercase()
    QuickFinderEntries.filter { entry ->
      val catMatch = selectedCategory == QuickFinderCategory.ALL || entry.category == selectedCategory
      val qMatch = q.isEmpty() ||
        entry.title.lowercase().contains(q) ||
        entry.subtitle.lowercase().contains(q) ||
        entry.keywords.contains(q)
      catMatch && qMatch
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      shape = RoundedCornerShape(24.dp),
      border = BorderStroke(1.dp, palette.cardBorder),
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .heightIn(max = 640.dp)
        .testTag("quick_finder_dialog"),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "DeviceGuard - APK Builder Finder",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Jump straight to APK Builder, root guide, AI, UI scale, or any tool",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          GuardIconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("quick_finder_close"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "Close Quick Finder")
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            if (query.isNotEmpty()) {
              GuardIconButton(onClick = { query = "" }) {
                Icon(Icons.Filled.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
              }
            }
          },
          placeholder = { Text("Search APK Builder, root, AI, Hz, UI scale, backup…", style = MaterialTheme.typography.bodySmall) },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_finder_search_input"),
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        ) {
          QuickFinderCategory.entries.forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = cat },
              label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
          contentPadding = PaddingValues(vertical = 4.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f, fill = false),
        ) {
          items(filtered, key = { it.target.name }) { entry ->
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  onDismiss()
                  onSelectTarget(entry.target)
                }
                .testTag("quick_finder_item_${entry.target.name.lowercase()}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
                ) {
                  Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
          if (filtered.isEmpty()) {
            item {
              Text(
                text = "No matching tools found for \"$query\".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        }
      }
    }
  }
}

fun QuickFinderTarget.toAiModeOrNull(): AiStudioMode? = when (this) {
  QuickFinderTarget.AI_CHAT -> AiStudioMode.PRIVATE_CHAT
  QuickFinderTarget.AI_VIRUS -> AiStudioMode.VIRUS_ANALYST
  QuickFinderTarget.AI_CODE -> AiStudioMode.CODE_FIXER
  QuickFinderTarget.AI_BUILDER -> AiStudioMode.APP_BUILDER
  QuickFinderTarget.AI_ART -> AiStudioMode.IMAGE_STUDIO
  else -> null
}
