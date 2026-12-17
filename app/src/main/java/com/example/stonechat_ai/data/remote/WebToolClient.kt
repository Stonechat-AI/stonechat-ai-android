package com.example.stonechat_ai.data.remote

import com.example.stonechat_ai.data.repository.WebProviderRepository
import com.example.stonechat_ai.domain.model.ToolCall
import com.example.stonechat_ai.domain.model.WebProvider
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.get
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Singleton
class WebToolClient @Inject constructor(
    private val client: HttpClient,
    private val repository: WebProviderRepository,
    private val json: Json,
) {
    suspend fun execute(call: ToolCall): String {
        val configuration = repository.current()
        require(configuration.settings.enabled) { "Web tools are disabled" }
        val arguments = runCatching { json.parseToJsonElement(call.argumentsJson) as? JsonObject }.getOrNull()
            ?: return "Invalid tool arguments"
        return try {
            when (call.name) {
                "web_search" -> {
                    val provider = requireNotNull(configuration.settings.searchProvider) { "Choose a search provider in Settings" }
                    val query = requireNotNull(arguments.string("query")) { "Missing search query" }
                    search(provider, query)
                }
                "fetch_url" -> {
                    val provider = requireNotNull(configuration.settings.fetchProvider) { "Choose a fetch provider in Settings" }
                    val url = requireNotNull(arguments.string("url")) { "Missing URL" }
                    require(url.startsWith("https://") || url.startsWith("http://")) { "Only HTTP(S) URLs can be fetched" }
                    fetch(provider, url)
                }
                else -> "Unknown tool: ${call.name}"
            }.take(MAX_TOOL_CHARACTERS)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            "Web tool error: ${error.message ?: "request failed"}"
        }
    }

    private suspend fun search(provider: WebProvider, query: String): String = when (provider) {
        WebProvider.EXA -> {
            val root = postJson(
                "https://api.exa.ai/search",
                jsonObject(
                    "query" to query.json(),
                    "type" to "auto".json(),
                    "numResults" to 5.json(),
                    "contents" to jsonObject("highlights" to true.json()),
                ),
                mapOf("x-api-key" to repository.apiKey(provider)),
            )
            formatResults(root.array("results"), contentKeys = listOf("text", "highlights"))
        }
        WebProvider.FIRECRAWL -> {
            val root = postJson(
                "https://api.firecrawl.dev/v2/search",
                jsonObject("query" to query.json(), "limit" to 5.json()),
                mapOf("Authorization" to "Bearer ${repository.apiKey(provider)}"),
            )
            formatResults(root.obj("data")?.array("web"), contentKeys = listOf("description", "markdown"))
        }
        WebProvider.TINYFISH -> {
            val response = client.get("https://api.search.tinyfish.ai") {
                parameter("query", query)
                header("X-API-Key", repository.apiKey(provider))
            }
            val root = responseJson(response.status.value, response.bodyAsText())
            formatResults(root.array("results"), contentKeys = listOf("snippet", "description"))
        }
    }.withSourcesHeader("Search results for \"$query\" via ${provider.displayName}")

    private suspend fun fetch(provider: WebProvider, url: String): String = when (provider) {
        WebProvider.EXA -> {
            val root = postJson(
                "https://api.exa.ai/contents",
                jsonObject(
                    "urls" to JsonArray(listOf(url.json())),
                    "text" to jsonObject("maxCharacters" to MAX_PAGE_CHARACTERS.json()),
                ),
                mapOf("x-api-key" to repository.apiKey(provider)),
            )
            formatResults(root.array("results"), contentKeys = listOf("text"))
        }
        WebProvider.FIRECRAWL -> {
            val root = postJson(
                "https://api.firecrawl.dev/v2/scrape",
                jsonObject(
                    "url" to url.json(),
                    "formats" to JsonArray(listOf("markdown".json())),
                    "onlyMainContent" to true.json(),
                ),
                mapOf("Authorization" to "Bearer ${repository.apiKey(provider)}"),
            )
            val data = root.obj("data") ?: root
            formatResults(JsonArray(listOf(data)), contentKeys = listOf("markdown", "html"))
        }
        WebProvider.TINYFISH -> {
            val root = postJson(
                "https://api.fetch.tinyfish.ai",
                jsonObject(
                    "urls" to JsonArray(listOf(url.json())),
                    "format" to "markdown".json(),
                ),
                mapOf("X-API-Key" to repository.apiKey(provider)),
            )
            val errors = root.array("errors")?.takeIf { it.isNotEmpty() }?.let(::JsonArray)
            val results = formatResults(root.array("results"), contentKeys = listOf("text", "description"))
            if (errors != null) results + "\nFetch errors: " + errors.toString().take(1000) else results
        }
    }.withSourcesHeader("Fetched $url via ${provider.displayName}")

    private suspend fun postJson(url: String, body: JsonObject, headers: Map<String, String>): JsonObject {
        val response = client.post(url) {
            contentType(ContentType.Application.Json)
            headers.forEach { (key, value) -> header(key, value) }
            setBody(body.toString())
        }
        return responseJson(response.status.value, response.bodyAsText())
    }

    private fun responseJson(status: Int, body: String): JsonObject {
        if (status !in 200..299) throw RemoteApiException(SseClient.apiError(status, body))
        return json.parseToJsonElement(body) as? JsonObject ?: throw RemoteApiException("Web provider returned an invalid response")
    }

    private fun formatResults(results: JsonArray?, contentKeys: List<String>): String {
        if (results == null || results.isEmpty()) return "No readable results returned."
        return results.mapIndexedNotNull { index, element ->
            val result = element as? JsonObject ?: return@mapIndexedNotNull null
            val title = result.string("title") ?: result.string("site_name") ?: "Result ${index + 1}"
            val url = result.string("url") ?: result.string("final_url").orEmpty()
            val content = contentKeys.firstNotNullOfOrNull { key ->
                when (val value = result[key]) {
                    is JsonPrimitive -> value.content
                    is JsonArray -> value.joinToString("\n") { (it as? JsonPrimitive)?.content ?: it.toString() }
                    else -> null
                }?.takeIf { it.isNotBlank() }
            }.orEmpty()
            "## $title\n$url\n\n$content".trim()
        }.joinToString("\n\n---\n\n")
    }

    private fun String.withSourcesHeader(header: String) = "# $header\n\n$this"

    private companion object {
        const val MAX_PAGE_CHARACTERS = 12_000
        const val MAX_TOOL_CHARACTERS = 20_000
    }
}
