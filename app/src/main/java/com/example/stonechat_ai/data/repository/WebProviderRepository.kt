package com.example.stonechat_ai.data.repository

import com.example.stonechat_ai.data.local.SecureCredentialStore
import com.example.stonechat_ai.data.local.SettingsStore
import com.example.stonechat_ai.domain.model.ConfiguredWebProviders
import com.example.stonechat_ai.domain.model.WebProvider
import com.example.stonechat_ai.domain.model.WebToolsSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

@Singleton
class WebProviderRepository @Inject constructor(
    private val credentials: SecureCredentialStore,
    private val settings: SettingsStore,
) {
    val state: Flow<ConfiguredWebProviders> = combine(
        credentials.hasCredential(credentialId(WebProvider.EXA)),
        credentials.hasCredential(credentialId(WebProvider.FIRECRAWL)),
        credentials.hasCredential(credentialId(WebProvider.TINYFISH)),
        settings.webToolsSettings,
    ) { exa, firecrawl, tinyfish, configuration ->
        ConfiguredWebProviders(
            configured = buildSet {
                if (exa) add(WebProvider.EXA)
                if (firecrawl) add(WebProvider.FIRECRAWL)
                if (tinyfish) add(WebProvider.TINYFISH)
            },
            settings = configuration.valid(buildSet {
                if (exa) add(WebProvider.EXA)
                if (firecrawl) add(WebProvider.FIRECRAWL)
                if (tinyfish) add(WebProvider.TINYFISH)
            }),
        )
    }

    suspend fun current(): ConfiguredWebProviders = state.first()

    suspend fun saveKey(provider: WebProvider, key: String) {
        credentials.put(credentialId(provider), key)
        val current = current()
        updateSettings(
            current.settings.copy(
                searchProvider = current.settings.searchProvider ?: provider,
                fetchProvider = current.settings.fetchProvider ?: provider,
            ),
        )
    }

    suspend fun remove(provider: WebProvider) {
        credentials.remove(credentialId(provider))
        val current = current()
        val remaining = current.configured - provider
        updateSettings(
            current.settings.copy(
                enabled = current.settings.enabled && remaining.isNotEmpty(),
                searchProvider = current.settings.searchProvider.takeIf { it != provider && it in remaining }
                    ?: remaining.firstOrNull(),
                fetchProvider = current.settings.fetchProvider.takeIf { it != provider && it in remaining }
                    ?: remaining.firstOrNull(),
            ),
        )
    }

    suspend fun apiKey(provider: WebProvider): String = credentials.get(credentialId(provider))
        ?: error("Add a ${provider.displayName} API key in Settings")

    suspend fun updateSettings(configuration: WebToolsSettings) {
        val configured = current().configured
        settings.updateWebTools(configuration.valid(configured))
    }

    private fun WebToolsSettings.valid(configured: Set<WebProvider>) = copy(
        enabled = enabled && configured.isNotEmpty(),
        searchProvider = searchProvider?.takeIf { it in configured } ?: configured.firstOrNull(),
        fetchProvider = fetchProvider?.takeIf { it in configured } ?: configured.firstOrNull(),
    )

    companion object {
        fun credentialId(provider: WebProvider) = "web:${provider.name.lowercase()}"
    }
}
