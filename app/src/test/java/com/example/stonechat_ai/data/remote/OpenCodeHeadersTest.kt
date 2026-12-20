package com.example.stonechat_ai.data.remote

import com.example.stonechat_ai.domain.model.ChatMessage
import com.example.stonechat_ai.domain.model.LlmEvent
import com.example.stonechat_ai.domain.model.MessageRole
import com.example.stonechat_ai.domain.model.ModelSelection
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.domain.model.ProviderProtocol
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenCodeHeadersTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `open code provider requests include stable session header`() = runTest {
        var capturedSession: String? = null
        var capturedAuthorization: String? = null
        val engine = MockEngine { request ->
            capturedSession = request.headers["x-opencode-session"]
            capturedAuthorization = request.headers[HttpHeaders.Authorization]
            respond(
                content = "data: {\"choices\":[{\"delta\":{\"content\":\"ok\"},\"finish_reason\":\"stop\"}]}\n\ndata: [DONE]\n\n",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.EventStream.toString()),
            )
        }
        val adapter = OpenAiChatAdapter(SseClient(HttpClient(engine), json), AttachmentEncoder())

        val events = adapter.stream(
            request(
                providerId = "opencode-go",
                apiUrl = "https://opencode.ai/inference/go/openai/v1",
                conversationId = "conversation-1",
            ),
        ).toList()

        assertEquals("ok", events.filterIsInstance<LlmEvent.Text>().joinToString("") { it.value })
        assertEquals("conversation-1", capturedSession)
        assertEquals("Bearer test-key", capturedAuthorization)
    }

    @Test
    fun `non open code provider omits session header`() = runTest {
        var capturedSession: String? = null
        val engine = MockEngine { request ->
            capturedSession = request.headers["x-opencode-session"]
            respond(
                content = "data: [DONE]\n\n",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.EventStream.toString()),
            )
        }
        val adapter = OpenAiChatAdapter(SseClient(HttpClient(engine), json), AttachmentEncoder())

        adapter.stream(
            request(
                providerId = "openai",
                apiUrl = "https://api.openai.com/v1",
                conversationId = "conversation-1",
            ),
        ).toList()

        assertNull(capturedSession)
    }

    @Test
    fun `open code host detection covers custom provider ids`() {
        val request = request(
            providerId = "custom",
            apiUrl = "https://opencode.ai/inference/openai/v1",
            conversationId = "conversation-2",
        )

        assertEquals("conversation-2", request.apiHeaders(emptyMap())["x-opencode-session"])
        assertEquals(emptyMap<String, String>(), request(
            providerId = "custom",
            apiUrl = "https://api.example.com/v1",
            conversationId = "conversation-2",
        ).apiHeaders(emptyMap()))
    }

    private fun request(providerId: String, apiUrl: String, conversationId: String) = LlmRequest(
        provider = ProviderInfo(
            id = providerId,
            name = providerId,
            apiUrl = apiUrl,
            protocol = ProviderProtocol.OPENAI,
        ),
        apiKey = "test-key",
        selection = ModelSelection(
            providerId = providerId,
            modelId = "test-model",
            modelName = "Test Model",
        ),
        messages = listOf(
            ChatMessage(
                id = "message-1",
                conversationId = conversationId,
                role = MessageRole.USER,
                content = "Hello",
                createdAt = 0L,
            ),
        ),
        searchEnabled = false,
        fetchEnabled = false,
        conversationId = conversationId,
    )
}
