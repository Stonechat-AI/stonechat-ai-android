package com.example.stonechat_ai.data.remote

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

fun jsonObject(vararg values: Pair<String, JsonElement?>): JsonObject = JsonObject(
    values.mapNotNull { (key, value) -> value?.let { key to it } }.toMap(),
)

fun jsonArray(values: Iterable<JsonElement>): JsonArray = JsonArray(values.toList())

fun String.json() = JsonPrimitive(this)
fun Boolean.json() = JsonPrimitive(this)
fun Number.json() = JsonPrimitive(this)

fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.array(key: String): JsonArray? = this[key] as? JsonArray

fun JsonElement?.stringOrNull(): String? = when (this) {
    is JsonPrimitive -> contentOrNull
    is JsonArray -> mapNotNull { part ->
        (part as? JsonObject)?.let { it.string("text") ?: it.string("content") }
    }.takeIf { it.isNotEmpty() }?.joinToString("")
    else -> null
}

fun endpoint(base: String, path: String): String = base.trimEnd('/') + "/" + path.trimStart('/')

fun systemPrompt(searchEnabled: Boolean, fetchEnabled: Boolean): String {
    val availableTools = buildList {
        if (searchEnabled) add("web_search")
        if (fetchEnabled) add("fetch_url")
    }
    val webGuidance = if (availableTools.isEmpty()) {
        "No web tools are available in this chat. Do not search or fetch the web, do not write tool-call markup or tags such as <tool_call>, and do not claim to have browsed or fetched live pages. If the user asks for current or live information, explain that web tools are turned off and can be enabled in Settings → Web search & fetching."
    } else {
        "You can call these web tools when current, live, or source-backed information is needed: ${availableTools.joinToString()}. Never write tool-call markup or tags such as <tool_call> in your reply. Cite source URLs from tool results in your answer."
    }
    return "You are Stonechat, a helpful AI assistant. $webGuidance Use clear Markdown when it improves readability."
}

fun toolDefinitions(search: Boolean, fetch: Boolean): JsonArray = buildList {
    if (search) {
        add(
            jsonObject(
                "name" to "web_search".json(),
                "description" to "Search the public web for current information. Use fetch_url to read a promising result when snippets are insufficient.".json(),
                "parameters" to jsonObject(
                    "type" to "object".json(),
                    "properties" to jsonObject(
                        "query" to jsonObject("type" to "string".json(), "description" to "A focused web search query.".json()),
                    ),
                    "required" to jsonArray(listOf("query".json())),
                ),
            ),
        )
    }
    if (fetch) {
        add(
            jsonObject(
                "name" to "fetch_url".json(),
                "description" to "Fetch a known public HTTP(S) URL and return readable page content. Use after searching or when the user supplies a URL.".json(),
                "parameters" to jsonObject(
                    "type" to "object".json(),
                    "properties" to jsonObject(
                        "url" to jsonObject("type" to "string".json(), "description" to "The complete public http:// or https:// URL.".json()),
                    ),
                    "required" to jsonArray(listOf("url".json())),
                ),
            ),
        )
    }
}.let(::JsonArray)

fun openAiTools(search: Boolean, fetch: Boolean): JsonArray = JsonArray(
    toolDefinitions(search, fetch).map { definition ->
        jsonObject("type" to "function".json(), "function" to definition)
    },
)

fun anthropicTools(search: Boolean, fetch: Boolean): JsonArray = JsonArray(
    toolDefinitions(search, fetch).mapNotNull { it as? JsonObject }.map { definition ->
        jsonObject(
            "name" to definition["name"],
            "description" to definition["description"],
            "input_schema" to definition["parameters"],
        )
    },
)

fun geminiTools(search: Boolean, fetch: Boolean): JsonArray = JsonArray(
    listOf(jsonObject("functionDeclarations" to toolDefinitions(search, fetch))),
)

val nullJson = JsonNull
