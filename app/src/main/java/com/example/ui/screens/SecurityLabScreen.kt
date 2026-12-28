package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.builder.SavedApkProject
import com.example.core.security.FileThreatReport
import com.example.core.security.MalwareDeviceScanReport
import com.example.core.security.ThreatActionType
import com.example.core.security.ThreatFinding
import com.example.core.security.ThreatVerdict
import com.example.data.local.MalwareScanEntity
import com.example.ui.LabTab
import com.example.ui.SecurityLabUiState
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.GuardTextButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.ZipToApkLabSection
import com.example.ui.theme.LocalIntegrityColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityLabScreen(
  uiState: SecurityLabUiState,
  history: List<MalwareScanEntity>,
  savedProjects: List<SavedApkProject> = emptyList(),
  onSelectTab: (LabTab) -> Unit,
  onRunDeepVirusScan: () -> Unit,
  onInspectFile: (android.net.Uri) -> Unit,
  onAnalyzeZip: (android.net.Uri) -> Unit,
  onSaveCurrentProject: () -> Unit = {},
  onLoadSavedProject: (SavedApkProject) -> Unit = {},
  onSendSavedProjectToVm: (SavedApkProject) -> Unit = {},
  onExportSavedProject: (SavedApkProject, android.net.Uri) -> Unit = { _, _ -> },
  onShareSavedProject: (SavedApkProject, (File, String, String) -> Unit) -> Unit = { _, _ -> },
  onDeleteSavedProject: (SavedApkProject) -> Unit = {},
  onSaveBuildKit: (android.net.Uri) -> Unit,
  onShareBuildKit: ((File, String, String) -> Unit) -> Unit,
  onExtractPrebuiltApk: () -> Unit,
  onCompileZipOnGitHub: (String, String, Boolean) -> Unit,
  onSaveBuiltApk: (android.net.Uri) -> Unit,
  onShareBuiltApk: ((File, String, String) -> Unit) -> Unit,
  onScanBuiltApk: () -> Unit,
  onThreatAction: (ThreatActionType, String?, String?) -> Unit,
  onCopyText: (String, String, String) -> Unit,
  onDeleteLog: (Long) -> Unit,
  onClearLogs: () -> Unit,
  onSendThreatToAi: ((String) -> Unit)? = null,
  onSendZipToAi: ((String) -> Unit)? = null,
  onShareFile: (File, String, String) -> Unit,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }

  val palette = LocalIntegrityColors.current

  val fileInspectPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) onInspectFile(uri)
  }

  val zipProjectPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) onAnalyzeZip(uri)
  }

  val createKitLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip")
  ) { uri ->
    if (uri != null) onSaveBuildKit(uri)
  }

  var pendingExportProject by remember { mutableStateOf<SavedApkProject?>(null) }

  val saveApkLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
  ) { uri ->
    if (uri != null) onSaveBuiltApk(uri)
  }

  val exportSavedProjectLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip")
  ) { uri ->
    val proj = pendingExportProject
    pendingExportProject = null
    if (uri != null && proj != null) onExportSavedProject(proj, uri)
  }

  val listState = rememberLazyListState()
  LaunchedEffect(uiState.loadedZipTick) {
    if (uiState.loadedZipTick > 0 && uiState.selectedTab == LabTab.ZIP_TO_APK) {
      listState.animateScrollToItem(0)
    }
  }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier.fillMaxSize(),
  ) {
    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
    ) {
      // Header
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (onBack != null) {
            GuardIconButton(onClick = onBack, modifier = Modifier.testTag("lab_back_button")) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Navigate back",
                tint = MaterialTheme.colorScheme.onBackground,
              )
            }
          }
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(40.dp)
              .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
          ) {
            Icon(
              imageVector = if (uiState.selectedTab == LabTab.VIRUS_SCANNER) Icons.Filled.BugReport else Icons.Filled.FolderZip,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (uiState.selectedTab == LabTab.ZIP_TO_APK) "APK LAB • ZIP → APK STUDIO" else "SECURITY LAB • MALWARE SHIELD",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
            Text(
              text = if (uiState.selectedTab == LabTab.ZIP_TO_APK) "APK Lab & ZIP → APK" else "Virus Scan & APK Lab",
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
        }
      }

      // Segmented Mode Chips
      item {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          FilterChip(
            selected = uiState.selectedTab == LabTab.ZIP_TO_APK,
            onClick = { onSelectTab(LabTab.ZIP_TO_APK) },
            leadingIcon = {
              Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = { Text("ZIP → APK Lab", fontWeight = FontWeight.SemiBold) },
            modifier = Modifier.testTag("lab_tab_zip"),
          )
          FilterChip(
            selected = uiState.selectedTab == LabTab.VIRUS_SCANNER,
            onClick = { onSelectTab(LabTab.VIRUS_SCANNER) },
            leadingIcon = {
              Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = { Text("Virus Scanner") },
            modifier = Modifier.testTag("lab_tab_virus"),
          )
        }
      }

      // Error banner if any
      if (uiState.errorMessage != null) {
        item {
          Surface(
            color = palette.failContainer,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, palette.fail.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = palette.fail)
              Spacer(modifier = Modifier.width(8.dp))
              Text(uiState.errorMessage, style = MaterialTheme.typography.bodySmall, color = palette.onFailContainer)
            }
          }
        }
      }

      if (uiState.selectedTab == LabTab.VIRUS_SCANNER) {
        // Action Hero Card
        item {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Text(
                text = "Deep Malware & File Inspector",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Checks Accessibility abuse, Device Admins, User CA certs, HTTP proxies, app permission combos, debuggable flags, SHA-256 hashes, EICAR test signatures, magic-byte spoofing, Zip-Slip, compression bombs & entropy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(14.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GuardButton(
                  onClick = onRunDeepVirusScan,
                  enabled = !uiState.isScanningDevice,
                  modifier = Modifier.weight(1f).testTag("virus_scan_apps_button"),
                ) {
                  Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  ButtonLabel(if (uiState.isScanningDevice) "Scanning…" else "Scan Device")
                }
                GuardOutlinedButton(
                  onClick = { fileInspectPicker.launch(arrayOf("*/*")) },
                  enabled = !uiState.isInspectingFile,
                  modifier = Modifier.weight(1f).testTag("virus_scan_file_button"),
                ) {
                  if (uiState.isInspectingFile) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                  } else {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  ButtonLabel("Scan File/APK")
                }
              }

              if (uiState.isScanningDevice) {
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                  progress = { uiState.deviceScanProgress },
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = uiState.deviceScanLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // File Inspection Report (if any)
        uiState.fileReport?.let { fileReport ->
          item {
            FileThreatReportCard(
              report = fileReport,
              onCopyHash = { hash -> onCopyText("SHA-256", hash, "SHA-256 hash copied") },
              onSendToAi = onSendThreatToAi?.let { fn -> { fn(fileReport.toAiContextSummary()) } },
            )
          }
        }

        // Device Deep Audit Report (if any)
        uiState.deviceReport?.let { report ->
          item {
            DeviceThreatSummaryCard(
              report = report,
              onThreatAction = onThreatAction,
              onSendToAi = onSendThreatToAi?.let { fn -> { fn(report.toAiContextSummary()) } },
            )
          }
          if (report.findings.isNotEmpty()) {
            item {
              SectionHeader(eyebrow = "Evidence", title = "Threat Findings (${report.findings.size})")
            }
            items(report.findings, key = { it.id }) { finding ->
              ThreatFindingCard(
                finding = finding,
                onAction = { onThreatAction(finding.actionType, finding.packageName, finding.sha256) },
                onCopyHash = { h -> onCopyText("SHA-256", h, "SHA-256 hash copied") },
              )
            }
          }
        }

        // Local Malware Scan History
        if (history.isNotEmpty()) {
          item {
            SectionHeader(
              eyebrow = "Local Log",
              title = "Recent Threat Scans",
              trailing = {
                GuardTextButton(onClick = onClearLogs) {
                  ButtonLabel("Clear")
                }
              },
            )
          }
          items(history.take(10), key = { it.id }) { entry ->
            val color = when {
              entry.riskScore >= 65 -> palette.fail
              entry.riskScore >= 32 -> palette.warn
              else -> palette.pass
            }
            val dateStr = remember(entry.timestampMillis) {
              SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(entry.timestampMillis))
            }
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.medium,
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(entry.targetLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
                  Text("${entry.verdict} • Risk ${entry.riskScore}/100 • $dateStr", style = MaterialTheme.typography.bodySmall, color = color)
                }
                GuardIconButton(onClick = { onDeleteLog(entry.id) }) {
                  Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete log", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
        }
      } else {
        // ZIP -> APK Lab
        item {
          ZipToApkLabSection(
            analysis = uiState.zipAnalysis,
            isAnalyzing = uiState.isAnalyzingZip,
            isBuildingApk = uiState.isBuildingApk,
            apkBuildProgress = uiState.apkBuildProgress,
            builtApk = uiState.builtApk,
            offlineMode = uiState.offlineMode,
            savedGithubToken = uiState.savedGithubToken,
            savedProjects = savedProjects,
            onPickZip = { zipProjectPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
            onSaveCurrentProject = onSaveCurrentProject,
            onLoadSavedProject = onLoadSavedProject,
            onSendSavedProjectToVm = onSendSavedProjectToVm,
            onExportSavedProject = { project ->
              pendingExportProject = project
              exportSavedProjectLauncher.launch(project.fileName)
            },
            onShareSavedProject = { project -> onShareSavedProject(project, onShareFile) },
            onDeleteSavedProject = onDeleteSavedProject,
            onSaveBuildKit = {
              val base = uiState.zipAnalysis?.fileName?.removeSuffix(".zip") ?: "project"
              createKitLauncher.launch("${base}-apk-build-kit.zip")
            },
            onShareBuildKit = { onShareBuildKit(onShareFile) },
            onCopyWorkflow = { yaml -> onCopyText("GitHub Actions YAML", yaml, "Workflow YAML copied") },
            onExtractPrebuiltApk = onExtractPrebuiltApk,
            onCompileOnGitHub = onCompileZipOnGitHub,
            onSaveBuiltApk = {
              val name = uiState.builtApk?.fileName ?: "app-debug.apk"
              saveApkLauncher.launch(name)
            },
            onShareBuiltApk = { onShareBuiltApk(onShareFile) },
            onScanBuiltApk = onScanBuiltApk,
            onCopyTermuxScript = { script -> onCopyText("Termux APK Script", script, "build-apk-local.sh copied") },
            onFixWithAi = onSendZipToAi,
          )
        }
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }
}

@Composable
private fun DeviceThreatSummaryCard(
  report: MalwareDeviceScanReport,
  onThreatAction: (ThreatActionType, String?, String?) -> Unit,
  onSendToAi: (() -> Unit)?,
) {
  val color = verdictTint(report.verdict)
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("DEVICE THREAT VERDICT", style = MaterialTheme.typography.labelSmall, color = color)
          Text(
            text = "${report.verdict.label} (Risk ${report.riskScore}/100)",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "${report.appsScanned} apps inspected • ${report.findings.size} finding(s) • ${report.durationMs}ms",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Icon(
          imageVector = if (report.verdict == ThreatVerdict.CLEAN) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
          contentDescription = null,
          tint = color,
          modifier = Modifier.size(32.dp),
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      report.postureChecks.forEach { p ->
        val pColor = if (p.isFlagged) LocalIntegrityColors.current.warn else LocalIntegrityColors.current.pass
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onThreatAction(p.actionType, null, null) }
            .padding(vertical = 6.dp),
        ) {
          Icon(
            imageVector = if (p.isFlagged) Icons.Filled.WarningAmber else Icons.Filled.Security,
            contentDescription = null,
            tint = pColor,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(p.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
          Text(p.value, style = MaterialTheme.typography.labelSmall, color = pColor)
        }
      }
      if (onSendToAi != null) {
        Spacer(modifier = Modifier.height(10.dp))
        GuardOutlinedButton(onClick = onSendToAi, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          ButtonLabel("Ask AI Virus Analyst to Explain")
        }
      }
    }
  }
}

@Composable
private fun FileThreatReportCard(
  report: FileThreatReport,
  onCopyHash: (String) -> Unit,
  onSendToAi: (() -> Unit)?,
) {
  val palette = LocalIntegrityColors.current
  val color = verdictTint(report.verdict)

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
          Text("FILE INSPECTION • ${report.verdict.label.uppercase(Locale.US)}", style = MaterialTheme.typography.labelSmall, color = color)
          Text(report.fileName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
          Text(
            "${report.detectedMagicType} • ${report.sizeBytes / 1024} KB • Entropy ${"%.2f".format(report.entropy)}/8",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
          Text("${report.riskScore}", style = MaterialTheme.typography.titleMedium, color = color, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("SHA-256: ${report.sha256}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
          Text("MD5: ${report.md5}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          if (report.archiveEntryCount > 0) {
            Text("Archive entries inspected: ${report.archiveEntryCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          if (report.eicarDetected) {
            Text("EICAR anti-virus test signature MATCHED!", style = MaterialTheme.typography.labelSmall, color = palette.fail, fontWeight = FontWeight.Bold)
          }
        }
      }

      report.findings.forEach { f ->
        Surface(
          color = palette.warn.copy(alpha = 0.08f),
          shape = MaterialTheme.shapes.small,
          border = BorderStroke(1.dp, palette.warn.copy(alpha = 0.3f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text("${f.title} (${f.severity}/100)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(f.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        GuardOutlinedButton(onClick = { onCopyHash(report.sha256) }, modifier = Modifier.weight(1f)) {
          Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          ButtonLabel("Copy SHA-256")
        }
        if (onSendToAi != null) {
          GuardButton(onClick = onSendToAi, modifier = Modifier.weight(1f)) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            ButtonLabel("AI Analyst")
          }
        }
      }
    }
  }
}

@Composable
private fun ThreatFindingCard(
  finding: ThreatFinding,
  onAction: () -> Unit,
  onCopyHash: (String) -> Unit,
) {
  val palette = LocalIntegrityColors.current
  var expanded by remember { mutableStateOf(false) }
  val color = when {
    finding.severity >= 65 -> palette.fail
    finding.severity >= 32 -> palette.warn
    else -> palette.info
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, color.copy(alpha = 0.32f)),
    modifier = Modifier
      .fillMaxWidth()
      .clickable { expanded = !expanded },
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(finding.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
          Text("${finding.category} • Risk ${finding.severity}/100", style = MaterialTheme.typography.labelSmall, color = color)
        }
        Icon(
          imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = "Toggle details",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(finding.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

      AnimatedVisibility(visible = expanded) {
        Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Evidence:\n${finding.evidence}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text("Fix: ${finding.recommendation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (finding.actionType != ThreatActionType.NONE) {
              GuardButton(onClick = onAction) {
                ButtonLabel(
                  when (finding.actionType) {
                    ThreatActionType.UNINSTALL -> "Uninstall"
                    ThreatActionType.APP_DETAILS -> "App Info"
                    ThreatActionType.OPEN_ACCESSIBILITY -> "Accessibility"
                    ThreatActionType.OPEN_SECURITY -> "Security Settings"
                    ThreatActionType.OPEN_VPN -> "VPN Settings"
                    ThreatActionType.OPEN_WIRELESS -> "Network Settings"
                    else -> "Fix"
                  }
                )
              }
            }
            if (!finding.sha256.isNullOrBlank()) {
              GuardOutlinedButton(onClick = { onCopyHash(finding.sha256) }) {
                ButtonLabel("Copy Hash")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun verdictTint(verdict: ThreatVerdict): Color {
  val palette = LocalIntegrityColors.current
  return when (verdict) {
    ThreatVerdict.CLEAN -> palette.pass
    ThreatVerdict.LOW_RISK -> palette.info
    ThreatVerdict.SUSPICIOUS -> palette.warn
    ThreatVerdict.HIGH_RISK -> palette.fail
  }
}
