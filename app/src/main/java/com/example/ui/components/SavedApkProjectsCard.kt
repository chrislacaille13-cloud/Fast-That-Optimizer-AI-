package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.builder.SavedApkProject
import com.example.ui.theme.LocalIntegrityColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavedApkProjectsCard(
  projects: List<SavedApkProject>,
  activeProjectSha256: String? = null,
  isAnalyzing: Boolean = false,
  onLoadProject: (SavedApkProject) -> Unit,
  onSendToVm: (SavedApkProject) -> Unit,
  onSaveCopy: (SavedApkProject) -> Unit,
  onShareProject: (SavedApkProject) -> Unit,
  onDeleteProject: (SavedApkProject) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, palette.cardBorder),
    modifier = modifier.fillMaxWidth().testTag("saved_apk_projects_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(
          imageVector = Icons.Filled.Bookmark,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Saved APK Build Projects (${projects.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Stored offline for instant ZIP → APK reuse or 1-tap send into the built-in VM.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (projects.isEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          shape = MaterialTheme.shapes.small,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "No saved projects yet. Tap \"Save Project\" after importing a ZIP above or inside AI App Builder to keep it ready here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
          )
        }
      } else {
        projects.forEach { project ->
          val isLoaded = !activeProjectSha256.isNullOrBlank() && project.sha256 == activeProjectSha256
          val dateStr = remember(project.savedAtMillis) {
            SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(project.savedAtMillis))
          }
          val sizeLabel = remember(project.sizeBytes) {
            if (project.sizeBytes < 1024L) "${project.sizeBytes} B"
            else if (project.sizeBytes < 1024L * 1024L) "${project.sizeBytes / 1024L} KB"
            else String.format(Locale.US, "%.1f MB", project.sizeBytes / (1024.0 * 1024.0))
          }

          Surface(
            color = if (isLoaded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
              width = if (isLoaded) 1.5.dp else 1.dp,
              color = if (isLoaded) MaterialTheme.colorScheme.primary else palette.cardBorder,
            ),
            modifier = Modifier.fillMaxWidth().testTag("saved_project_item_${project.id}"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  imageVector = Icons.Filled.FolderZip,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${project.projectType} • ${project.sourceLabel} • $sizeLabel • $dateStr",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                GuardIconButton(
                  onClick = { onDeleteProject(project) },
                  modifier = Modifier.testTag("saved_project_delete_${project.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete saved project",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                GuardButton(
                  onClick = { onLoadProject(project) },
                  enabled = !isAnalyzing,
                  modifier = Modifier.testTag("saved_project_load_${project.id}"),
                ) {
                  Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  ButtonLabel(
                    when {
                      isAnalyzing && isLoaded -> "Loading…"
                      isLoaded -> "Loaded ✓"
                      else -> "Use in ZIP→APK"
                    },
                  )
                }
                GuardOutlinedButton(
                  onClick = { onSendToVm(project) },
                  modifier = Modifier.testTag("saved_project_vm_${project.id}"),
                ) {
                  Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  ButtonLabel("Send to VM")
                }
                GuardOutlinedButton(
                  onClick = { onSaveCopy(project) },
                  modifier = Modifier.testTag("saved_project_export_${project.id}"),
                ) {
                  Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  ButtonLabel("Save Copy")
                }
                GuardOutlinedButton(
                  onClick = { onShareProject(project) },
                  modifier = Modifier.testTag("saved_project_share_${project.id}"),
                ) {
                  Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  ButtonLabel("Share")
                }
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(2.dp))
    }
  }
}
