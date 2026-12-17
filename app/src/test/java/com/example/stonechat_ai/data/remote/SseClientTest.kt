package com.example.stonechat_ai.data.remote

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
import org.junit.Assert.assertTrue
import org.junit.Test

class SseClientTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `streams JSON events and ignores comments and done marker`() = runTest {
        val engine = MockEngine {
            respond(
                content = ": keepalive\ndata: {\"text\":\"Hel\"}\n\ndata: {\"text\":\"lo\"}\n\ndata: [DONE]\n\n",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.EventStream.toString()),
            )
        }
        val client = SseClient(HttpClient(engine), json)

        val events = client.post("https://example.com/stream", jsonObject(), emptyMap()).toList()

        assertEquals(listOf("Hel", "lo"), events.map { it.string("text") })
    }

    @Test
    fun `joins multiline SSE data before parsing`() = runTest {
        val engine = MockEngine {
            respond(
                content = "data: {\"text\":\ndata: \"world\"}\n\n",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.EventStream.toString()),
            )
        }
        val client = SseClient(HttpClient(engine), json)

        val events = client.post("https://example.com/stream", jsonObject(), emptyMap()).toList()

        assertEquals("world", events.single().string("text"))
    }

    @Test
    fun `non successful responses expose status without requiring JSON`() = runTest {
        val engine = MockEngine {
            respond(content = "temporarily unavailable", status = HttpStatusCode.ServiceUnavailable)
        }
        val client = SseClient(HttpClient(engine), json)

        val result = runCatching {
            client.post("https://example.com/stream", jsonObject(), emptyMap()).collect { }
        }

        assertTrue(result.exceptionOrNull() is RemoteApiException)
        assertTrue(result.exceptionOrNull()?.message?.contains("503") == true)
    }
}
