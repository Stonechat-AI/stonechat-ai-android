@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.stonechat_ai.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.toRoute
import com.example.stonechat_ai.R
import com.example.stonechat_ai.data.repository.ProviderRepository
import com.example.stonechat_ai.domain.model.ModelInfo
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.domain.model.ProviderProtocol
import com.example.stonechat_ai.ui.common.stateInViewModel
import com.example.stonechat_ai.ui.components.StonechatIcon
import com.example.stonechat_ai.ui.navigation.ProviderModelsDestination
import com.example.stonechat_ai.ui.theme.StonechatAITheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

data class ProviderModelsUiState(
    val loading: Boolean = true,
    val provider: ProviderInfo? = null,
)

@HiltViewModel
class ProviderModelsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: ProviderRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<ProviderModelsDestination>()

    val state: StateFlow<ProviderModelsUiState> = repository.configuredProviders
        .map { providers ->
            ProviderModelsUiState(
                loading = false,
                provider = providers.firstOrNull { it.id == route.providerId },
            )
        }
        .stateInViewModel(ProviderModelsUiState(), this)
}

@Composable
fun ProviderModelsRoute(onBack: () -> Unit, viewModel: ProviderModelsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProviderModelsScreen(state = state, onBack = onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderModelsScreen(
    state: ProviderModelsUiState,
    onBack: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Models") },
                navigationIcon = { IconButton(onClick = onBack) { StonechatIcon(R.drawable.ic_arrow_back, "Back") } },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val provider = state.provider
            when {
                state.loading -> Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LoadingIndicator()
                    Text(
                        "Loading models…",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                provider == null -> Column(
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(56.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            StonechatIcon(
                                R.drawable.ic_key,
                                null,
                                Modifier.size(26.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text("Provider not connected", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Connect this provider again in Settings to see its models.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> LazyColumn(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "provider-${provider.id}") {
                        ProviderSummary(provider)
                    }
                    item(key = "models-heading") {
                        Text(
                            "${provider.models.size} ${if (provider.models.size == 1) "model" else "models"}",
                            modifier = Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (provider.models.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                "No models listed for this provider.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(provider.models, key = { it.id }) { model ->
                            ProviderModelCard(model)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderSummary(provider: ProviderInfo) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.40f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsIcon(R.drawable.ic_key)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    provider.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Connected • ${provider.models.size} ${if (provider.models.size == 1) "model" else "models"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ProviderModelCard(model: ModelInfo) {
    val capabilities = buildList {
        if (model.custom) add("Custom")
        if (model.reasoning) add("Reasoning")
        if (model.supportsImages) add("Images")
        if (model.supportsVideo) add("Video")
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.size(34.dp),
                shape = RoundedCornerShape(13.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    StonechatIcon(
                        R.drawable.ic_assistant,
                        null,
                        Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    model.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (model.id != model.name) {
                    Text(
                        model.id,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (capabilities.isNotEmpty()) {
                    Text(
                        capabilities.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun ProviderModelsPreview() {
    StonechatAITheme {
        ProviderModelsScreen(
            state = ProviderModelsUiState(
                loading = false,
                provider = ProviderInfo(
                    id = "preview",
                    name = "Preview AI",
                    apiUrl = "https://example.com",
                    protocol = ProviderProtocol.OPENAI,
                    configured = true,
                    models = listOf(
                        ModelInfo(
                            id = "preview-1",
                            name = "Preview One",
                            attachment = true,
                            reasoning = true,
                            inputModalities = listOf("text", "image"),
                        ),
                        ModelInfo(id = "preview-2", name = "Preview Fast"),
                    ),
                ),
            ),
            onBack = {},
        )
    }
}
