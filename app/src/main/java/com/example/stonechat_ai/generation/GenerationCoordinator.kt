package com.example.stonechat_ai.generation

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.stonechat_ai.data.remote.LlmGateway
import com.example.stonechat_ai.data.remote.LlmRequest
import com.example.stonechat_ai.data.remote.WebToolClient
import com.example.stonechat_ai.data.repository.ConversationRepository
import com.example.stonechat_ai.data.repository.ProviderRepository
import com.example.stonechat_ai.data.repository.WebProviderRepository
import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.LlmEvent
import com.example.stonechat_ai.domain.model.MessageRole
import com.example.stonechat_ai.domain.model.MessageStatus
import com.example.stonechat_ai.domain.model.ModelSelection
import com.example.stonechat_ai.service.ChatGenerationService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class GenerationCoordinator @Inject constructor(
    private val conversations: ConversationRepository,
    private val providers: ProviderRepository,
    private val webProviders: WebProviderRepository,
    private val gateway: LlmGateway,
    private val webTools: WebToolClient,
    private val scope: CoroutineScope,
    @ApplicationContext private val context: Context,
) {
    private val jobs = ConcurrentHashMap<String, Job>()
    private val _activeConversationIds = MutableStateFlow<Set<String>>(emptySet())
    val activeConversationIds: StateFlow<Set<String>> = _activeConversationIds.asStateFlow()
    private val stateMutex = Mutex()

    fun isGenerating(conversationId: String): Boolean = jobs.containsKey(conversationId)

    fun start(conversationId: String) {
        if (jobs.containsKey(conversationId)) return
        val job = scope.launch {
            try {
                runGeneration(conversationId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                val assistant = conversations.addAssistant(conversationId)
                conversations.finishStream(
                    assistant,
                    MessageStatus.ERROR,
                    error.message ?: "Could not generate a response",
                )
            }
        }
        jobs[conversationId] = job
        _activeConversationIds.value = jobs.keys.toSet()
        job.invokeOnCompletion {
            jobs.remove(conversationId, job)
            _activeConversationIds.value = jobs.keys.toSet()
        }
        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ChatGenerationService::class.java),
            )
        } catch (error: RuntimeException) {
            android.util.Log.w("GenerationCoordinator", "Could not start background notification", error)
        }
    }

    fun stop(conversationId: String) {
        jobs[conversationId]?.cancel()
        scope.launch { conversations.markStopped(conversationId) }
    }

    fun stopAll() = jobs.keys.toList().forEach(::stop)

    private suspend fun runGeneration(conversationId: String) {
        val selection = conversations.selection(conversationId) ?: return
        val provider = providers.provider(selection.providerId)
            ?: error("The selected provider is no longer connected")
        val model = provider.models.firstOrNull { it.id == selection.modelId }
        val apiKey = providers.apiKey(provider.id)
        repeat(MAX_TOOL_ROUNDS + 1) { round ->
            val history = conversations.messages(conversationId).filter {
                it.status == MessageStatus.COMPLETE || it.status == MessageStatus.STOPPED
            }
            var assistant = conversations.addAssistant(conversationId)
            var lastWrite = 0L
            try {
                val web = webProviders.current()
                val allowTools = model?.toolCall != false
                gateway.stream(
                    LlmRequest(
                        provider = provider,
                        apiKey = apiKey,
                        selection = selection,
                        messages = history,
                        searchEnabled = allowTools && web.settings.enabled && web.settings.searchProvider != null,
                        fetchEnabled = allowTools && web.settings.enabled && web.settings.fetchProvider != null,
                        conversationId = conversationId,
                    ),
                ).collect { event ->
                    assistant = when (event) {
                        is LlmEvent.Text -> assistant.copy(content = assistant.content + event.value)
                        is LlmEvent.Reasoning -> assistant.copy(reasoning = assistant.reasoning + event.value)
                        is LlmEvent.ReasoningSignature -> assistant.copy(reasoningSignature = event.value)
                        is LlmEvent.ToolCallCompleted -> assistant.copy(toolCalls = assistant.toolCalls + event.call)
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastWrite >= STREAM_PERSIST_INTERVAL_MS) {
                        conversations.updateStream(assistant)
                        lastWrite = now
                    }
                }
            } catch (cancelled: CancellationException) {
                conversations.finishStream(assistant, MessageStatus.STOPPED)
                throw cancelled
            } catch (error: Throwable) {
                conversations.finishStream(
                    assistant,
                    MessageStatus.ERROR,
                    error.message ?: "Could not generate a response",
                )
                return
            }

            if (assistant.toolCalls.isEmpty() || round == MAX_TOOL_ROUNDS) {
                conversations.finishStream(assistant, MessageStatus.COMPLETE)
                return
            }
            conversations.finishStream(assistant, MessageStatus.COMPLETE)
            assistant.toolCalls.forEach { call ->
                val result = webTools.execute(call)
                conversations.addToolResult(conversationId, call, result)
            }
        }
    }

    private companion object {
        const val MAX_TOOL_ROUNDS = 5
        const val STREAM_PERSIST_INTERVAL_MS = 80L
    }
}
