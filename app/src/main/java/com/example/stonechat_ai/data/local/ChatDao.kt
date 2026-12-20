package com.example.stonechat_ai.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    fun observeConversation(id: String): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun conversation(id: String): ConversationEntity?

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC, rowid ASC")
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC, rowid ASC")
    suspend fun messages(conversationId: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE id = :id")
    suspend fun message(id: String): MessageEntity?

    @Upsert
    suspend fun upsertConversation(conversation: ConversationEntity)

    @Upsert
    suspend fun upsertMessage(message: MessageEntity)

    @Query("UPDATE messages SET content = :content, reasoning = :reasoning, reasoningSignature = :signature WHERE id = :id")
    suspend fun updateStreamingContent(id: String, content: String, reasoning: String, signature: String?)

    @Query("UPDATE messages SET content = :content, reasoning = :reasoning, reasoningSignature = :signature, toolCallsJson = :toolCallsJson, status = :status, error = :error WHERE id = :id")
    suspend fun finishMessage(
        id: String,
        content: String,
        reasoning: String,
        signature: String?,
        toolCallsJson: String,
        status: String,
        error: String?,
    )

    @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateConversationTitle(id: String, title: String, updatedAt: Long)

    @Query("UPDATE conversations SET providerId = :providerId, modelId = :modelId, modelName = :modelName, reasoningEffort = :reasoningEffort, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateConversationSelection(
        id: String,
        providerId: String,
        modelId: String,
        modelName: String,
        reasoningEffort: String?,
        updatedAt: Long,
    )

    @Query("DELETE FROM messages WHERE conversationId = :conversationId AND rowid > (SELECT rowid FROM messages WHERE id = :keepId)")
    suspend fun deleteMessagesAfter(conversationId: String, keepId: String)

    @Query("SELECT COUNT(*) FROM messages WHERE conversationId = :conversationId AND rowid < (SELECT rowid FROM messages WHERE id = :messageId)")
    suspend fun countMessagesBefore(conversationId: String, messageId: String): Int

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteMessage(id: String)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: String)

    @Query("UPDATE messages SET status = 'STOPPED' WHERE conversationId = :conversationId AND status = 'STREAMING'")
    suspend fun stopStreamingMessages(conversationId: String)

    @Query(
        "UPDATE messages SET status = 'STOPPED', " +
            "error = CASE WHEN content = '' AND reasoning = '' " +
            "THEN 'Response was interrupted before any content was received.' ELSE error END " +
            "WHERE status = 'STREAMING'",
    )
    suspend fun stopAllStreamingMessages()

    @Query("SELECT * FROM configured_providers ORDER BY name COLLATE NOCASE")
    fun observeConfiguredProviders(): Flow<List<ConfiguredProviderEntity>>

    @Query("SELECT * FROM configured_providers WHERE id = :id")
    suspend fun configuredProvider(id: String): ConfiguredProviderEntity?

    @Upsert
    suspend fun upsertConfiguredProvider(provider: ConfiguredProviderEntity)

    @Query("DELETE FROM configured_providers WHERE id = :id")
    suspend fun deleteConfiguredProvider(id: String)

    @Query("SELECT * FROM custom_models ORDER BY displayName COLLATE NOCASE")
    fun observeCustomModels(): Flow<List<CustomModelEntity>>

    @Query("SELECT * FROM custom_models WHERE providerId = :providerId")
    suspend fun customModels(providerId: String): List<CustomModelEntity>

    @Upsert
    suspend fun upsertCustomModel(model: CustomModelEntity)

    @Query("DELETE FROM custom_models WHERE providerId = :providerId AND modelId = :modelId")
    suspend fun deleteCustomModel(providerId: String, modelId: String)
}
