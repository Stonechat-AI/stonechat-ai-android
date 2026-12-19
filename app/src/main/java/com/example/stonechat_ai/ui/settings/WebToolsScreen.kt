package com.example.stonechat_ai.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stonechat_ai.R
import com.example.stonechat_ai.domain.model.ConfiguredWebProviders
import com.example.stonechat_ai.domain.model.WebProvider
import com.example.stonechat_ai.domain.model.WebToolsSettings
import com.example.stonechat_ai.ui.components.StonechatIcon
import com.example.stonechat_ai.ui.theme.StonechatAITheme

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
    var pendingRemove by remember { mutableStateOf<WebProvider?>(null) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Web search & fetching") },
                navigationIcon = { IconButton(onClick = onBack) { StonechatIcon(R.drawable.ic_arrow_back, "Back") } },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            SettingsIcon(R.drawable.ic_language)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Enable web tools", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Models can call web_search and fetch_url when needed",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.settings.enabled,
                                onCheckedChange = onEnabled,
                                enabled = state.configured.isNotEmpty(),
                            )
                        }
                    }
                }
                item {
                    Text(
                        "Providers",
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                WebProvider.entries.forEach { provider ->
                    item(key = provider.name) {
                        WebProviderCard(
                            provider = provider,
                            configured = provider in state.configured,
                            onEdit = { editingProvider = provider },
                            onRemove = { pendingRemove = provider },
                        )
                    }
                }
                if (state.configured.isEmpty()) {
                     item {
                        Text(
                            "Add an API key to enable web search and page fetching.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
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
    }
    editingProvider?.let { provider ->
        WebKeyDialog(provider, onDismiss = { editingProvider = null }, onSave = { key ->
            onSaveKey(provider, key)
            editingProvider = null
        })
    }
    pendingRemove?.let { provider ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            icon = {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        StonechatIcon(
                            R.drawable.ic_delete,
                            null,
                            Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            },
            title = { Text("Remove ${provider.displayName} key?") },
            text = {
                Text("Models will no longer be able to use ${provider.displayName} for web search or fetching.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemove(provider)
                        pendingRemove = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun WebProviderCard(
    provider: WebProvider,
    configured: Boolean,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SettingsIcon(R.drawable.ic_language)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(provider.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        when (provider) {
                            WebProvider.EXA -> "Search and page contents"
                            WebProvider.FIRECRAWL -> "Search and Markdown scraping"
                            WebProvider.TINYFISH -> "TinySearch and TinyFetch"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (configured) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                        StonechatIcon(
                            R.drawable.ic_delete,
                            "Remove ${provider.displayName} API key",
                            Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (configured) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (configured) {
                            StonechatIcon(
                                R.drawable.ic_check,
                                null,
                                Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            if (configured) "Key saved securely" else "Not configured",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (configured) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                FilledTonalButton(onClick = onEdit) {
                    StonechatIcon(R.drawable.ic_key, null, Modifier.size(17.dp))
                    Text(
                        if (configured) "Replace key" else "Add API key",
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProviderChoice(
    title: String,
    selected: WebProvider?,
    providers: Set<WebProvider>,
    onSelect: (WebProvider) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                providers.sortedBy { it.displayName }.forEach { provider ->
                    FilterChip(
                        selected = selected == provider,
                        onClick = { onSelect(provider) },
                        label = { Text(provider.displayName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WebKeyDialog(provider: WebProvider, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val key = rememberTextFieldState()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    StonechatIcon(
                        R.drawable.ic_key,
                        null,
                        Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        },
        title = { Text("${provider.displayName} API key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Enter your ${provider.displayName} API key. It is encrypted on this device and excluded from backups.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedSecureTextField(
                    state = key,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("API key") },
                    shape = RoundedCornerShape(18.dp),
                )
            }
        },
        confirmButton = {
            Button(enabled = key.text.isNotBlank(), onClick = { onSave(key.text.toString()) }) {
                Text("Save securely")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun WebToolsPreview() {
    StonechatAITheme {
        WebToolsScreen(
            state = ConfiguredWebProviders(
                configured = setOf(WebProvider.EXA),
                settings = WebToolsSettings(
                    enabled = true,
                    searchProvider = WebProvider.EXA,
                    fetchProvider = WebProvider.EXA,
                ),
            ),
            onBack = {},
            onSaveKey = { _, _ -> },
            onRemove = {},
            onEnabled = {},
            onSearch = {},
            onFetch = {},
        )
    }
}
