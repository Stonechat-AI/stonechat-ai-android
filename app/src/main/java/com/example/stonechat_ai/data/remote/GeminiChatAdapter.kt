package com.example.stonechat_ai.data.remote

import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.LlmEvent
import com.example.stonechat_ai.domain.model.MessageRole
import com.example.stonechat_ai.domain.model.ToolCall
import io.ktor.http.encodeURLPathPart
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

class GeminiChatAdapter @Inject constructor(
    private val sse: SseClient,
    private val attachments: AttachmentEncoder,
) : LlmProtocolAdapter {
    override fun stream(request: LlmRequest): Flow<LlmEvent> = flow {
        val effort = request.selection.reasoningEffort
        val thinking = when (effort?.lowercase()) {
            null, "on", "default" -> null
            "none", "off", "false" -> jsonObject("thinkingBudget" to 0.json())
            "minimal", "low" -> jsonObject("includeThoughts" to true.json(), "thinkingBudget" to 1024.json())
            "high", "xhigh", "max" -> jsonObject("includeThoughts" to true.json(), "thinkingBudget" to 24576.json())
            else -> jsonObject("includeThoughts" to true.json(), "thinkingBudget" to 8192.json())
        }
        val body = jsonObject(
            "contents" to JsonArray(request.messages.map { it.toJson() }),
            "systemInstruction" to jsonObject("parts" to JsonArray(listOf(jsonObject("text" to SYSTEM_PROMPT.json())))),
            "generationConfig" to jsonObject("thinkingConfig" to thinking),
            "tools" to geminiTools(request.searchEnabled, request.fetchEnabled).takeIf { request.searchEnabled || request.fetchEnabled },
        )
        val model = request.selection.modelId.encodeURLPathPart()
        val base = request.provider.apiUrl.trimEnd('/').removeSuffix("/models")
        sse.post(
            url = "$base/models/$model:streamGenerateContent?alt=sse",
            body = body,
            headers = request.apiHeaders(mapOf("x-goog-api-key" to request.apiKey)),
        ).collect { event ->
            event.obj("error")?.let { throw RemoteApiException(it.string("message") ?: "Gemini returned an error") }
            val candidate = event.array("candidates")?.firstOrNull() as? JsonObject ?: return@collect
            val parts = candidate.obj("content")?.array("parts").orEmpty()
            parts.forEach { element ->
                val part = element as? JsonObject ?: return@forEach
                part.string("text")?.let { text ->
                    if (part["thought"]?.toString()?.toBoolean() == true) emit(LlmEvent.Reasoning(text))
                    else emit(LlmEvent.Text(text))
                }
                part.obj("functionCall")?.let { call ->
                    val name = call.string("name") ?: return@let
                    emit(
                        LlmEvent.ToolCallCompleted(
                            ToolCall(
                                id = "gemini_${UUID.randomUUID()}",
                                name = name,
                                argumentsJson = (call["args"] ?: JsonObject(emptyMap())).toString(),
                                thoughtSignature = part.string("thoughtSignature"),
                            ),
                        ),
                    )
                }
            }
        }
    }

    private suspend fun ChatMessage.toJson(): JsonObject {
        val messageRole = when (role) {
            MessageRole.USER, MessageRole.TOOL -> "user"
            MessageRole.ASSISTANT -> "model"
        }
        return jsonObject(
            "role" to messageRole.json(),
            "parts" to JsonArray(buildList {
                when (role) {
                    MessageRole.USER -> {
                        if (content.isNotBlank()) add(jsonObject("text" to content.json()))
                        attachments.forEach { attachment ->
                            val encoded = this@GeminiChatAdapter.attachments.encode(attachment)
                            add(jsonObject(
                                "inlineData" to jsonObject(
                                    "mimeType" to encoded.mimeType.json(),
                                    "data" to encoded.base64.json(),
                                ),
                            ))
                        }
                    }
                    MessageRole.ASSISTANT -> {
                        if (content.isNotBlank()) add(jsonObject("text" to content.json()))
                        toolCalls.forEach { call ->
                            add(jsonObject(
                                "functionCall" to jsonObject(
                                    "name" to call.name.json(),
                                    "args" to runCatching { Json.parseToJsonElement(call.argumentsJson) }
                                        .getOrDefault(JsonObject(emptyMap())),
                                ),
                                "thoughtSignature" to call.thoughtSignature?.json(),
                            ))
                        }
                    }
                    MessageRole.TOOL -> add(jsonObject(
                        "functionResponse" to jsonObject(
                            "name" to (toolName ?: "web_search").json(),
                            "response" to jsonObject("result" to content.json()),
                        ),
                    ))
                }
                if (isEmpty()) add(jsonObject("text" to "".json()))
            }),
        )
    }

    private companion object {
        const val SYSTEM_PROMPT = "You are Stonechat, a helpful AI assistant. Use web tools when current or source-backed information is needed. Cite source URLs in answers based on web results."
    }
}
