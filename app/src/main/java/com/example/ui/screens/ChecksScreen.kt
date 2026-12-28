package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.CheckCategory
import com.example.core.model.CheckStatus
import com.example.core.model.IntegrityCheckResult
import com.example.core.model.RemediationActionType
import com.example.ui.CheckFilter
import com.example.ui.IntegrityUiState
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColor
import com.example.ui.theme.LocalIntegrityColors

@Composable
fun ChecksScreen(
  uiState: IntegrityUiState,
  onSelectFilter: (CheckFilter) -> Unit,
  onCopyEvidence: (String, String) -> Unit,
  onFixIssue: (RemediationActionType, String?) -> Unit,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }
  val palette = LocalIntegrityColors.current
  val filtered = uiState.filteredChecks
  var expandedId by remember { mutableStateOf<String?>(null) }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier.fillMaxSize(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
    ) {
      // Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(
            start = if (onBack != null) 4.dp else 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = 8.dp,
          ),
      ) {
        if (onBack != null) {
          GuardIconButton(
            onClick = onBack,
            modifier = Modifier.testTag("checks_back_button"),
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
            text = "LIVE INSPECTOR",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
          Text(
            text = stringResource(R.string.checks_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = stringResource(R.string.checks_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Filter Chips
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        CheckFilter.entries.forEach { filter ->
          val selected = uiState.selectedFilter == filter
          FilterChip(
            selected = selected,
            onClick = { onSelectFilter(filter) },
            label = {
              Text(
                text = filter.label,
                style = MaterialTheme.typography.labelMedium,
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
          )
        }
      }

      if (filtered.isEmpty()) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              imageVector = Icons.Filled.FilterList,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(40.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = stringResource(R.string.empty_filtered_checks),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          items(filtered, key = { it.id }) { check ->
            val isExpanded = expandedId == check.id
            CheckDetailCard(
              check = check,
              expanded = isExpanded,
              onToggle = { expandedId = if (isExpanded) null else check.id },
              onCopyEvidence = {
                onCopyEvidence(check.title, "${check.title} [${check.status.label}]\n${check.evidence}")
              },
              onFixIssue = onFixIssue,
            )
          }
          item { Spacer(modifier = Modifier.height(12.dp)) }
        }
      }
    }
  }
}

@Composable
fun CheckDetailCard(
  check: IntegrityCheckResult,
  expanded: Boolean,
  onToggle: () -> Unit,
  onCopyEvidence: () -> Unit,
  onFixIssue: (RemediationActionType, String?) -> Unit,
  modifier: Modifier = Modifier,
  showActions: Boolean = true,
) {
  val palette = LocalIntegrityColors.current
  val accent = statusColor(check.status)
  val catIcon = when (check.category) {
    CheckCategory.ROOT -> Icons.Outlined.AdminPanelSettings
    CheckCategory.SYSTEM -> Icons.Filled.Security
    CheckCategory.HARDWARE -> Icons.Filled.Memory
    CheckCategory.HYGIENE -> Icons.Outlined.Tune
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(
      width = 1.dp,
      color = if (expanded) accent.copy(alpha = 0.5f) else palette.cardBorder,
    ),
    modifier = modifier
      .fillMaxWidth()
      .animateContentSize(animationSpec = spring(dampingRatio = 0.85f))
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onToggle)
      .testTag("check_card_${check.id}"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(38.dp)
            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
        ) {
          Icon(
            imageVector = catIcon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            StatusPill(status = check.status)
            Text(
              text = "${check.category.label.uppercase()} • ${check.durationMs}ms",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(modifier = Modifier.height(5.dp))
          Text(
            text = check.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = check.summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Icon(
          imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = stringResource(R.string.cd_expand_check),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(22.dp),
        )
      }

      AnimatedVisibility(visible = expanded) {
        Column(modifier = Modifier.padding(top = 12.dp)) {
          HorizontalDivider(color = palette.cardBorder)
          Spacer(modifier = Modifier.height(10.dp))

          Text(
            text = "TECHNICAL EVIDENCE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = check.evidence,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.padding(10.dp),
            )
          }

          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "RECOMMENDATION",
            style = MaterialTheme.typography.labelSmall,
            color = accent,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = check.remediationHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          if (showActions) {
            Spacer(modifier = Modifier.height(12.dp))

            if (check.targetPackages.isNotEmpty()) {
              check.targetPackages.forEach { pkg ->
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                ) {
                  Text(
                    text = pkg,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.fail,
                    modifier = Modifier.weight(1f),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  GuardButton(
                    onClick = { onFixIssue(RemediationActionType.UNINSTALL_PACKAGE, pkg) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.DeleteOutline,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    ButtonLabel("Remove")
                  }
                }
              }
              Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              GuardOutlinedButton(
                onClick = onCopyEvidence,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.ContentCopy,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                ButtonLabel("Copy")
              }

              if (check.actionType != RemediationActionType.NONE &&
                check.status != CheckStatus.PASS &&
                check.targetPackages.isEmpty()
              ) {
                GuardButton(
                  onClick = { onFixIssue(check.actionType, null) },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Build,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  ButtonLabel("Fix Issue")
                }
              }
            }
          }
        }
      }
    }
  }
}
