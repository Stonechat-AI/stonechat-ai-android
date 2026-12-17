package com.example.stonechat_ai.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readLine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

class RemoteApiException(message: String) : Exception(message)

class SseClient @javax.inject.Inject constructor(
    private val client: HttpClient,
    private val json: Json,
) {
    fun post(
        url: String,
        body: JsonObject,
        headers: Map<String, String>,
    ): Flow<JsonObject> = flow {
        client.preparePost(url) {
            contentType(ContentType.Application.Json)
            accept(ContentType.Text.EventStream)
            headers.forEach { (key, value) -> header(key, value) }
            header(HttpHeaders.CacheControl, "no-cache")
            setBody(body.toString())
        }.execute { response ->
            if (!response.status.isSuccess()) {
                throw RemoteApiException(apiError(response.status.value, response.bodyAsText()))
            }
            val channel = response.bodyAsChannel()
            val data = StringBuilder()
            suspend fun emitEvent() {
                if (data.isBlank()) return
                val payload = data.toString()
                data.clear()
                if (payload.trim() == "[DONE]") return
                val event = runCatching { json.parseToJsonElement(payload) as? JsonObject }.getOrNull()
                if (event != null) emit(event)
            }
            while (!channel.isClosedForRead) {
                val line = channel.readLine() ?: break
                when {
                    line.isEmpty() -> emitEvent()
                    line.startsWith("data:") -> {
                        if (data.isNotEmpty()) data.append('\n')
                        data.append(line.removePrefix("data:").trimStart())
                    }
                }
            }
            emitEvent()
        }
    }

    companion object {
        fun apiError(status: Int, rawBody: String): String {
            val detail = runCatching {
                val root = Json.parseToJsonElement(rawBody) as? JsonObject
                val error = root?.get("error")
                (error as? JsonObject)?.string("message")
                    ?: (error as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
                    ?: root?.string("message") ?: root?.string("error")
            }.getOrNull()
            return buildString {
                append("Request failed")
                append(" (HTTP ")
                append(status)
                append(')')
                if (!detail.isNullOrBlank()) {
                    append(": ")
                    append(detail.take(800))
                }
            }
        }
    }
}
