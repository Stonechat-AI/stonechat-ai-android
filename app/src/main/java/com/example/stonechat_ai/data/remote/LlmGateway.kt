package com.example.stonechat_ai.data.remote

import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.LlmEvent
import com.example.stonechat_ai.domain.model.ModelSelection
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.domain.model.ProviderProtocol
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

data class LlmRequest(
    val provider: ProviderInfo,
    val apiKey: String,
    val selection: ModelSelection,
    val messages: List<ChatMessage>,
    val searchEnabled: Boolean,
    val fetchEnabled: Boolean,
    val conversationId: String,
)

interface LlmProtocolAdapter {
    fun stream(request: LlmRequest): Flow<LlmEvent>
}

@Singleton
class LlmGateway @Inject constructor(
    private val openAi: OpenAiChatAdapter,
    private val anthropic: AnthropicChatAdapter,
    private val gemini: GeminiChatAdapter,
) {
    fun stream(request: LlmRequest): Flow<LlmEvent> = when (request.provider.protocol) {
        ProviderProtocol.OPENAI -> openAi.stream(request)
        ProviderProtocol.ANTHROPIC -> anthropic.stream(request)
        ProviderProtocol.GEMINI -> gemini.stream(request)
    }
}
