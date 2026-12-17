package com.example.stonechat_ai.ui.chat

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.stonechat_ai.data.repository.ConversationRepository
import com.example.stonechat_ai.data.repository.ProviderRepository
import com.example.stonechat_ai.domain.model.Attachment
import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.Conversation
import com.example.stonechat_ai.domain.model.CustomModel
import com.example.stonechat_ai.domain.model.ModelSelection
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.generation.GenerationCoordinator
import com.example.stonechat_ai.ui.common.stateInViewModel
import com.example.stonechat_ai.ui.navigation.ChatDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class ChatUiState(
    val conversationId: String? = null,
    val title: String = "New chat",
    val messages: List<ChatMessage> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val providers: List<ProviderInfo> = emptyList(),
    val selection: ModelSelection? = null,
    val generating: Boolean = false,
    val input: String = "",
    val attachments: List<Attachment> = emptyList(),
    val importingAttachments: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
)

private data class CurrentChat(
    val conversation: Conversation?,
    val messages: List<ChatMessage>,
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val conversations: ConversationRepository,
    private val providers: ProviderRepository,
    private val generation: GenerationCoordinator,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<ChatDestination>()
    private val conversationId = MutableStateFlow(route.conversationId)
    private val input = MutableStateFlow("")
    private val attachments = MutableStateFlow<List<Attachment>>(emptyList())
    private val importing = MutableStateFlow(false)
    private val busy = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)
    private val navigationEvents = Channel<String>(Channel.BUFFERED)
    val navigationEvent = navigationEvents.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val currentChat = conversationId.flatMapLatest { id ->
        if (id == null) flowOf(CurrentChat(null, emptyList()))
        else combine(
            conversations.observeConversation(id),
            conversations.observeMessages(id),
        ) { conversation, messages -> CurrentChat(conversation, messages) }
    }

    val state: StateFlow<ChatUiState> = combine(
        currentChat,
        conversations.conversations,
        providers.configuredProviders,
        providers.selection,
        conversationId,
        generation.activeConversationIds,
        input,
        attachments,
        importing,
        busy,
        error,
    ) { values ->
        val current = values[0] as CurrentChat
        @Suppress("UNCHECKED_CAST")
        val activeId = values[4] as String?
        @Suppress("UNCHECKED_CAST")
        val activeIds = values[5] as Set<String>
        @Suppress("UNCHECKED_CAST")
        ChatUiState(
            conversationId = activeId,
            title = current.conversation?.title ?: "New chat",
            messages = current.messages,
            conversations = values[1] as List<Conversation>,
            providers = values[2] as List<ProviderInfo>,
            selection = current.conversation?.selection ?: values[3] as ModelSelection?,
            generating = activeId != null && activeId in activeIds,
            input = values[6] as String,
            attachments = values[7] as List<Attachment>,
            importingAttachments = values[8] as Boolean,
            busy = values[9] as Boolean,
            error = values[10] as String?,
        )
    }.stateInViewModel(ChatUiState(), this)

    fun updateInput(value: String) { input.value = value }

    fun addAttachments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            importing.value = true
            runCatching { conversations.importAttachments(uris) }
                .onSuccess { attachments.value += it }
                .onFailure { error.value = it.message }
            importing.value = false
        }
    }

    fun removeAttachment(attachment: Attachment) {
        attachments.value = attachments.value - attachment
    }

    fun selectModel(selection: ModelSelection) {
        viewModelScope.launch {
            providers.select(selection)
            conversationId.value?.let { conversations.updateSelection(it, selection) }
        }
    }

    fun addCustomModel(model: CustomModel) {
        viewModelScope.launch {
            runCatching { providers.addCustomModel(model) }
                .onFailure { error.value = it.message }
        }
    }

    fun send() {
        val selection = state.value.selection
        if (selection == null) {
            error.value = "Connect a provider and choose a model first"
            return
        }
        if (input.value.isBlank() && attachments.value.isEmpty()) return
        if (busy.value || importing.value || state.value.generating) return
        viewModelScope.launch {
            busy.value = true
            runCatching {
                conversations.createUserMessage(
                    conversationId = conversationId.value,
                    text = input.value,
                    attachments = attachments.value,
                    selection = selection,
                )
            }.onSuccess { id ->
                input.value = ""
                attachments.value = emptyList()
                generation.start(id)
                if (conversationId.value == null) navigationEvents.send(id)
            }.onFailure { error.value = it.message ?: "Could not send message" }
            busy.value = false
        }
    }

    fun stop() {
        conversationId.value?.let(generation::stop)
    }

    fun regenerate(messageId: String) {
        if (state.value.generating) return
        viewModelScope.launch {
            runCatching { conversations.regenerate(messageId) }
                .onSuccess { it?.let(generation::start) }
                .onFailure { error.value = it.message }
        }
    }

    fun editMessage(messageId: String, text: String) {
        viewModelScope.launch {
            runCatching { conversations.editUserMessage(messageId, text) }
                .onSuccess { it?.let(generation::start) }
                .onFailure { error.value = it.message }
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            generation.stop(id)
            conversations.deleteConversation(id)
            if (conversationId.value == id) navigationEvents.send(NEW_CONVERSATION)
        }
    }

    fun errorShown() { error.value = null }

    companion object {
        const val NEW_CONVERSATION = "new"
    }
}
