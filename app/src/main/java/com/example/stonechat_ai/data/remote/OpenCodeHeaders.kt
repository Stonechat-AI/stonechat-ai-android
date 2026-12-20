package com.example.stonechat_ai.data.remote

import java.net.URI

internal const val OPENCODE_SESSION_HEADER = "x-opencode-session"
private val openCodeProviderIds = setOf("opencode", "opencode-go")

internal fun LlmRequest.apiHeaders(base: Map<String, String>): Map<String, String> =
    if (isOpenCodeEndpoint()) base + (OPENCODE_SESSION_HEADER to conversationId) else base

private fun LlmRequest.isOpenCodeEndpoint(): Boolean {
    if (provider.id in openCodeProviderIds) return true
    val host = runCatching { URI(provider.apiUrl).host }.getOrNull()?.lowercase() ?: return false
    return host == "opencode.ai" || host.endsWith(".opencode.ai")
}
