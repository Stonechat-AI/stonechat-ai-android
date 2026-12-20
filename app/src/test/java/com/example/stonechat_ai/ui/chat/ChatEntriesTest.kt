package com.example.stonechat_ai.ui.chat

import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.MessageRole
import com.example.stonechat_ai.domain.model.MessageStatus
import com.example.stonechat_ai.domain.model.ToolCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatEntriesTest {
    @Test
    fun `collapses tool rounds and results into one activity entry`() {
        val messages = listOf(
            message("user", MessageRole.USER, "Question"),
            message(
                "round-1",
                MessageRole.ASSISTANT,
                toolCalls = listOf(ToolCall("call-1", "web_search", """{"query":"one"}""")),
            ),
            message("tool-1", MessageRole.TOOL, "First result", toolName = "web_search"),
            message(
                "round-2",
                MessageRole.ASSISTANT,
                content = "Checking the next page.",
                toolCalls = listOf(ToolCall("call-2", "fetch_url", """{"url":"https://example.com"}""")),
            ),
            message("tool-2", MessageRole.TOOL, "Second result", toolName = "fetch_url"),
            message("answer", MessageRole.ASSISTANT, "Final answer"),
        )

        val entries = buildChatEntries(messages)

        assertEquals(3, entries.size)
        assertEquals("user", (entries[0] as ChatEntry.Message).message.id)
        val run = entries[1] as ChatEntry.ToolRun
        assertEquals(
            listOf("round-1", "tool-1", "round-2", "tool-2"),
            run.messages.map { it.id },
        )
        assertEquals("answer", (entries[2] as ChatEntry.Message).message.id)
    }

    @Test
    fun `keeps plain assistant messages outside tool activity`() {
        val messages = listOf(
            message("assistant", MessageRole.ASSISTANT, "Checking that now."),
            message("tool", MessageRole.TOOL, "Result", toolName = "web_search"),
        )

        val entries = buildChatEntries(messages)

        assertEquals(2, entries.size)
        assertTrue(entries[0] is ChatEntry.Message)
        assertTrue(entries[1] is ChatEntry.ToolRun)
    }

    @Test
    fun `does not collapse a stopped assistant before its tool call completed`() {
        val messages = listOf(
            message(
                "assistant",
                MessageRole.ASSISTANT,
                status = MessageStatus.STOPPED,
                toolCalls = listOf(ToolCall("call", "web_search", "{}")),
            ),
        )

        val entries = buildChatEntries(messages)

        assertEquals(1, entries.size)
        assertTrue(entries.single() is ChatEntry.Message)
    }

    @Test
    fun `detects legacy raw tool markup in assistant replies only`() {
        val legacy = message(
            "legacy",
            MessageRole.ASSISTANT,
            "</think><tool_call>web_search(query=\"c9 rs6\")",
        )
        val userMention = message("user", MessageRole.USER, "Why does it print <tool_call>?")
        val structured = message(
            "structured",
            MessageRole.ASSISTANT,
            toolCalls = listOf(ToolCall("call", "web_search", "{}")),
        )

        assertTrue(legacy.hasLegacyToolMarkup())
        assertTrue(!userMention.hasLegacyToolMarkup())
        assertTrue(!structured.hasLegacyToolMarkup())
    }

    @Test
    fun `truncates long tool output on a line boundary`() {
        val content = buildString {
            repeat(6) { append("Line $it with [a link](https://example.com/$it)\n") }
        }

        val preview = toolResultPreview(content, limit = 100)

        val body = preview.substringBefore("\n\n_Showing")
        assertEquals(
            "Line 0 with [a link](https://example.com/0)\nLine 1 with [a link](https://example.com/1)",
            body,
        )
        assertTrue(preview.endsWith("_Showing the first ${body.length} characters of this tool result._"))
    }

    private fun message(
        id: String,
        role: MessageRole,
        content: String = "",
        status: MessageStatus = MessageStatus.COMPLETE,
        toolCalls: List<ToolCall> = emptyList(),
        toolName: String? = null,
    ) = ChatMessage(
        id = id,
        conversationId = "conversation",
        role = role,
        content = content,
        createdAt = 0,
        status = status,
        toolCalls = toolCalls,
        toolName = toolName,
    )
}
