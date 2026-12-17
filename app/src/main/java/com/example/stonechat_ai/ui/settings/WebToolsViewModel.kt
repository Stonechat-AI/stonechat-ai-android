package com.example.stonechat_ai.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stonechat_ai.data.repository.WebProviderRepository
import com.example.stonechat_ai.domain.model.ConfiguredWebProviders
import com.example.stonechat_ai.domain.model.WebProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class WebToolsViewModel @Inject constructor(
    private val repository: WebProviderRepository,
) : ViewModel() {
    val state: StateFlow<ConfiguredWebProviders> = repository.state.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ConfiguredWebProviders(),
    )

    fun saveKey(provider: WebProvider, key: String) {
        viewModelScope.launch { repository.saveKey(provider, key) }
    }

    fun remove(provider: WebProvider) {
        viewModelScope.launch { repository.remove(provider) }
    }

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings(state.value.settings.copy(enabled = enabled)) }
    }

    fun setSearch(provider: WebProvider) {
        viewModelScope.launch { repository.updateSettings(state.value.settings.copy(searchProvider = provider)) }
    }

    fun setFetch(provider: WebProvider) {
        viewModelScope.launch { repository.updateSettings(state.value.settings.copy(fetchProvider = provider)) }
    }
}
