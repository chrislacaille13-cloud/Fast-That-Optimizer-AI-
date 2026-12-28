package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SavedScanSummary
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.GuardTextButton
import com.example.ui.components.ScoreSparklineChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.verdictColor
import com.example.ui.theme.LocalIntegrityColors
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun HistoryScreen(
  history: List<SavedScanSummary>,
  hasCurrentScan: Boolean,
  onShareReport: (asJson: Boolean) -> Unit,
  onDeleteScan: (Long) -> Unit,
  onClearAll: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }
  val palette = LocalIntegrityColors.current
  var showClearDialog by remember { mutableStateOf(false) }
  var showShareDialog by remember { mutableStateOf(false) }
  var selectedSnapshot by remember { mutableStateOf<SavedScanSummary?>(null) }

  val emptyArtPreview = if (LocalInspectionMode.current) {
    painterResource(R.drawable.img_empty_history)
  } else {
    null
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
      // Top Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = if (onBack != null) 4.dp else 16.dp, end = 8.dp, top = 14.dp, bottom = 8.dp),
      ) {
        if (onBack != null) {
          GuardIconButton(
            onClick = onBack,
            modifier = Modifier.testTag("history_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "AUDIT LOG",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
          Text(
            text = stringResource(R.string.history_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = stringResource(R.string.history_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        GuardIconButton(
          onClick = { showShareDialog = true },
          enabled = hasCurrentScan,
          modifier = Modifier.testTag("share_report_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Share,
            contentDescription = stringResource(R.string.action_share_report),
            tint = if (hasCurrentScan) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
          )
        }
        if (history.isNotEmpty()) {
          GuardIconButton(
            onClick = { showClearDialog = true },
            modifier = Modifier.testTag("clear_history_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteSweep,
              contentDescription = stringResource(R.string.action_clear_history),
              tint = palette.fail,
            )
          }
        }
        GuardIconButton(
          onClick = onOpenSettings,
          modifier = Modifier.testTag("open_settings_button_history"),
        ) {
          Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = stringResource(R.string.cd_open_settings),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (history.isEmpty()) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
          modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        ) {
          AsyncImage(
            model = R.drawable.img_empty_history,
            contentDescription = stringResource(R.string.cd_empty_history),
            placeholder = emptyArtPreview,
            error = emptyArtPreview,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(180.dp)
              .clip(RoundedCornerShape(24.dp)),
          )
          Spacer(modifier = Modifier.height(18.dp))
          Text(
            text = stringResource(R.string.empty_history_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = stringResource(R.string.empty_history_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          // Trend Card
          item {
            val chronological = history.take(12).reversed()
            val latest = history.first()
            val minScore = chronological.minOf { it.score }
            val maxScore = chronological.maxOf { it.score }
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.extraLarge,
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text(
                      text = "LAST ${chronological.size} AUDITS",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                      text = stringResource(R.string.section_score_trend),
                      style = MaterialTheme.typography.titleLarge,
                      color = MaterialTheme.colorScheme.onBackground,
                    )
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      text = "${latest.score}",
                      style = MaterialTheme.typography.headlineMedium,
                      color = verdictColor(latest.verdict),
                    )
                    Text(
                      text = "LOW $minScore • HIGH $maxScore",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                Spacer(modifier = Modifier.height(8.dp))
                ScoreSparklineChart(scansChronological = chronological)
              }
            }
          }

          item {
            SectionHeader(
              eyebrow = "Local Room Database",
              title = "${stringResource(R.string.section_past_scans)} (${history.size})",
            )
          }

          itemsIndexed(history, key = { _, item -> item.id }) { index, scan ->
            val previous = history.getOrNull(index + 1)
            val delta = previous?.let { scan.score - it.score }
            HistoryRowCard(
              scan = scan,
              delta = delta,
              onOpenSnapshot = { selectedSnapshot = scan },
              onDelete = { onDeleteScan(scan.id) },
            )
          }

          item { Spacer(modifier = Modifier.height(12.dp)) }
        }
      }
    }
  }

  if (showClearDialog) {
    AlertDialog(
      onDismissRequest = { showClearDialog = false },
      title = { Text(stringResource(R.string.dialog_clear_title)) },
      text = { Text(stringResource(R.string.dialog_clear_body)) },
      confirmButton = {
        GuardTextButton(
          onClick = {
            showClearDialog = false
            onClearAll()
          },
        ) {
          ButtonLabel(stringResource(R.string.dialog_confirm_clear), color = palette.fail)
        }
      },
      dismissButton = {
        GuardTextButton(onClick = { showClearDialog = false }) {
          ButtonLabel(stringResource(R.string.dialog_cancel))
        }
      },
    )
  }

  if (showShareDialog) {
    AlertDialog(
      onDismissRequest = { showShareDialog = false },
      title = { Text(stringResource(R.string.action_share_report)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Choose an export format for your latest integrity audit:",
            style = MaterialTheme.typography.bodyMedium,
          )
          Spacer(modifier = Modifier.height(4.dp))
          GuardOutlinedButton(
            onClick = {
              showShareDialog = false
              onShareReport(false)
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            ButtonLabel("Plain Text Summary")
          }
          GuardOutlinedButton(
            onClick = {
              showShareDialog = false
              onShareReport(true)
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            ButtonLabel("Structured JSON Report")
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        GuardTextButton(onClick = { showShareDialog = false }) {
          ButtonLabel(stringResource(R.string.dialog_cancel))
        }
      },
    )
  }

  selectedSnapshot?.let { snapshot ->
    val locale = LocalLocale.current.platformLocale
    val fmt = remember(locale) { SimpleDateFormat("MMM d, yyyy • HH:mm:ss", locale) }
    AlertDialog(
      onDismissRequest = { selectedSnapshot = null },
      title = {
        Column {
          Text(stringResource(R.string.snapshot_title))
          Text(
            text = fmt.format(Date(snapshot.timestampMillis)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      text = {
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Score: ${snapshot.score}/100", style = MaterialTheme.typography.titleMedium)
            Text(
              text = snapshot.verdict.name,
              style = MaterialTheme.typography.labelMedium,
              color = verdictColor(snapshot.verdict),
            )
          }
          Text(
            text = "${snapshot.deviceLabel} • ${snapshot.androidRelease}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "Keystore: ${snapshot.keystoreLevel}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
          HorizontalDivider(color = palette.cardBorder)
          snapshot.checks.forEach { check ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              StatusPill(status = check.status)
              Spacer(modifier = Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = check.title,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = check.summary,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        GuardTextButton(onClick = { selectedSnapshot = null }) {
          ButtonLabel(stringResource(R.string.dialog_close))
        }
      },
    )
  }
}

@Composable
private fun HistoryRowCard(
  scan: SavedScanSummary,
  delta: Int?,
  onOpenSnapshot: () -> Unit,
  onDelete: () -> Unit,
) {
  val palette = LocalIntegrityColors.current
  val accent = verdictColor(scan.verdict)
  val locale = LocalLocale.current.platformLocale
  val dateLabel = remember(scan.timestampMillis, locale) {
    SimpleDateFormat("MMM d, yyyy • HH:mm", locale).format(Date(scan.timestampMillis))
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, palette.cardBorder),
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onOpenSnapshot),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(48.dp)
          .background(accent.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
      ) {
        Text(
          text = scan.score.toString(),
          style = MaterialTheme.typography.titleLarge,
          color = accent,
          fontWeight = FontWeight.Bold,
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = scan.verdict.name,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
          )
          if (delta != null && delta != 0) {
            Spacer(modifier = Modifier.width(6.dp))
            val deltaColor = if (delta > 0) palette.pass else palette.fail
            Icon(
              imageVector = if (delta > 0) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
              contentDescription = null,
              tint = deltaColor,
              modifier = Modifier.size(12.dp),
            )
            Text(
              text = if (delta > 0) "+$delta" else "$delta",
              style = MaterialTheme.typography.labelSmall,
              color = deltaColor,
            )
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = dateLabel,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "${scan.passCount} pass • ${scan.warnCount} warn • ${scan.failCount} fail",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      GuardIconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("delete_scan_${scan.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = stringResource(R.string.cd_delete_scan),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}
