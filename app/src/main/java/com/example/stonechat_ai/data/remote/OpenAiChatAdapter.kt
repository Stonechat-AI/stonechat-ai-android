package com.example.stonechat_ai.data.remote

import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.LlmEvent
import com.example.stonechat_ai.domain.model.MessageRole
import com.example.stonechat_ai.domain.model.ToolCall
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class OpenAiChatAdapter @Inject constructor(
    private val sse: SseClient,
    private val attachments: AttachmentEncoder,
) : LlmProtocolAdapter {
    override fun stream(request: LlmRequest): Flow<LlmEvent> = flow {
        val body = jsonObject(
            "model" to request.selection.modelId.json(),
            "messages" to JsonArray(buildList {
                add(jsonObject("role" to "system".json(), "content" to SYSTEM_PROMPT.json()))
                request.messages.forEach { message -> add(message.toJson()) }
            }),
            "stream" to true.json(),
            "reasoning_effort" to request.selection.reasoningEffort
                ?.takeUnless { it.equals("on", true) || it.equals("default", true) }?.json(),
            "tools" to openAiTools(request.searchEnabled, request.fetchEnabled).takeIf { it.isNotEmpty() },
        )
        val calls = sortedMapOf<Int, PendingCall>()
        sse.post(
            url = chatCompletionsUrl(request.provider.apiUrl),
            body = body,
            headers = request.apiHeaders(mapOf("Authorization" to "Bearer ${request.apiKey}")),
        ).collect { event ->
            event.obj("error")?.let { throw RemoteApiException(it.string("message") ?: "Provider returned an error") }
            val choices = event.array("choices").orEmpty()
            val choice = choices.firstOrNull() as? JsonObject ?: return@collect
            val delta = choice.obj("delta") ?: JsonObject(emptyMap())
            delta["reasoning_content"].stringOrNull()?.takeIf { it.isNotEmpty() }?.let { emit(LlmEvent.Reasoning(it)) }
                ?: delta["reasoning"].stringOrNull()?.takeIf { it.isNotEmpty() }?.let { emit(LlmEvent.Reasoning(it)) }
            delta["content"].stringOrNull()?.takeIf { it.isNotEmpty() }?.let { emit(LlmEvent.Text(it)) }
            delta.array("tool_calls").orEmpty().forEachIndexed { fallbackIndex, value ->
                val part = value as? JsonObject ?: return@forEachIndexed
                val index = part["index"]?.let { (it as? JsonPrimitive)?.content?.toIntOrNull() } ?: fallbackIndex
                val pending = calls.getOrPut(index) { PendingCall() }
                part.string("id")?.let { pending.id = it }
                part.obj("function")?.let { function ->
                    function.string("name")?.let { pending.name = it }
                    function.string("arguments")?.let { pending.arguments.append(it) }
                }
            }
            if (choice.string("finish_reason") == "tool_calls") emitCalls(calls)
        }
        emitCalls(calls)
    }

    private suspend fun kotlinx.coroutines.flow.FlowCollector<LlmEvent>.emitCalls(calls: MutableMap<Int, PendingCall>) {
        val completed = calls.values.filter { !it.emitted && it.name.isNotBlank() }
        completed.forEach { pending ->
            pending.emitted = true
            emit(
                LlmEvent.ToolCallCompleted(
                    ToolCall(
                        id = pending.id.ifBlank { "call_${UUID.randomUUID()}" },
                        name = pending.name,
                        argumentsJson = pending.arguments.toString().ifBlank { "{}" },
                    ),
                ),
            )
        }
    }

    private suspend fun ChatMessage.toJson(): JsonObject = when (role) {
        MessageRole.USER -> jsonObject(
            "role" to "user".json(),
            "content" to if (attachments.isEmpty()) content.json() else JsonArray(buildList {
                if (content.isNotBlank()) add(jsonObject("type" to "text".json(), "text" to content.json()))
                attachments.forEach { attachment ->
                    val encoded = this@OpenAiChatAdapter.attachments.encode(attachment)
                    val dataUrl = "data:${encoded.mimeType};base64,${encoded.base64}"
                    if (attachment.mimeType.startsWith("video/")) {
                        add(jsonObject("type" to "video_url".json(), "video_url" to jsonObject("url" to dataUrl.json())))
                    } else {
                        add(jsonObject("type" to "image_url".json(), "image_url" to jsonObject("url" to dataUrl.json())))
                    }
                }
            }),
        )
        MessageRole.ASSISTANT -> jsonObject(
            "role" to "assistant".json(),
            "content" to content.json(),
            "tool_calls" to toolCalls.takeIf { it.isNotEmpty() }?.let { calls ->
                JsonArray(calls.map { call ->
                    jsonObject(
                        "id" to call.id.json(),
                        "type" to "function".json(),
                        "function" to jsonObject("name" to call.name.json(), "arguments" to call.argumentsJson.json()),
                    )
                })
            },
        )
        MessageRole.TOOL -> jsonObject(
            "role" to "tool".json(),
            "tool_call_id" to toolCallId?.json(),
            "content" to content.json(),
        )
    }

    private fun chatCompletionsUrl(base: String): String = when {
        base.endsWith("/chat/completions") -> base
        base.trimEnd('/').endsWith("/v1") -> endpoint(base, "chat/completions")
        else -> endpoint(base, "v1/chat/completions")
    }

    private companion object {
        const val SYSTEM_PROMPT = "You are Stonechat, a helpful AI assistant. Use web tools when current or source-backed information is needed. Cite source URLs in answers based on web results."
    }

    private data class PendingCall(
        var id: String = "",
        var name: String = "",
        val arguments: StringBuilder = StringBuilder(),
        var emitted: Boolean = false,
    )
}
