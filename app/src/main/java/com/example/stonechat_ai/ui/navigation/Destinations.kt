package com.example.stonechat_ai.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class ChatDestination(val conversationId: String? = null)

@Serializable
data object SettingsDestination

@Serializable
data object ProvidersDestination

@Serializable
data class ProviderModelsDestination(val providerId: String)

@Serializable
data object WebToolsDestination
