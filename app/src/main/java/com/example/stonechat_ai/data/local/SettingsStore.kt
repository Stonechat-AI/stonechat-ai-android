package com.example.stonechat_ai.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stonechat_ai.domain.model.ModelSelection
import com.example.stonechat_ai.domain.model.WebProvider
import com.example.stonechat_ai.domain.model.WebToolsSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

@Singleton
class SettingsStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val json: Json,
) {
    val selectedModel: Flow<ModelSelection?> = dataStore.data.map { preferences ->
        preferences[SELECTED_MODEL]?.let { runCatching { json.decodeFromString<ModelSelection>(it) }.getOrNull() }
    }

    val webToolsSettings: Flow<WebToolsSettings> = dataStore.data.map { preferences ->
        WebToolsSettings(
            enabled = preferences[WEB_ENABLED] ?: false,
            searchProvider = preferences[SEARCH_PROVIDER]?.toWebProvider(),
            fetchProvider = preferences[FETCH_PROVIDER]?.toWebProvider(),
        )
    }

    suspend fun selectModel(selection: ModelSelection?) {
        dataStore.edit { preferences ->
            if (selection == null) preferences.remove(SELECTED_MODEL)
            else preferences[SELECTED_MODEL] = json.encodeToString(selection)
        }
    }

    suspend fun updateWebTools(settings: WebToolsSettings) {
        dataStore.edit { preferences ->
            preferences[WEB_ENABLED] = settings.enabled
            preferences[SEARCH_PROVIDER] = settings.searchProvider?.name ?: ""
            preferences[FETCH_PROVIDER] = settings.fetchProvider?.name ?: ""
        }
    }

    private fun String.toWebProvider() = runCatching { WebProvider.valueOf(this) }.getOrNull()

    private companion object {
        val SELECTED_MODEL = stringPreferencesKey("selected_model")
        val WEB_ENABLED = booleanPreferencesKey("web_tools_enabled")
        val SEARCH_PROVIDER = stringPreferencesKey("web_search_provider")
        val FETCH_PROVIDER = stringPreferencesKey("web_fetch_provider")
    }
}
