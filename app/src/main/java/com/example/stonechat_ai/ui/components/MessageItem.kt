package com.example.stonechat_ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.stonechat_ai.R
import com.example.stonechat_ai.domain.model.Attachment
import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.MessageRole
import com.example.stonechat_ai.domain.model.MessageStatus

@Composable
fun MessageItem(
    message: ChatMessage,
    isLastAssistant: Boolean,
    generating: Boolean,
    onRegenerate: (String) -> Unit,
    onEdit: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (message.role) {
        MessageRole.USER -> UserMessage(message, onEdit, modifier)
        MessageRole.ASSISTANT -> AssistantMessage(message, isLastAssistant, generating, onRegenerate, modifier)
        MessageRole.TOOL -> ToolMessage(message, modifier)
    }
}

@Composable
private fun UserMessage(
    message: ChatMessage,
    onEdit: (String, String) -> Unit,
    modifier: Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var editing by rememberSaveable(message.id) { mutableStateOf(false) }
    var editText by rememberSaveable(message.id) { mutableStateOf(message.content) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Surface(
            modifier = Modifier.widthIn(max = 620.dp),
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (message.attachments.isNotEmpty()) AttachmentRow(message.attachments)
                if (message.content.isNotBlank()) Text(message.content, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Row {
            IconButton(onClick = { clipboard.setText(AnnotatedString(message.content)) }, modifier = Modifier.size(36.dp)) {
                StonechatIcon(R.drawable.ic_copy, "Copy prompt", Modifier.size(18.dp))
            }
            IconButton(onClick = { editing = true }, modifier = Modifier.size(36.dp)) {
                StonechatIcon(R.drawable.ic_edit, "Edit prompt", Modifier.size(18.dp))
            }
        }
    }
    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Edit prompt") },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                    minLines = 4,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = editText.isNotBlank() || message.attachments.isNotEmpty(),
                    onClick = {
                        onEdit(message.id, editText)
                        editing = false
                    },
                ) { Text("Save & regenerate") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AssistantMessage(
    message: ChatMessage,
    isLastAssistant: Boolean,
    generating: Boolean,
    onRegenerate: (String) -> Unit,
    modifier: Modifier,
) {
    val clipboard = LocalClipboardManager.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (message.reasoning.isNotBlank()) {
            ExpandableSection(
                title = if (message.status == MessageStatus.STREAMING && message.content.isEmpty()) "Thinking…" else "Reasoning",
                icon = R.drawable.ic_reasoning,
            ) {
                Text(
                    message.reasoning,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = FontStyle.Italic,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (message.content.isNotBlank()) MarkdownText(message.content)
        if (message.status == MessageStatus.STREAMING && message.content.isBlank() && message.reasoning.isBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("Thinking…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        message.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        if (message.status != MessageStatus.STREAMING) {
            Row {
                IconButton(onClick = { clipboard.setText(AnnotatedString(message.content)) }, modifier = Modifier.size(36.dp)) {
                    StonechatIcon(R.drawable.ic_copy, "Copy response", Modifier.size(18.dp))
                }
                if (isLastAssistant) {
                    IconButton(enabled = !generating, onClick = { onRegenerate(message.id) }, modifier = Modifier.size(36.dp)) {
                        StonechatIcon(R.drawable.ic_refresh, "Regenerate response", Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolMessage(message: ChatMessage, modifier: Modifier) {
    val title = when (message.toolName) {
        "web_search" -> "Searched the web"
        "fetch_url" -> "Fetched a web page"
        else -> message.toolName ?: "Used a web tool"
    }
    ExpandableSection(title = title, icon = R.drawable.ic_language, modifier = modifier) {
        MarkdownText(message.content.take(5000))
    }
}

@Composable
private fun ExpandableSection(
    title: String,
    icon: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StonechatIcon(icon, null, Modifier.size(18.dp))
                Text(title, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.labelLarge)
                StonechatIcon(if (expanded) R.drawable.ic_expand_more else R.drawable.ic_chevron_right, if (expanded) "Collapse" else "Expand", Modifier.size(18.dp))
            }
            AnimatedVisibility(expanded) {
                Column(Modifier.padding(bottom = 10.dp)) { content() }
            }
        }
    }
}

@Composable
fun AttachmentRow(attachments: List<Attachment>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        attachments.forEach { attachment ->
            if (attachment.mimeType.startsWith("image/")) {
                AsyncImage(
                    model = attachment.uri,
                    contentDescription = attachment.fileName,
                    modifier = Modifier.size(88.dp),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        StonechatIcon(R.drawable.ic_video, null)
                        Text(attachment.fileName, Modifier.padding(start = 6.dp).widthIn(max = 140.dp), maxLines = 2)
                    }
                }
            }
        }
    }
}
