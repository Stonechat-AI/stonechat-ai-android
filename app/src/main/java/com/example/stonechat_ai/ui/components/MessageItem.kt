@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.stonechat_ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.stonechat_ai.R
import com.example.stonechat_ai.domain.model.Attachment
import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.MessageRole
import com.example.stonechat_ai.domain.model.MessageStatus
import com.example.stonechat_ai.ui.chat.hasLegacyToolMarkup
import com.example.stonechat_ai.ui.chat.toolResultPreview
import com.example.stonechat_ai.ui.theme.StonechatAITheme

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
    var editing by rememberSaveable(message.id) { mutableStateOf(false) }
    var editText by rememberSaveable(message.id) { mutableStateOf(message.content) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Surface(
            modifier = Modifier.widthIn(max = 620.dp),
            shape = RoundedCornerShape(24.dp, 24.dp, 8.dp, 24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Column(
                Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (message.attachments.isNotEmpty()) AttachmentRow(message.attachments)
                if (message.content.isNotBlank()) Text(message.content, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Row(
            modifier = Modifier.offset(x = 14.dp, y = (-4).dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (message.content.isNotBlank()) {
                CopyIconButton(text = message.content, description = "Copy prompt")
            }
            IconButton(onClick = { editing = true }) {
                StonechatIcon(R.drawable.ic_edit, "Edit prompt", Modifier.size(18.dp))
            }
        }
    }
    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            icon = {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        StonechatIcon(
                            R.drawable.ic_edit,
                            null,
                            Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            },
            title = { Text("Edit prompt") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                        minLines = 4,
                        shape = RoundedCornerShape(20.dp),
                    )
                    Text(
                        "Saving regenerates the response and replaces later messages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(34.dp),
                shape = RoundedCornerShape(13.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    StonechatIcon(
                        R.drawable.ic_assistant,
                        null,
                        Modifier.size(19.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Text("Stonechat", style = MaterialTheme.typography.titleSmall)
            when (message.status) {
                MessageStatus.STREAMING -> Text(
                    "Responding",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                MessageStatus.STOPPED -> Text(
                    "Stopped",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> Unit
            }
        }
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
        if (message.content.isNotBlank()) {
            if (message.hasLegacyToolMarkup()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StonechatIcon(
                            R.drawable.ic_language,
                            null,
                            Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "This earlier reply contains a raw web tool call, but no tool ran. Ask again or regenerate the response to use web tools.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                MarkdownText(message.content)
            }
        }
        if (message.status == MessageStatus.STREAMING && message.content.isBlank() && message.reasoning.isBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LoadingIndicator(Modifier.size(30.dp))
                Text("Thinking…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        message.error?.let {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Text(
                    it,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (message.status != MessageStatus.STREAMING) {
            val showCopy = message.content.isNotBlank() && !message.hasLegacyToolMarkup()
            if (showCopy || isLastAssistant) {
                Row(
                    modifier = Modifier.offset(x = (-14).dp, y = (-6).dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (showCopy) {
                        CopyIconButton(text = message.content, description = "Copy response")
                    }
                    if (isLastAssistant) {
                        IconButton(
                            enabled = !generating,
                            onClick = { onRegenerate(message.id) },
                        ) {
                            StonechatIcon(R.drawable.ic_refresh, "Regenerate response", Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolMessage(message: ChatMessage, modifier: Modifier) {
    ExpandableSection(title = toolLabel(message), icon = R.drawable.ic_language, modifier = modifier) {
        MarkdownText(message.content.take(5000))
    }
}

@Composable
fun ToolActivityGroup(messages: List<ChatMessage>, modifier: Modifier = Modifier) {
    val toolMessages = messages.filter { it.role == MessageRole.TOOL }
    if (toolMessages.isEmpty()) {
        messages.filter { it.role == MessageRole.ASSISTANT && it.content.isNotBlank() }.forEach {
            Text(it.content, style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    val labels = toolMessages.map(::toolLabel)
    val title = when {
        labels.distinct().size == 1 && toolMessages.size == 1 -> labels.first()
        labels.distinct().size == 1 -> "${labels.first()} (${toolMessages.size})"
        else -> "Web tools used (${toolMessages.size})"
    }
    val showItemLabels = labels.distinct().size > 1
    val visibleMessages = messages.filter { message ->
        message.role == MessageRole.TOOL || (message.role == MessageRole.ASSISTANT && message.content.isNotBlank())
    }
    ExpandableSection(title = title, icon = R.drawable.ic_language, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            visibleMessages.forEachIndexed { index, message ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                when (message.role) {
                    MessageRole.ASSISTANT -> Text(
                        message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MessageRole.TOOL -> {
                        if (showItemLabels) {
                            Text(
                                toolLabel(message),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        MarkdownText(toolResultPreview(message.content))
                    }
                    MessageRole.USER -> Unit
                }
            }
        }
    }
}

private fun toolLabel(message: ChatMessage): String = when (message.toolName) {
    "web_search" -> "Searched the web"
    "fetch_url" -> "Fetched a web page"
    else -> message.toolName ?: "Used a web tool"
}

@Composable
private fun CopyIconButton(text: String, description: String) {
    val copy = rememberCopyText()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }
    IconButton(onClick = {
        copy(text)
        copied = true
    }) {
        StonechatIcon(
            if (copied) R.drawable.ic_check else R.drawable.ic_copy,
            if (copied) "Copied" else description,
            Modifier.size(18.dp),
            tint = if (copied) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        )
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
    val rotation by animateFloatAsState(targetValue = if (expanded) 90f else 0f, label = "Section expansion")
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().clip(shape).clickable { expanded = !expanded }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StonechatIcon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Text(
                    title,
                    Modifier.weight(1f).padding(horizontal = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
                StonechatIcon(
                    R.drawable.ic_chevron_right,
                    if (expanded) "Collapse" else "Expand",
                    Modifier.size(20.dp).rotate(rotation),
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { content() }
            }
        }
    }
}

@Composable
fun AttachmentRow(
    attachments: List<Attachment>,
    onRemove: ((Attachment) -> Unit)? = null,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        attachments.forEach { attachment ->
            Box {
                if (attachment.mimeType.startsWith("image/")) {
                    AsyncImage(
                        model = attachment.uri,
                        contentDescription = attachment.fileName,
                        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            Modifier.widthIn(max = 190.dp).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StonechatIcon(R.drawable.ic_video, null)
                            Text(
                                attachment.fileName,
                                Modifier.padding(start = 8.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                if (onRemove != null) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                    ) {
                        IconButton(onClick = { onRemove(attachment) }, modifier = Modifier.size(30.dp)) {
                            StonechatIcon(R.drawable.ic_close, "Remove ${attachment.fileName}", Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun MessageItemPreview() {
    StonechatAITheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            MessageItem(
                message = ChatMessage(
                    id = "user",
                    conversationId = "preview",
                    role = MessageRole.USER,
                    content = "Can you explain Material 3 Expressive?",
                    createdAt = 0,
                ),
                isLastAssistant = false,
                generating = false,
                onRegenerate = {},
                onEdit = { _, _ -> },
            )
            MessageItem(
                message = ChatMessage(
                    id = "assistant",
                    conversationId = "preview",
                    role = MessageRole.ASSISTANT,
                    content = "Material 3 Expressive adds playful shapes, responsive motion, and more flexible components.",
                    createdAt = 0,
                ),
                isLastAssistant = true,
                generating = false,
                onRegenerate = {},
                onEdit = { _, _ -> },
            )
        }
    }
}
