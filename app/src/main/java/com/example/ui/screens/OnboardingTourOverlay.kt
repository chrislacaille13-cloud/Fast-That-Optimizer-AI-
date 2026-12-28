package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.UserSettings
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.GuardTextButton
import com.example.ui.theme.CuratedThemePresets
import com.example.ui.theme.FullThemePreset
import com.example.ui.theme.LocalIntegrityColors
import kotlin.math.cos
import kotlin.math.sin

private data class TourModuleCardData(
  val id: String,
  val title: String,
  val badge: String,
  val summary: String,
  val highlights: List<String>,
  val icon: ImageVector,
)

@Composable
fun OnboardingTourOverlay(
  userSettings: UserSettings,
  onApplyThemePreset: (FullThemePreset) -> Unit,
  onToggleOfflineMode: (Boolean) -> Unit,
  onToggleAutoScan: (Boolean) -> Unit,
  onFinish: (destination: String) -> Unit,
) {
  var currentStep by remember { mutableIntStateOf(0) }
  var selectedPresetId by remember { mutableStateOf("obsidian_emerald") }
  val totalSteps = 6

  BackHandler(enabled = true) {
    if (currentStep > 0) {
      currentStep--
    } else {
      onFinish("verify")
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.background.copy(alpha = 0.95f),
    modifier = Modifier
      .fillMaxSize()
      .testTag("onboarding_tour_overlay"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 18.dp, vertical = 12.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 680.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        // Top Header Bar: Step Counter + Skip
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(999.dp),
          ) {
            Text(
              text = "DeviceGuard Tour • ${currentStep + 1} of $totalSteps",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
          GuardTextButton(
            onClick = { onFinish("verify") },
            modifier = Modifier.testTag("onboarding_skip_button"),
          ) {
            ButtonLabel("Skip Tour")
          }
        }

        // Scrollable Step Content
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp),
          contentAlignment = Alignment.Center,
        ) {
          AnimatedContent(
            targetState = currentStep,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "onboardingStepTransition",
          ) { step ->
            when (step) {
              0 -> TourWelcomeHeroStep()
              1 -> TourSecurityAndRestoreStep()
              2 -> TourOfflineAiStep()
              3 -> TourCareGamingAppsStep()
              4 -> TourBackupKitsAndSandboxStep()
              else -> TourThemeAndLaunchpadStep(
                selectedPresetId = selectedPresetId,
                onSelectPreset = { preset ->
                  selectedPresetId = preset.id
                  onApplyThemePreset(preset)
                },
                userSettings = userSettings,
                onToggleOfflineMode = onToggleOfflineMode,
                onToggleAutoScan = onToggleAutoScan,
                onFinish = onFinish,
              )
            }
          }
        }

        // Bottom Bar: Indicators + Back / Next
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            repeat(totalSteps) { idx ->
              val active = idx == currentStep
              val dotWidth by animateDpAsState(if (active) 24.dp else 8.dp, label = "dotW")
              val dotColor by animateColorAsState(
                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                label = "dotColor",
              )
              Box(
                modifier = Modifier
                  .padding(horizontal = 4.dp)
                  .height(8.dp)
                  .width(dotWidth)
                  .clip(CircleShape)
                  .background(dotColor)
                  .clickable { currentStep = idx },
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (currentStep > 0) {
              GuardOutlinedButton(
                onClick = { currentStep-- },
                modifier = Modifier.testTag("onboarding_back_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                ButtonLabel("Back")
              }
            }
            GuardButton(
              onClick = {
                if (currentStep < totalSteps - 1) {
                  currentStep++
                } else {
                  onFinish("verify")
                }
              },
              modifier = Modifier
                .weight(1f)
                .testTag("onboarding_next_button"),
            ) {
              ButtonLabel(
                text = when (currentStep) {
                  0 -> "Start Full Tour"
                  totalSteps - 1 -> "Get Started & Scan"
                  else -> "Next"
                },
              )
              Spacer(Modifier.width(6.dp))
              Icon(
                imageVector = if (currentStep == totalSteps - 1) Icons.Filled.RocketLaunch else Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TourWelcomeHeroStep() {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val palette = LocalIntegrityColors.current
  val infiniteTransition = rememberInfiniteTransition(label = "radarLoop")
  val sweepDeg by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 4800, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "sweepAngle",
  )

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      modifier = Modifier.size(172.dp),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = size.minDimension * 0.45f
        listOf(0.45f, 0.72f, 1.0f).forEachIndexed { idx, frac ->
          drawCircle(
            color = primary.copy(alpha = 0.25f - idx * 0.06f),
            radius = maxRadius * frac,
            center = center,
            style = Stroke(width = 2.dp.toPx()),
          )
        }
        drawArc(
          brush = Brush.sweepGradient(
            colors = listOf(Color.Transparent, secondary.copy(alpha = 0.14f), primary.copy(alpha = 0.55f)),
            center = center,
          ),
          startAngle = sweepDeg - 70f,
          sweepAngle = 70f,
          useCenter = true,
          topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
          size = androidx.compose.ui.geometry.Size(maxRadius * 2f, maxRadius * 2f),
        )
        val rad = Math.toRadians(sweepDeg.toDouble())
        val tip = Offset(
          x = center.x + (maxRadius * cos(rad)).toFloat(),
          y = center.y + (maxRadius * sin(rad)).toFloat(),
        )
        drawLine(
          color = primary,
          start = center,
          end = tip,
          strokeWidth = 2.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawCircle(color = secondary, radius = 5.dp.toPx(), center = tip)
      }

      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = CircleShape,
        border = BorderStroke(2.dp, primary),
        modifier = Modifier.size(68.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.Shield,
            contentDescription = "DeviceGuard - APK Builder emblem",
            tint = primary,
            modifier = Modifier.size(34.dp),
          )
        }
      }
    }

    Text(
      text = "Welcome to DeviceGuard - APK Builder",
      style = MaterialTheme.typography.headlineMedium,
      fontWeight = FontWeight.ExtraBold,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Text(
      text = "A complete on-device Android command center combining security & malware audits, offline trainable neural AI, 90–144Hz performance tuning, microG-RE diagnostics, ZIP backups, code kits, sandboxes, and full Theme Studio customization.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TourPillBadge("Zero Firebase & Login", Icons.Filled.CheckCircle)
      TourPillBadge("100% On-Device AI", Icons.Filled.AutoAwesome)
      TourPillBadge("Offline Switch", Icons.Filled.WifiOff)
      TourPillBadge("Zero Ads", Icons.Filled.VerifiedUser)
    }

    Surface(
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, primary.copy(alpha = 0.4f)),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("tour_ai_origin_card"),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Built by AI — How This App Was Made",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
        Text(
          text = "DeviceGuard - APK Builder was engineered end-to-end by AI using Kotlin, Jetpack Compose, and Material 3 — pairing a local Room + AES-256 DataStore layer, an on-device TF-IDF neural RAG engine, a multi-file Gradle ZIP app synthesizer, isolated filesystem sandboxes with a pixel desktop emulator, and zero-Firebase pure-HTTPS GitHub, WebDAV & Supabase integrations.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, palette.cardBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Navigation Tip",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = primary,
        )
        Text(
          text = "• Every sub-screen has a Back arrow (and works with Android system Back).\n• Tapping any bottom bar tab resets that tab straight back to its main overview.\n• Replay this tour anytime under Settings → Guides & About.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun TourSecurityAndRestoreStep() {
  val cards = remember {
    listOf(
      TourModuleCardData(
        id = "sec_verify",
        title = "24-Probe Integrity & Root Audit",
        badge = "Verify Tab",
        summary = "Inspects root binaries, Verified Boot, bootloader state, StrongBox/TEE keystore, SELinux & tampering hooks.",
        highlights = listOf(
          "Generates a 0–100 Trust Score across 4 pillars: Root Signals, System Integrity, Hardware Trust & Device Hygiene.",
          "Tap any Passed, Warn, or Failed counter to filter evidence and copy forensic details or share Text/JSON reports.",
        ),
        icon = Icons.Filled.VerifiedUser,
      ),
      TourModuleCardData(
        id = "sec_malware",
        title = "Malware, APK & File Threat Scanner",
        badge = "Lab",
        summary = "Deep-scans installed packages plus any APK, ZIP, or file you pick from phone storage.",
        highlights = listOf(
          "Computes SHA-256 & MD5 hashes, Shannon entropy, magic-byte file spoofing, EICAR signatures & dangerous permission combos.",
          "Send any scan summary straight to the Offline AI Virus Analyst with 1 tap for plain-English triage.",
        ),
        icon = Icons.Filled.BugReport,
      ),
      TourModuleCardData(
        id = "sec_restore",
        title = "OEM Stock Restore & Remediation",
        badge = "Restore Tab",
        summary = "Interactive checklists for Google Pixel, Samsung Galaxy, OnePlus, Xiaomi & Generic Android.",
        highlights = listOf(
          "Includes immediate on-device actions: regenerate hardware EC keystore keys, purge diagnostic caches, or jump to system locks/updates.",
          "Tracks your step-by-step progress locally alongside Audit History score trend charts.",
        ),
        icon = Icons.Filled.Build,
      ),
    )
  }
  TourExpandableStepLayout(
    eyebrow = "PILLAR 1 • SECURITY & AUDITS",
    title = "Deep Integrity, Malware & Recovery",
    subtitle = "Tap any card below to see how DeviceGuard - APK Builder audits and protects your device locally.",
    cards = cards,
    initialExpandedId = "sec_verify",
  )
}

@Composable
private fun TourOfflineAiStep() {
  val cards = remember {
    listOf(
      TourModuleCardData(
        id = "ai_brain",
        title = "100% Local Neural Engine (Zero Cloud)",
        badge = "5 AI Modes",
        summary = "Runs offline using subword hash embeddings, BM25 + Cosine RAG, Softmax intent routing & trigram generation.",
        highlights = listOf(
          "Zero Firebase, zero API keys, and zero external requests — works even with Offline Mode cutting app network.",
          "Automatically knows your live device score, RAM, battery temp & storage telemetry for tailored answers.",
        ),
        icon = Icons.Filled.Psychology,
      ),
      TourModuleCardData(
        id = "ai_specialists",
        title = "Full App Builder, Virus Analyst & Art Synth",
        badge = "Builder Tab",
        summary = "Build complete multi-file Gradle + Compose app ZIPs, triage malware, solve math, or synthesize PNG art.",
        highlights = listOf(
          "Full App Builder generates real Android project ZIPs (offline or optional off-by-default Online AI) and hands them straight to APK Lab.",
          "Private Chat & Code Fixer: symbolic math (e.g. 3x+7=22), virus log triage & Gradle/YAML debugging.",
          "Offline Art Synth: generate procedural fractals, cyber shields & geometric emblems and save PNGs to your gallery.",
        ),
        icon = Icons.Filled.AutoAwesome,
      ),
      TourModuleCardData(
        id = "ai_train",
        title = "Teach & Train Your Own AI Memory",
        badge = "Custom RAG",
        summary = "Feed your own guides, shell scripts, ReVanced notes, or docs directly into local vector memory.",
        highlights = listOf(
          "Tap the Brain icon inside AI Studio to inspect active vector dimensions, vocabulary size, and custom chunks.",
          "All conversations, voice dictation drafts, and Markdown exports stay stored locally inside Room SQLite.",
        ),
        icon = Icons.Filled.Memory,
      ),
    )
  }
  TourExpandableStepLayout(
    eyebrow = "PILLAR 2 • OFFLINE INTELLIGENCE",
    title = "Offline Neural AI Studio",
    subtitle = "A private multi-mode AI assistant & procedural art synthesizer built directly into the app.",
    cards = cards,
    initialExpandedId = "ai_brain",
  )
}

@Composable
private fun TourCareGamingAppsStep() {
  val cards = remember {
    listOf(
      TourModuleCardData(
        id = "care_perf",
        title = "Device Care, 90–144Hz Gaming & FPS Meter",
        badge = "Care Tab",
        summary = "Live battery health, RAM pressure, internal storage, CPU thermal checks, hardware sensors & benchmarks.",
        highlights = listOf(
          "Switch anytime between Balanced, Ultra Fast (strips heavy ambient glows), and Gaming Mode (requests highest display Hz & keep-awake).",
          "Built-in live FPS meter, CPU/Storage/Memory synthetic benchmark, and optional network ping test (blocked automatically in Offline Mode).",
        ),
        icon = Icons.Filled.SportsEsports,
      ),
      TourModuleCardData(
        id = "care_apps",
        title = "App Manager & microG-RE Setup Hub",
        badge = "Home → Apps",
        summary = "Browse Installed, Play Store, Built-in & microG-RE apps cleanly without broad storage permissions.",
        highlights = listOf(
          "Filter packages, open App Info, check Play listings, or diagnose microG GmsCore & ReVanced services.",
          "Includes a guided microG-RE checklist explaining what microG-RE does and why GitHub APK builds stay 100% login-free.",
        ),
        icon = Icons.Filled.Apps,
      ),
      TourModuleCardData(
        id = "care_switches",
        title = "Plain-English Switch Guides & Offline Cut",
        badge = "Control",
        summary = "Every toggle includes a clear explanation of battery, speed, display & privacy trade-offs.",
        highlights = listOf(
          "One-tap Offline Mode on the Home dashboard cuts all outbound network tests and links inside DeviceGuard - APK Builder.",
          "Includes a quick system Wi-Fi shortcut whenever you want to disconnect the phone radio itself.",
        ),
        icon = Icons.Filled.Bolt,
      ),
    )
  }
  TourExpandableStepLayout(
    eyebrow = "PILLAR 3 • PERFORMANCE & APPS",
    title = "Care, Gaming Hz & App Hub",
    subtitle = "Tune performance profiles, monitor live FPS & sensors, and manage installed or microG-RE packages.",
    cards = cards,
    initialExpandedId = "care_perf",
  )
}

@Composable
private fun TourBackupKitsAndSandboxStep() {
  val cards = remember {
    listOf(
      TourModuleCardData(
        id = "bak_zip",
        title = "SHA-256 Verified Local ZIP Backups",
        badge = "Backup",
        summary = "Save or restore scans, malware logs, AI chats, checklists & settings — plus any chosen phone folder.",
        highlights = listOf(
          "Zero-permission folder archiving using Android's Storage Access Framework for Photos, Documents, or Downloads.",
          "Every archive includes a backup manifest with SHA-256 verification checksums for safe restore.",
        ),
        icon = Icons.Filled.FolderZip,
      ),
      TourModuleCardData(
        id = "bak_apk_kit",
        title = "APK Lab: Turn Any Project ZIP into a Real APK",
        badge = "ZIP→APK Tab",
        summary = "Turn a project ZIP into a real APK in every supported way while keeping the full APK Build Kit guide intact.",
        highlights = listOf(
          "Extract bundled .apk files offline with one tap, and inspect project ZIPs for Gradle, SDK & manifest errors.",
          "Compile raw Android, Flutter, or React Native source ZIPs into real .apk artifacts directly via GitHub Actions in-app — then save, share, or scan them in the Virus Lab.",
          "Copy a tailored Termux / Linux VM build script (build-apk-local.sh) and run zip2apk inside the built-in VM terminal, alongside the complete APK Build Kit guide.",
        ),
        icon = Icons.Filled.Code,
      ),
      TourModuleCardData(
        id = "bak_vm",
        title = "Isolated Desktop Sandboxes & OS Guides",
        badge = "VM Lab",
        summary = "Experiment safely inside full-screen Android, Linux, Windows & Scratch workspace sandboxes.",
        highlights = listOf(
          "Includes Terminal shell (with zip2apk), File Explorer, APK DEX/ABI Probe, Code Pad, Hex/Crypto Calc, Firewall & Snapshots.",
          "Plus hardware-checked setup guides for external real OS tools like Android AVF Terminal, Termux PRoot & Winlator.",
        ),
        icon = Icons.Filled.Terminal,
      ),
    )
  }
  TourExpandableStepLayout(
    eyebrow = "PILLAR 4 • APK LAB, BACKUPS & VMS",
    title = "APK Lab (ZIP → APK), Backups & VMs",
    subtitle = "Turn project ZIPs into real APKs every way possible, sync cloud/local archives, and test safely in sandboxes.",
    cards = cards,
    initialExpandedId = "bak_apk_kit",
  )
}

@Composable
private fun TourExpandableStepLayout(
  eyebrow: String,
  title: String,
  subtitle: String,
  cards: List<TourModuleCardData>,
  initialExpandedId: String,
) {
  var expandedId by remember { mutableStateOf(initialExpandedId) }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = eyebrow,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = title,
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    cards.forEach { card ->
      val expanded = expandedId == card.id
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
          width = if (expanded) 1.5.dp else 1.dp,
          color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .animateContentSize()
          .clickable { expandedId = if (expanded) "" else card.id }
          .testTag("tour_feature_${card.id}"),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
              contentAlignment = Alignment.Center,
            ) {
              Icon(card.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = card.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = card.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(999.dp),
            ) {
              Text(
                text = card.badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
              card.highlights.forEach { hl ->
                Text(
                  text = "• $hl",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TourThemeAndLaunchpadStep(
  selectedPresetId: String,
  onSelectPreset: (FullThemePreset) -> Unit,
  userSettings: UserSettings,
  onToggleOfflineMode: (Boolean) -> Unit,
  onToggleAutoScan: (Boolean) -> Unit,
  onFinish: (String) -> Unit,
) {
  val palette = LocalIntegrityColors.current
  val showcasePresets = remember {
    listOf("obsidian_emerald", "midnight_cyber", "royal_aurora", "arctic_daylight")
      .mapNotNull { id -> CuratedThemePresets.firstOrNull { it.id == id } }
  }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
      Text(
        text = "Customize Look & Launchpad",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }
    Text(
      text = "Tap any live preset below — or unlock full color pickers, cyber grids, corner shapes, borders & font scaling inside Settings → Theme.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    showcasePresets.forEach { preset ->
      val isSelected = selectedPresetId == preset.id
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
          width = if (isSelected) 2.dp else 1.dp,
          color = if (isSelected) preset.accent else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onSelectPreset(preset) }
          .testTag("tour_theme_${preset.id}"),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(38.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(Brush.linearGradient(listOf(preset.background, preset.gradientEnd)))
              .border(2.dp, preset.accent, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(preset.accent),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = preset.name,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "${preset.subtitle} • ${preset.backgroundStyle.label}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (isSelected) {
            Icon(Icons.Filled.Check, contentDescription = "Selected", tint = preset.accent)
          }
        }
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, palette.cardBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleOfflineMode(!userSettings.offlineMode) },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Offline Mode (Cut App Network)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Block ping tests & external links inside this app", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Spacer(Modifier.width(8.dp))
          Switch(checked = userSettings.offlineMode, onCheckedChange = onToggleOfflineMode)
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleAutoScan(!userSettings.autoScanOnLaunch) },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Auto-Scan Device on Launch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Run integrity & security checks right when opening", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Spacer(Modifier.width(8.dp))
          Switch(checked = userSettings.autoScanOnLaunch, onCheckedChange = onToggleAutoScan)
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      GuardOutlinedButton(
        onClick = { onFinish("builder") },
        modifier = Modifier
          .weight(1f)
          .testTag("onboarding_jump_ai_button"),
      ) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        ButtonLabel("App Builder")
      }
      GuardOutlinedButton(
        onClick = { onFinish("zip2apk") },
        modifier = Modifier
          .weight(1f)
          .testTag("onboarding_jump_zip2apk_button"),
      ) {
        Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        ButtonLabel("APK Lab")
      }
    }

    GuardOutlinedButton(
      onClick = { onFinish("theme") },
      modifier = Modifier
        .fillMaxWidth()
        .testTag("onboarding_jump_theme_button"),
    ) {
      Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(4.dp))
      ButtonLabel("Customize Theme Studio")
    }
  }
}

@Composable
private fun TourPillBadge(text: String, icon: ImageVector) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = RoundedCornerShape(999.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
