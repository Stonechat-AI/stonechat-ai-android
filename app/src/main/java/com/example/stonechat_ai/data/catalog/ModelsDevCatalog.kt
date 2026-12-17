package com.example.stonechat_ai.data.catalog

import android.content.Context
import com.example.stonechat_ai.domain.model.ModelInfo
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.domain.model.ProviderProtocol
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromStream

@Serializable
data class ModelsDevProvider(
    val id: String,
    val name: String,
    val npm: String = "",
    val api: String? = null,
    val doc: String? = null,
    val models: Map<String, ModelsDevModel> = emptyMap(),
)

@Serializable
data class ModelsDevModel(
    val id: String,
    val name: String,
    val attachment: Boolean = false,
    val reasoning: Boolean = false,
    @SerialName("tool_call") val toolCall: Boolean = false,
    @SerialName("reasoning_options") val reasoningOptions: List<JsonObject> = emptyList(),
    val modalities: Modalities = Modalities(),
    val status: String? = null,
    val type: String? = null,
) {
    @Serializable
    data class Modalities(val input: List<String> = listOf("text"), val output: List<String> = listOf("text"))
}

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
class ModelsDevCatalog @Inject constructor(
    private val client: HttpClient,
    private val json: Json,
    @ApplicationContext context: Context,
) {
    private val cacheFile = File(context.filesDir, "models-dev-cache.json")
    private val mutex = Mutex()
    @Volatile private var memoryCache: Map<String, ProviderInfo>? = null

    suspend fun providers(forceRefresh: Boolean = false): Result<List<ProviderInfo>> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!forceRefresh) memoryCache?.let { return@withContext Result.success(it.sortedValues()) }
            runCatching {
                val response = client.get("https://models.dev/api.json")
                val catalog: Map<String, ModelsDevProvider> = response.body()
                cacheFile.writeText(json.encodeToString(catalog))
                catalog.toProviderInfo().also { memoryCache = it }.sortedValues()
            }.recoverCatching {
                val cached = readCache() ?: throw it
                cached.sortedValues()
            }
        }
    }

    suspend fun provider(id: String): ProviderInfo? = providers().getOrNull()?.firstOrNull { it.id == id }

    private fun readCache(): Map<String, ProviderInfo>? {
        memoryCache?.let { return it }
        if (!cacheFile.exists()) return null
        return runCatching {
            json.decodeFromStream<Map<String, ModelsDevProvider>>(cacheFile.inputStream()).toProviderInfo()
        }.getOrNull()?.also { memoryCache = it }
    }

    private fun Map<String, ModelsDevProvider>.toProviderInfo(): Map<String, ProviderInfo> = mapValues { (key, provider) ->
        val protocol = protocolFor(key, provider.npm)
        val apiUrl = provider.api ?: defaultApiUrls[key].orEmpty()
        ProviderInfo(
            id = key,
            name = provider.name,
            apiUrl = apiUrl,
            protocol = protocol ?: ProviderProtocol.OPENAI,
            documentationUrl = provider.doc,
            models = provider.models.values
                .filter { it.status != "deprecated" && (it.type == null || it.type == "chat") && "text" in it.modalities.output }
                .map { model ->
                    val options = model.reasoningOptions
                    ProviderModelParser.reasoningEfforts(options).let { efforts ->
                        ModelInfo(
                            id = model.id,
                            name = model.name,
                            attachment = model.attachment,
                            reasoning = model.reasoning,
                            toolCall = model.toolCall,
                            inputModalities = model.modalities.input,
                            reasoningEfforts = efforts,
                            reasoningToggle = ProviderModelParser.hasToggle(options),
                        )
                    }
                }
                .sortedBy { it.name.lowercase() },
            supported = protocol != null && apiUrl.isNotBlank(),
        )
    }

    private fun Map<String, ProviderInfo>.sortedValues() = values.sortedWith(
        compareByDescending<ProviderInfo> { it.supported }.thenBy { it.name.lowercase() },
    )

    private companion object {
        val defaultApiUrls = mapOf(
            "openai" to "https://api.openai.com/v1",
            "anthropic" to "https://api.anthropic.com",
            "google" to "https://generativelanguage.googleapis.com/v1beta",
            "groq" to "https://api.groq.com/openai/v1",
            "mistral" to "https://api.mistral.ai/v1",
            "xai" to "https://api.x.ai/v1",
            "github-models" to "https://models.github.ai/inference",
        )

        fun protocolFor(id: String, npm: String): ProviderProtocol? = when {
            id == "anthropic" || npm == "@ai-sdk/anthropic" -> ProviderProtocol.ANTHROPIC
            id == "google" || npm == "@ai-sdk/google" -> ProviderProtocol.GEMINI
            id in setOf("amazon-bedrock", "azure", "google-vertex", "google-vertex-anthropic", "github-copilot") -> null
            npm.contains("openai") || id in defaultApiUrls || npm.isNotBlank() -> ProviderProtocol.OPENAI
            else -> null
        }
    }
}

private object ProviderModelParser {
    fun reasoningEfforts(options: List<JsonObject>): List<String> = options.firstNotNullOfOrNull { option ->
        if ((option["type"] as? JsonPrimitive)?.contentOrNull != "effort") return@firstNotNullOfOrNull null
        (option["values"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    }.orEmpty()

    fun hasToggle(options: List<JsonObject>): Boolean = options.any {
        (it["type"] as? JsonPrimitive)?.contentOrNull == "toggle"
    }
}
