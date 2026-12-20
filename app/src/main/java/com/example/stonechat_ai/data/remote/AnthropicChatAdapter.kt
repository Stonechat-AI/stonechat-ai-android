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
import kotlinx.serialization.json.JsonObject

class AnthropicChatAdapter @Inject constructor(
    private val sse: SseClient,
    private val attachments: AttachmentEncoder,
) : LlmProtocolAdapter {
    override fun stream(request: LlmRequest): Flow<LlmEvent> = flow {
        val effort = request.selection.reasoningEffort
        val thinkingEnabled = effort != null && effort !in setOf("none", "off", "false")
        val budget = when (effort?.lowercase()) {
            "minimal", "low" -> 4096
            "high", "xhigh", "max" -> 16384
            else -> 8192
        }
        val body = jsonObject(
            "model" to request.selection.modelId.json(),
            "max_tokens" to (if (thinkingEnabled) budget + 4096 else 8192).json(),
            "stream" to true.json(),
            "system" to SYSTEM_PROMPT.json(),
            "messages" to JsonArray(request.messages.map { it.toJson() }),
            "thinking" to if (thinkingEnabled) jsonObject("type" to "enabled".json(), "budget_tokens" to budget.json()) else null,
            "tools" to anthropicTools(request.searchEnabled, request.fetchEnabled).takeIf { it.isNotEmpty() },
        )
        val pending = mutableMapOf<Int, PendingAnthropicCall>()
        sse.post(
            url = when {
                request.provider.apiUrl.endsWith("/messages") -> request.provider.apiUrl
                request.provider.apiUrl.trimEnd('/').endsWith("/v1") -> endpoint(request.provider.apiUrl, "messages")
                else -> endpoint(request.provider.apiUrl, "v1/messages")
            },
            body = body,
            headers = request.apiHeaders(
                mapOf(
                    "x-api-key" to request.apiKey,
                    "anthropic-version" to "2023-06-01",
                ),
            ),
        ).collect { event ->
            event.obj("error")?.let { throw RemoteApiException(it.string("message") ?: "Anthropic returned an error") }
            when (event.string("type")) {
                "content_block_start" -> {
                    val index = event["index"].toString().toInt()
                    val block = event.obj("content_block")
                    if (block?.string("type") == "tool_use") {
                        pending[index] = PendingAnthropicCall(
                            id = block.string("id") ?: "toolu_${UUID.randomUUID()}",
                            name = block.string("name").orEmpty(),
                        )
                    }
                }
                "content_block_delta" -> {
                    val delta = event.obj("delta") ?: return@collect
                    when (delta.string("type")) {
                        "text_delta" -> delta.string("text")?.let { emit(LlmEvent.Text(it)) }
                        "thinking_delta" -> delta.string("thinking")?.let { emit(LlmEvent.Reasoning(it)) }
                        "signature_delta" -> delta.string("signature")?.let { emit(LlmEvent.ReasoningSignature(it)) }
                        "input_json_delta" -> {
                            val index = event["index"].toString().toInt()
                            delta.string("partial_json")?.let { pending[index]?.arguments?.append(it) }
                        }
                    }
                }
                "content_block_stop" -> {
                    val index = event["index"].toString().toInt()
                    pending.remove(index)?.let { call ->
                        emit(
                            LlmEvent.ToolCallCompleted(
                                ToolCall(call.id, call.name, call.arguments.toString().ifBlank { "{}" }),
                            ),
                        )
                    }
                }
            }
        }
    }

    private suspend fun ChatMessage.toJson(): JsonObject = when (role) {
        MessageRole.USER -> jsonObject(
            "role" to "user".json(),
            "content" to if (attachments.isEmpty()) content.json() else JsonArray(buildList {
                if (content.isNotBlank()) add(jsonObject("type" to "text".json(), "text" to content.json()))
                attachments.forEach { attachment ->
                    val encoded = this@AnthropicChatAdapter.attachments.encode(attachment)
                    if (attachment.mimeType.startsWith("image/")) {
                        add(jsonObject(
                            "type" to "image".json(),
                            "source" to jsonObject(
                                "type" to "base64".json(),
                                "media_type" to encoded.mimeType.json(),
                                "data" to encoded.base64.json(),
                            ),
                        ))
                    } else {
                        add(jsonObject(
                            "type" to "text".json(),
                            "text" to "[Video ${attachment.fileName}: this Anthropic endpoint accepts image attachments only]".json(),
                        ))
                    }
                }
            }),
        )
        MessageRole.ASSISTANT -> jsonObject(
            "role" to "assistant".json(),
            "content" to JsonArray(buildList {
                if (reasoning.isNotBlank() && reasoningSignature != null) {
                    add(jsonObject(
                        "type" to "thinking".json(),
                        "thinking" to reasoning.json(),
                        "signature" to reasoningSignature.json(),
                    ))
                }
                if (content.isNotBlank()) add(jsonObject("type" to "text".json(), "text" to content.json()))
                toolCalls.forEach { call ->
                    add(jsonObject(
                        "type" to "tool_use".json(),
                        "id" to call.id.json(),
                        "name" to call.name.json(),
                        "input" to runCatching { kotlinx.serialization.json.Json.parseToJsonElement(call.argumentsJson) }
                            .getOrDefault(JsonObject(emptyMap())),
                    ))
                }
                if (isEmpty()) add(jsonObject("type" to "text".json(), "text" to "".json()))
            }),
        )
        MessageRole.TOOL -> jsonObject(
            "role" to "user".json(),
            "content" to JsonArray(listOf(jsonObject(
                "type" to "tool_result".json(),
                "tool_use_id" to toolCallId?.json(),
                "content" to content.json(),
            ))),
        )
    }

    private data class PendingAnthropicCall(
        val id: String,
        val name: String,
        val arguments: StringBuilder = StringBuilder(),
    )

    private companion object {
        const val SYSTEM_PROMPT = "You are Stonechat, a helpful AI assistant. Use web tools when current or source-backed information is needed. Cite source URLs in answers based on web results."
    }
}
