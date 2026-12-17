package com.example.stonechat_ai.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ProviderProtocol {
    OPENAI,
    ANTHROPIC,
    GEMINI,
}

@Serializable
data class ModelInfo(
    val id: String,
    val name: String,
    val attachment: Boolean = false,
    val reasoning: Boolean = false,
    val toolCall: Boolean = true,
    val inputModalities: List<String> = listOf("text"),
    val reasoningEfforts: List<String> = emptyList(),
    val reasoningToggle: Boolean = false,
    val custom: Boolean = false,
) {
    val supportsImages: Boolean get() = attachment && "image" in inputModalities
    val supportsVideo: Boolean get() = attachment && "video" in inputModalities
}

@Serializable
data class ProviderInfo(
    val id: String,
    val name: String,
    val apiUrl: String,
    val protocol: ProviderProtocol,
    val documentationUrl: String? = null,
    val models: List<ModelInfo> = emptyList(),
    val supported: Boolean = true,
    val configured: Boolean = false,
)

@Serializable
data class ModelSelection(
    val providerId: String,
    val modelId: String,
    val modelName: String,
    val reasoningEffort: String? = null,
)

@Serializable
data class Conversation(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val selection: ModelSelection? = null,
)

enum class MessageRole {
    USER,
    ASSISTANT,
    TOOL,
}

enum class MessageStatus {
    COMPLETE,
    STREAMING,
    STOPPED,
    ERROR,
}

@Serializable
data class Attachment(
    val uri: String,
    val mimeType: String,
    val fileName: String,
)

@Serializable
data class ToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String,
    val thoughtSignature: String? = null,
)

@Serializable
data class ChatMessage(
    val id: String,
    val conversationId: String,
    val role: MessageRole,
    val content: String,
    val reasoning: String = "",
    val reasoningSignature: String? = null,
    val createdAt: Long,
    val status: MessageStatus = MessageStatus.COMPLETE,
    val attachments: List<Attachment> = emptyList(),
    val toolCalls: List<ToolCall> = emptyList(),
    val toolCallId: String? = null,
    val toolName: String? = null,
    val error: String? = null,
)

@Serializable
data class CustomModel(
    val providerId: String,
    val modelId: String,
    val displayName: String,
    val supportsImages: Boolean = false,
    val supportsVideo: Boolean = false,
    val reasoning: Boolean = false,
    val toolCall: Boolean = true,
)

enum class WebProvider(val displayName: String) {
    EXA("Exa"),
    FIRECRAWL("Firecrawl"),
    TINYFISH("TinyFish"),
}

@Serializable
data class WebToolsSettings(
    val enabled: Boolean = false,
    val searchProvider: WebProvider? = null,
    val fetchProvider: WebProvider? = null,
)

data class ConfiguredWebProviders(
    val configured: Set<WebProvider> = emptySet(),
    val settings: WebToolsSettings = WebToolsSettings(),
)

sealed interface LlmEvent {
    data class Text(val value: String) : LlmEvent
    data class Reasoning(val value: String) : LlmEvent
    data class ReasoningSignature(val value: String) : LlmEvent
    data class ToolCallCompleted(val call: com.example.stonechat_ai.domain.model.ToolCall) : LlmEvent
}
