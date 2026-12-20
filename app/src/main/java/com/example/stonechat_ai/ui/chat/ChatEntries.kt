package com.example.stonechat_ai.ui.chat

import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.MessageRole
import com.example.stonechat_ai.domain.model.MessageStatus

internal sealed interface ChatEntry {
    val key: String

    data class Message(val message: ChatMessage) : ChatEntry {
        override val key: String get() = message.id
    }

    data class ToolRun(val messages: List<ChatMessage>) : ChatEntry {
        override val key: String get() = "tools-${messages.first().id}"
    }
}

internal fun ChatMessage.hasLegacyToolMarkup(): Boolean =
    role == MessageRole.ASSISTANT &&
        toolCalls.isEmpty() &&
        (content.contains("<tool_call>") || content.contains("<arg_key>"))

internal fun toolResultPreview(content: String, limit: Int = 5000): String {
    if (content.length <= limit) return content
    val head = content.take(limit)
    val clipped = head.substringBeforeLast('\n', head).trimEnd()
    return clipped + "\n\n_Showing the first ${clipped.length} characters of this tool result._"
}

internal fun buildChatEntries(messages: List<ChatMessage>): List<ChatEntry> {
    val entries = mutableListOf<ChatEntry>()
    val toolRun = mutableListOf<ChatMessage>()

    fun flushToolRun() {
        if (toolRun.isEmpty()) return
        entries += ChatEntry.ToolRun(toolRun.toList())
        toolRun.clear()
    }

    messages.forEach { message ->
        val intermediateToolRound = message.role == MessageRole.ASSISTANT &&
            message.status == MessageStatus.COMPLETE &&
            message.toolCalls.isNotEmpty()
        if (intermediateToolRound || message.role == MessageRole.TOOL) {
            toolRun += message
        } else {
            flushToolRun()
            entries += ChatEntry.Message(message)
        }
    }
    flushToolRun()
    return entries
}
