package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AiConversationEntity
import com.example.ui.AiStudioMode
import com.example.ui.theme.LocalIntegrityColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiHistorySheet(
  conversations: List<AiConversationEntity>,
  activeConversationId: Long?,
  searchQuery: String,
  onSearchChange: (String) -> Unit,
  onSelectConversation: (AiConversationEntity) -> Unit,
  onNewChat: () -> Unit,
  onRenameConversation: (Long, String) -> Unit,
  onDeleteConversation: (Long) -> Unit,
  onExportCurrent: () -> Unit,
  onClearAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  val palette = LocalIntegrityColors.current
  var renameTarget by remember { mutableStateOf<AiConversationEntity?>(null) }
  var renameText by remember { mutableStateOf("") }
  var confirmClear by remember { mutableStateOf(false) }

  val filtered = remember(conversations, searchQuery) {
    if (searchQuery.isBlank()) conversations
    else conversations.filter { it.title.contains(searchQuery, ignoreCase = true) }
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Private Chat History",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = palette.pass, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Stored strictly on this device • Zero cloud history",
              style = MaterialTheme.typography.labelSmall,
              color = palette.pass,
            )
          }
        }
        GuardButton(onClick = { onNewChat(); onDismiss() }, modifier = Modifier.testTag("ai_history_new_chat")) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          ButtonLabel("New")
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = { Text("Search private chats…") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Spacer(modifier = Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (activeConversationId != null) {
          GuardOutlinedButton(onClick = { onExportCurrent(); onDismiss() }, modifier = Modifier.weight(1f)) {
            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            ButtonLabel("Export Chat")
          }
        }
        if (conversations.isNotEmpty()) {
          GuardTextButton(onClick = { confirmClear = true }) {
            ButtonLabel("Clear All", color = palette.fail)
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      if (filtered.isEmpty()) {
        Text(
          text = if (conversations.isEmpty()) "No saved chats yet. Your private conversations will appear here." else "No chats match '$searchQuery'.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 20.dp),
        )
      } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          items(filtered, key = { it.id }) { conv ->
            val isSelected = conv.id == activeConversationId
            val modeLabel = AiStudioMode.fromId(conv.mode).label
            val dateStr = remember(conv.updatedAt) {
              SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(conv.updatedAt))
            }
            Surface(
              color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.medium,
              border = BorderStroke(
                width = 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else palette.cardBorder,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onSelectConversation(conv)
                  onDismiss()
                },
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = conv.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "$modeLabel • $dateStr",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                GuardIconButton(
                  onClick = {
                    renameTarget = conv
                    renameText = conv.title
                  }
                ) {
                  Icon(Icons.Filled.Edit, contentDescription = "Rename chat", modifier = Modifier.size(18.dp))
                }
                GuardIconButton(onClick = { onDeleteConversation(conv.id) }) {
                  Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete chat", tint = palette.fail, modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename Chat") },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it },
          singleLine = true,
          label = { Text("Chat title") },
        )
      },
      confirmButton = {
        GuardButton(onClick = {
          onRenameConversation(target.id, renameText)
          renameTarget = null
        }) { ButtonLabel("Save") }
      },
      dismissButton = {
        GuardTextButton(onClick = { renameTarget = null }) { ButtonLabel("Cancel") }
      },
    )
  }

  if (confirmClear) {
    AlertDialog(
      onDismissRequest = { confirmClear = false },
      title = { Text("Clear all private chats?") },
      text = { Text("This permanently deletes all saved local conversations and generated images from this device.") },
      confirmButton = {
        GuardButton(onClick = {
          onClearAll()
          confirmClear = false
          onDismiss()
        }) { ButtonLabel("Clear All") }
      },
      dismissButton = {
        GuardTextButton(onClick = { confirmClear = false }) { ButtonLabel("Cancel") }
      },
    )
  }
}
