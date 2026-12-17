package com.example.stonechat_ai.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stonechat_ai.R
import com.example.stonechat_ai.domain.model.ConfiguredWebProviders
import com.example.stonechat_ai.domain.model.WebProvider
import com.example.stonechat_ai.ui.components.StonechatIcon

@Composable
fun WebToolsRoute(onBack: () -> Unit, viewModel: WebToolsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    WebToolsScreen(
        state = state,
        onBack = onBack,
        onSaveKey = viewModel::saveKey,
        onRemove = viewModel::remove,
        onEnabled = viewModel::setEnabled,
        onSearch = viewModel::setSearch,
        onFetch = viewModel::setFetch,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebToolsScreen(
    state: ConfiguredWebProviders,
    onBack: () -> Unit,
    onSaveKey: (WebProvider, String) -> Unit,
    onRemove: (WebProvider) -> Unit,
    onEnabled: (Boolean) -> Unit,
    onSearch: (WebProvider) -> Unit,
    onFetch: (WebProvider) -> Unit,
) {
    var editingProvider by remember { mutableStateOf<WebProvider?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Web search & fetching") },
                navigationIcon = { IconButton(onClick = onBack) { StonechatIcon(R.drawable.ic_arrow_back, "Back") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                ListItem(
                    headlineContent = { Text("Allow models to use web tools") },
                    supportingContent = { Text("Models can call web_search and fetch_url when needed") },
                    trailingContent = {
                        Switch(
                            checked = state.settings.enabled,
                            onCheckedChange = onEnabled,
                            enabled = state.configured.isNotEmpty(),
                        )
                    },
                )
                HorizontalDivider()
            }
            item {
                Text("Providers", style = MaterialTheme.typography.titleMedium)
            }
            WebProvider.entries.forEach { provider ->
                item(key = provider.name) {
                    Card(Modifier.fillMaxWidth()) {
                        ListItem(
                            headlineContent = { Text(provider.displayName) },
                            supportingContent = {
                                Text(when (provider) {
                                    WebProvider.EXA -> "Search and page contents"
                                    WebProvider.FIRECRAWL -> "Search and markdown scraping"
                                    WebProvider.TINYFISH -> "TinySearch and TinyFetch"
                                })
                            },
                            trailingContent = {
                                if (provider in state.configured) {
                                    TextButton(onClick = { onRemove(provider) }) { Text("Remove") }
                                }
                            },
                        )
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (provider in state.configured) "API key saved securely" else "Not configured",
                                Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = { editingProvider = provider }) {
                                Text(if (provider in state.configured) "Replace key" else "Add API key")
                            }
                        }
                    }
                }
            }
            if (state.configured.isNotEmpty()) {
                item {
                    ProviderChoice(
                        title = "Search with",
                        selected = state.settings.searchProvider,
                        providers = state.configured,
                        onSelect = onSearch,
                    )
                }
                item {
                    ProviderChoice(
                        title = "Fetch URLs with",
                        selected = state.settings.fetchProvider,
                        providers = state.configured,
                        onSelect = onFetch,
                    )
                }
            }
        }
    }
    editingProvider?.let { provider ->
        WebKeyDialog(provider, onDismiss = { editingProvider = null }, onSave = { key ->
            onSaveKey(provider, key)
            editingProvider = null
        })
    }
}

@Composable
private fun ProviderChoice(
    title: String,
    selected: WebProvider?,
    providers: Set<WebProvider>,
    onSelect: (WebProvider) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            providers.sortedBy { it.displayName }.forEach { provider ->
                FilterChip(selected = selected == provider, onClick = { onSelect(provider) }, label = { Text(provider.displayName) })
            }
        }
    }
}

@Composable
private fun WebKeyDialog(provider: WebProvider, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var key by rememberSaveable(provider.name) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${provider.displayName} API key") },
        text = {
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                label = { Text("API key") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
            )
        },
        confirmButton = { Button(enabled = key.isNotBlank(), onClick = { onSave(key) }) { Text("Save securely") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
