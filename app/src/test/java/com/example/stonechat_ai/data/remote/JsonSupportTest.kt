package com.example.stonechat_ai.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.serialization.json.JsonPrimitive

class JsonSupportTest {
    @Test
    fun `endpoint joins paths without duplicate slashes`() {
        assertEquals("https://example.com/v1/chat", endpoint("https://example.com/", "/v1/chat"))
    }

    @Test
    fun `json object omits absent optional values`() {
        val value = jsonObject("present" to "yes".json(), "missing" to null)

        assertEquals(JsonPrimitive("yes"), value["present"])
        assertNull(value["missing"])
    }

    @Test
    fun `tools include only configured capabilities`() {
        val tools = toolDefinitions(search = true, fetch = false)
        val definition = tools.single() as kotlinx.serialization.json.JsonObject

        assertEquals("web_search", definition.string("name"))
        assertNotNull(definition.obj("parameters")?.obj("properties")?.obj("query"))
    }

    @Test
    fun `provider tool wrappers preserve protocol schema`() {
        val openAi = openAiTools(true, true)
        val anthropic = anthropicTools(true, true)

        assertEquals(2, openAi.size)
        assertEquals(2, anthropic.size)
        assertNotNull((anthropic[0] as kotlinx.serialization.json.JsonObject).obj("input_schema"))
    }

    @Test
    fun `system prompt only advertises enabled web tools`() {
        val disabled = systemPrompt(searchEnabled = false, fetchEnabled = false)
        val enabled = systemPrompt(searchEnabled = true, fetchEnabled = false)

        assertFalse("web_search" in disabled)
        assertFalse("fetch_url" in disabled)
        assertTrue(disabled.contains("No web tools are available"))
        assertTrue(enabled.contains("web_search"))
        assertFalse(enabled.contains("fetch_url"))
    }
}
