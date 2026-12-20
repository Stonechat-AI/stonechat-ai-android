package com.example.stonechat_ai.data.repository

import android.net.Uri
import com.example.stonechat_ai.data.local.AttachmentStore
import com.example.stonechat_ai.data.local.ChatDao
import com.example.stonechat_ai.data.local.ConversationEntity
import com.example.stonechat_ai.data.local.MessageEntity
import com.example.stonechat_ai.domain.model.Attachment
import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.Conversation
import com.example.stonechat_ai.domain.model.MessageRole
import com.example.stonechat_ai.domain.model.MessageStatus
import com.example.stonechat_ai.domain.model.ModelSelection
import com.example.stonechat_ai.domain.model.ToolCall
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Singleton
class ConversationRepository @Inject constructor(
    private val dao: ChatDao,
    private val attachmentStore: AttachmentStore,
    private val json: Json,
) {
    val conversations: Flow<List<Conversation>> = dao.observeConversations().map { entities ->
        entities.map { it.toDomain() }
    }

    fun observeConversation(id: String): Flow<Conversation?> = dao.observeConversation(id).map { it?.toDomain() }

    fun observeMessages(id: String): Flow<List<ChatMessage>> = dao.observeMessages(id).map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun messages(id: String): List<ChatMessage> = dao.messages(id).map { it.toDomain() }

    suspend fun createUserMessage(
        conversationId: String?,
        text: String,
        attachments: List<Attachment>,
        selection: ModelSelection,
    ): String {
        val now = System.currentTimeMillis()
        val id = conversationId ?: UUID.randomUUID().toString()
        if (conversationId == null) {
            dao.upsertConversation(
                ConversationEntity(
                    id = id,
                    title = text.trim().lineSequence().firstOrNull().orEmpty().take(56).ifBlank { "Media conversation" },
                    createdAt = now,
                    updatedAt = now,
                    providerId = selection.providerId,
                    modelId = selection.modelId,
                    modelName = selection.modelName,
                    reasoningEffort = selection.reasoningEffort,
                ),
            )
        }
        dao.upsertMessage(
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = id,
                role = MessageRole.USER.name,
                content = text.trim(),
                reasoning = "",
                reasoningSignature = null,
                createdAt = now,
                status = MessageStatus.COMPLETE.name,
                attachmentsJson = json.encodeToString(ListSerializer(Attachment.serializer()), attachments),
                toolCallsJson = "[]",
                toolCallId = null,
                toolName = null,
                error = null,
            ),
        )
        dao.updateConversationTitle(
            id,
            conversationId?.let { dao.conversation(id)?.title } ?: text.trim().lineSequence().firstOrNull().orEmpty().take(56).ifBlank { "Media conversation" },
            now,
        )
        return id
    }

    suspend fun importAttachments(uris: List<Uri>): List<Attachment> = uris.map { attachmentStore.import(it) }

    suspend fun addAssistant(conversationId: String): ChatMessage {
        val message = ChatMessage(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = MessageRole.ASSISTANT,
            content = "",
            createdAt = System.currentTimeMillis(),
            status = MessageStatus.STREAMING,
        )
        dao.upsertMessage(message.toEntity())
        return message
    }

    suspend fun addToolResult(conversationId: String, call: ToolCall, result: String) {
        dao.upsertMessage(
            ChatMessage(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                role = MessageRole.TOOL,
                content = result,
                createdAt = System.currentTimeMillis(),
                toolCallId = call.id,
                toolName = call.name,
            ).toEntity(),
        )
    }

    suspend fun updateStream(message: ChatMessage) = dao.updateStreamingContent(
        message.id,
        message.content,
        message.reasoning,
        message.reasoningSignature,
    )

    suspend fun finishStream(message: ChatMessage, status: MessageStatus, error: String? = null) {
        dao.finishMessage(
            message.id,
            message.content,
            message.reasoning,
            message.reasoningSignature,
            json.encodeToString(ListSerializer(ToolCall.serializer()), message.toolCalls),
            status.name,
            error,
        )
        dao.updateConversationTitle(
            message.conversationId,
            dao.conversation(message.conversationId)?.title ?: "New conversation",
            System.currentTimeMillis(),
        )
    }

    suspend fun updateSelection(conversationId: String, selection: ModelSelection) {
        dao.updateConversationSelection(
            conversationId,
            selection.providerId,
            selection.modelId,
            selection.modelName,
            selection.reasoningEffort,
            System.currentTimeMillis(),
        )
    }

    suspend fun selection(conversationId: String): ModelSelection? = dao.conversation(conversationId)?.toDomain()?.selection

    suspend fun regenerate(messageId: String): String? {
        val target = dao.message(messageId) ?: return null
        dao.deleteMessagesAfter(target.conversationId, target.id)
        dao.deleteMessage(target.id)
        return target.conversationId
    }

    suspend fun editUserMessage(messageId: String, text: String): String? {
        val target = dao.message(messageId) ?: return null
        require(target.role == MessageRole.USER.name) { "Only user messages can be edited" }
        val isFirstMessage = dao.countMessagesBefore(target.conversationId, target.id) == 0
        dao.deleteMessagesAfter(target.conversationId, target.id)
        dao.upsertMessage(target.copy(content = text.trim()))
        if (isFirstMessage) {
            dao.updateConversationTitle(
                target.conversationId,
                text.trim().lineSequence().firstOrNull().orEmpty().take(56).ifBlank { "Media conversation" },
                System.currentTimeMillis(),
            )
        }
        return target.conversationId
    }

    suspend fun deleteConversation(id: String) = dao.deleteConversation(id)

    suspend fun markStopped(id: String) = dao.stopStreamingMessages(id)

    suspend fun recoverInterruptedStreams() = dao.stopAllStreamingMessages()

    private fun ConversationEntity.toDomain() = Conversation(
        id = id,
        title = title,
        createdAt = createdAt,
        updatedAt = updatedAt,
        selection = if (providerId != null && modelId != null) ModelSelection(
            providerId = providerId,
            modelId = modelId,
            modelName = modelName ?: modelId,
            reasoningEffort = reasoningEffort,
        ) else null,
    )

    private fun MessageEntity.toDomain() = ChatMessage(
        id = id,
        conversationId = conversationId,
        role = MessageRole.valueOf(role),
        content = content,
        reasoning = reasoning,
        reasoningSignature = reasoningSignature,
        createdAt = createdAt,
        status = MessageStatus.valueOf(status),
        attachments = runCatching {
            json.decodeFromString(ListSerializer(Attachment.serializer()), attachmentsJson)
        }.getOrDefault(emptyList()),
        toolCalls = runCatching {
            json.decodeFromString(ListSerializer(ToolCall.serializer()), toolCallsJson)
        }.getOrDefault(emptyList()),
        toolCallId = toolCallId,
        toolName = toolName,
        error = error,
    )

    private fun ChatMessage.toEntity() = MessageEntity(
        id = id,
        conversationId = conversationId,
        role = role.name,
        content = content,
        reasoning = reasoning,
        reasoningSignature = reasoningSignature,
        createdAt = createdAt,
        status = status.name,
        attachmentsJson = json.encodeToString(ListSerializer(Attachment.serializer()), attachments),
        toolCallsJson = json.encodeToString(ListSerializer(ToolCall.serializer()), toolCalls),
        toolCallId = toolCallId,
        toolName = toolName,
        error = error,
    )
}
