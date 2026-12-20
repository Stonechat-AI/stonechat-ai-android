package com.example.stonechat_ai.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stonechat_ai.data.repository.ProviderRepository
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.ui.common.stateInViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProvidersUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val providers: List<ProviderInfo> = emptyList(),
    val query: String = "",
    val connecting: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class ProvidersViewModel @Inject constructor(
    private val repository: ProviderRepository,
) : ViewModel() {
    private val loading = MutableStateFlow(true)
    private val refreshing = MutableStateFlow(false)
    private val connecting = MutableStateFlow(false)
    private val catalog = MutableStateFlow<List<ProviderInfo>>(emptyList())
    private val query = MutableStateFlow("")
    private val message = MutableStateFlow<String?>(null)

    val state: StateFlow<ProvidersUiState> = combine(
        loading,
        refreshing,
        connecting,
        catalog,
        repository.configuredProviders,
        query,
        message,
    ) { values ->
        val all = values[3] as List<*>
        @Suppress("UNCHECKED_CAST")
        val configured = values[4] as List<ProviderInfo>
        val search = values[5] as String
        val merged = (configured + all.filterIsInstance<ProviderInfo>().filter { item -> configured.none { it.id == item.id } })
            .filter { search.isBlank() || it.name.contains(search, true) || it.id.contains(search, true) }
        ProvidersUiState(
            loading = values[0] as Boolean,
            refreshing = values[1] as Boolean,
            providers = merged,
            query = search,
            connecting = values[2] as Boolean,
            message = values[6] as String?,
        )
    }.stateInViewModel(ProvidersUiState(), this)

    init {
        load(false)
    }

    fun refresh() = load(true)

    private fun load(force: Boolean) {
        viewModelScope.launch {
            if (force) refreshing.value = true else loading.value = true
            repository.catalog(force)
                .onSuccess { catalog.value = it }
                .onFailure { message.value = it.message ?: "Could not load models.dev" }
            loading.value = false
            refreshing.value = false
        }
    }

    fun search(value: String) { query.value = value }

    fun connect(provider: ProviderInfo, key: String, onConnected: () -> Unit) {
        viewModelScope.launch {
            connecting.value = true
            runCatching { repository.connect(provider, key) }
                .onSuccess {
                    message.value = if (provider.configured) {
                        "${provider.name} API key replaced"
                    } else {
                        "${provider.name} connected"
                    }
                    onConnected()
                }
                .onFailure { message.value = it.message ?: "Could not connect provider" }
            connecting.value = false
        }
    }

    fun disconnect(provider: ProviderInfo) {
        viewModelScope.launch {
            runCatching { repository.disconnect(provider.id) }
                .onFailure { message.value = it.message }
        }
    }

    fun messageShown() { message.value = null }
}
