package com.example.stonechat_ai.data.repository

import com.example.stonechat_ai.data.catalog.ModelsDevCatalog
import com.example.stonechat_ai.data.local.ChatDao
import com.example.stonechat_ai.data.local.ConfiguredProviderEntity
import com.example.stonechat_ai.data.local.CustomModelEntity
import com.example.stonechat_ai.data.local.SecureCredentialStore
import com.example.stonechat_ai.data.local.SettingsStore
import com.example.stonechat_ai.domain.model.CustomModel
import com.example.stonechat_ai.domain.model.ModelInfo
import com.example.stonechat_ai.domain.model.ModelSelection
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.domain.model.ProviderProtocol
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Singleton
class ProviderRepository @Inject constructor(
    private val dao: ChatDao,
    private val catalog: ModelsDevCatalog,
    private val credentials: SecureCredentialStore,
    private val settings: SettingsStore,
    private val json: Json,
) {
    val configuredProviders: Flow<List<ProviderInfo>> = combine(
        dao.observeConfiguredProviders(),
        dao.observeCustomModels(),
    ) { providers, customModels ->
        providers.map { entity ->
            val custom = customModels.filter { it.providerId == entity.id }.map { it.toModelInfo() }
            entity.toProviderInfo().let { provider ->
                provider.copy(models = provider.models.mergeCustom(custom))
            }
        }
    }

    val selection: Flow<ModelSelection?> = settings.selectedModel

    suspend fun catalog(forceRefresh: Boolean = false): Result<List<ProviderInfo>> = catalog.providers(forceRefresh)

    suspend fun connect(provider: ProviderInfo, apiKey: String) {
        require(provider.supported) { "${provider.name} does not support direct API-key connections" }
        credentials.put(credentialId(provider.id), apiKey)
        try {
            dao.upsertConfiguredProvider(
                ConfiguredProviderEntity(
                    id = provider.id,
                    name = provider.name,
                    apiUrl = provider.apiUrl,
                    protocol = provider.protocol.name,
                    documentationUrl = provider.documentationUrl,
                    modelsJson = json.encodeToString(ListSerializer(ModelInfo.serializer()), provider.models),
                    connectedAt = System.currentTimeMillis(),
                ),
            )
        } catch (error: Throwable) {
            credentials.remove(credentialId(provider.id))
            throw error
        }
    }

    suspend fun disconnect(providerId: String) {
        dao.deleteConfiguredProvider(providerId)
        credentials.remove(credentialId(providerId))
        if (settings.selectedModel.first()?.providerId == providerId) settings.selectModel(null)
    }

    suspend fun apiKey(providerId: String): String = credentials.get(credentialId(providerId))
        ?: error("Connect ${providerId} in Settings before sending a message")

    suspend fun provider(providerId: String): ProviderInfo? = configuredProviderSnapshot(providerId)

    suspend fun configuredProviderSnapshot(providerId: String): ProviderInfo? {
        val entity = dao.configuredProvider(providerId) ?: return null
        val custom = dao.customModels(providerId).map { it.toModelInfo() }
        return entity.toProviderInfo().let { it.copy(models = it.models.mergeCustom(custom)) }
    }

    suspend fun select(selection: ModelSelection) = settings.selectModel(selection)

    suspend fun addCustomModel(model: CustomModel) {
        require(model.modelId.isNotBlank()) { "Model ID cannot be blank" }
        dao.upsertCustomModel(
            CustomModelEntity(
                providerId = model.providerId,
                modelId = model.modelId.trim(),
                displayName = model.displayName.trim().ifBlank { model.modelId.trim() },
                supportsImages = model.supportsImages,
                supportsVideo = model.supportsVideo,
                reasoning = model.reasoning,
                toolCall = model.toolCall,
            ),
        )
    }

    suspend fun removeCustomModel(providerId: String, modelId: String) = dao.deleteCustomModel(providerId, modelId)

    private fun ConfiguredProviderEntity.toProviderInfo() = ProviderInfo(
        id = id,
        name = name,
        apiUrl = apiUrl,
        protocol = ProviderProtocol.valueOf(protocol),
        documentationUrl = documentationUrl,
        models = runCatching {
            json.decodeFromString(ListSerializer(ModelInfo.serializer()), modelsJson)
        }.getOrDefault(emptyList()),
        configured = true,
    )

    private fun List<ModelInfo>.mergeCustom(custom: List<ModelInfo>): List<ModelInfo> {
        if (custom.isEmpty()) return this
        val customIds = custom.mapTo(mutableSetOf()) { it.id }
        return filterNot { it.id in customIds } + custom
    }

    private fun CustomModelEntity.toModelInfo() = ModelInfo(
        id = modelId,
        name = displayName,
        attachment = supportsImages || supportsVideo,
        reasoning = reasoning,
        toolCall = toolCall,
        inputModalities = buildList {
            add("text")
            if (supportsImages) add("image")
            if (supportsVideo) add("video")
        },
        reasoningEfforts = if (reasoning) listOf("low", "medium", "high") else emptyList(),
        reasoningToggle = reasoning,
        custom = true,
    )

    companion object {
        fun credentialId(providerId: String) = "provider:$providerId"
    }
}
