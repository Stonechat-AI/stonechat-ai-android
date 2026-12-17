package com.example.stonechat_ai.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val providerId: String?,
    val modelId: String?,
    val modelName: String?,
    val reasoningEffort: String?,
)

@Entity(tableName = "configured_providers")
data class ConfiguredProviderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val apiUrl: String,
    val protocol: String,
    val documentationUrl: String?,
    val modelsJson: String,
    val connectedAt: Long,
)

@Entity(
    tableName = "custom_models",
    primaryKeys = ["providerId", "modelId"],
    foreignKeys = [
        ForeignKey(
            entity = ConfiguredProviderEntity::class,
            parentColumns = ["id"],
            childColumns = ["providerId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("providerId")],
)
data class CustomModelEntity(
    val providerId: String,
    val modelId: String,
    val displayName: String,
    val supportsImages: Boolean,
    val supportsVideo: Boolean,
    val reasoning: Boolean,
    val toolCall: Boolean,
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["conversationId", "createdAt"])],
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val reasoning: String,
    val reasoningSignature: String?,
    val createdAt: Long,
    val status: String,
    val attachmentsJson: String,
    val toolCallsJson: String,
    val toolCallId: String?,
    val toolName: String?,
    val error: String?,
)
