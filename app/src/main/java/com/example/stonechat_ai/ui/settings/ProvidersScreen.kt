@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.stonechat_ai.ui.settings

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stonechat_ai.R
import com.example.stonechat_ai.domain.model.ModelInfo
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.domain.model.ProviderProtocol
import com.example.stonechat_ai.ui.components.StonechatIcon
import com.example.stonechat_ai.ui.theme.StonechatAITheme

@Composable
fun ProvidersRoute(
    onBack: () -> Unit,
    onOpenModels: (String) -> Unit,
    viewModel: ProvidersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProvidersScreen(
        state = state,
        onBack = onBack,
        onSearch = viewModel::search,
        onRefresh = viewModel::refresh,
        onConnect = viewModel::connect,
        onDisconnect = viewModel::disconnect,
        onOpenModels = onOpenModels,
        onMessageShown = viewModel::messageShown,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvidersScreen(
    state: ProvidersUiState,
    onBack: () -> Unit,
    onSearch: (String) -> Unit,
    onRefresh: () -> Unit,
    onConnect: (ProviderInfo, String, () -> Unit) -> Unit,
    onDisconnect: (ProviderInfo) -> Unit,
    onOpenModels: (String) -> Unit,
    onMessageShown: () -> Unit,
) {
    var keyProvider by remember { mutableStateOf<ProviderInfo?>(null) }
    var manageProvider by remember { mutableStateOf<ProviderInfo?>(null) }
    var pendingDisconnect by remember { mutableStateOf<ProviderInfo?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            LargeTopAppBar(
                title = { Text("Model providers") },
                navigationIcon = { IconButton(onClick = onBack) { StonechatIcon(R.drawable.ic_arrow_back, "Back") } },
                actions = {
                    IconButton(enabled = !state.refreshing, onClick = onRefresh) {
                        if (state.refreshing) LoadingIndicator(Modifier.size(26.dp))
                        else StonechatIcon(R.drawable.ic_refresh, "Refresh models.dev")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 900.dp).fillMaxSize()) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onSearch,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Search providers") },
                    leadingIcon = { StonechatIcon(R.drawable.ic_search, null) },
                    trailingIcon = if (state.query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearch("") }) {
                                StonechatIcon(R.drawable.ic_close, "Clear search")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                )
                Text(
                    "${state.providers.size} ${if (state.providers.size == 1) "provider" else "providers"}" +
                        " • ${state.providers.count { it.configured }} connected",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.providers.forEach { provider ->
                            item(key = "provider-${provider.id}") {
                                ProviderCard(
                                    provider = provider,
                                    onClick = {
                                        if (provider.configured) {
                                            manageProvider = provider
                                        } else if (provider.supported) {
                                            keyProvider = provider
                                        }
                                    },
                                )
                            }
                        }
                    }
                    if (state.loading && state.providers.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            LoadingIndicator()
                            Text(
                                "Loading provider catalog…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else if (!state.loading && state.providers.isEmpty()) {
                        Column(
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
                                        R.drawable.ic_search,
                                        null,
                                        Modifier.size(26.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text("No providers found", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Try a different name or clear your search.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (state.query.isNotBlank()) {
                                TextButton(onClick = { onSearch("") }) { Text("Clear search") }
                            }
                        }
                    }
                }
            }
        }
    }
    keyProvider?.let { provider ->
        ProviderKeyDialog(
            provider = provider,
            connecting = state.connecting,
            onDismiss = { if (!state.connecting) keyProvider = null },
            onConnect = { key -> onConnect(provider, key) { keyProvider = null } },
        )
    }
    manageProvider?.let { provider ->
        ConnectedProviderDialog(
            provider = provider,
            onDismiss = { manageProvider = null },
            onViewModels = {
                manageProvider = null
                onOpenModels(provider.id)
            },
            onReplaceKey = {
                manageProvider = null
                keyProvider = provider
            },
            onDisconnect = {
                manageProvider = null
                pendingDisconnect = provider
            },
        )
    }
    pendingDisconnect?.let { provider ->
        AlertDialog(
            onDismissRequest = { pendingDisconnect = null },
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
            title = { Text("Disconnect ${provider.name}?") },
            text = {
                Text("This removes its encrypted API key from this device. You can reconnect at any time.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDisconnect(provider)
                        pendingDisconnect = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Disconnect") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDisconnect = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ProviderCard(
    provider: ProviderInfo,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = if (provider.configured) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.40f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = provider.supported, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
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
                    when {
                        !provider.supported -> "Unsupported authentication or API protocol"
                        provider.configured -> "Connected • ${provider.models.size} ${if (provider.models.size == 1) "model" else "models"}"
                        else -> "${provider.models.size} ${if (provider.models.size == 1) "model" else "models"} • API key"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (provider.configured) {
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        StonechatIcon(
                            R.drawable.ic_chevron_right,
                            "Manage ${provider.name}",
                            Modifier.size(20.dp),
                        )
                    }
                }
            } else if (provider.supported) {
                FilledTonalButton(
                    onClick = onClick,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Connect")
                }
            }
        }
    }
}

@Composable
private fun ConnectedProviderDialog(
    provider: ProviderInfo,
    onDismiss: () -> Unit,
    onViewModels: () -> Unit,
    onReplaceKey: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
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
        title = { Text(provider.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Connected • ${provider.models.size} ${if (provider.models.size == 1) "model" else "models"}. " +
                        "Your API key is encrypted on this device and sent only to ${provider.apiUrl}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                    onClick = onViewModels,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    StonechatIcon(R.drawable.ic_assistant, null, Modifier.size(18.dp))
                    Text("View models", modifier = Modifier.padding(start = 8.dp))
                }
                FilledTonalButton(
                    onClick = onReplaceKey,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    StonechatIcon(R.drawable.ic_edit, null, Modifier.size(18.dp))
                    Text("Replace API key", modifier = Modifier.padding(start = 8.dp))
                }
                provider.documentationUrl?.let { url ->
                    TextButton(
                        onClick = { uriHandler.openUri(url) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        StonechatIcon(R.drawable.ic_language, null, Modifier.size(18.dp))
                        Text("Provider documentation", modifier = Modifier.padding(start = 8.dp))
                    }
                }
                TextButton(
                    onClick = onDisconnect,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    StonechatIcon(R.drawable.ic_delete, null, Modifier.size(18.dp))
                    Text("Disconnect", modifier = Modifier.padding(start = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun ProviderKeyDialog(
    provider: ProviderInfo,
    connecting: Boolean,
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit,
) {
    val key = rememberTextFieldState()
    val uriHandler = LocalUriHandler.current
    val replacing = provider.configured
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
        title = {
            Text(if (replacing) "Replace ${provider.name} API key" else "Connect ${provider.name}")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (replacing) {
                        "Enter a new API key for ${provider.name}. The current key will be replaced; " +
                            "the new key stays encrypted on this device and is sent only to ${provider.apiUrl}."
                    } else {
                        "Enter your ${provider.name} API key. It will be encrypted on this device and sent only to ${provider.apiUrl}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedSecureTextField(
                    state = key,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (replacing) "New API key" else "API key") },
                    shape = RoundedCornerShape(18.dp),
                )
                provider.documentationUrl?.let { url ->
                    TextButton(onClick = { uriHandler.openUri(url) }) { Text("Provider documentation") }
                }
            }
        },
        confirmButton = {
            Button(enabled = key.text.isNotBlank() && !connecting, onClick = { onConnect(key.text.toString()) }) {
                if (connecting) {
                    LoadingIndicator(Modifier.size(24.dp))
                } else {
                    Text(if (replacing) "Replace key" else "Connect")
                }
            }
        },
        dismissButton = { TextButton(enabled = !connecting, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun ProvidersPreview() {
    StonechatAITheme {
        ProvidersScreen(
            state = ProvidersUiState(
                loading = false,
                providers = listOf(
                    ProviderInfo(
                        id = "preview",
                        name = "Preview AI",
                        apiUrl = "https://example.com",
                        protocol = ProviderProtocol.OPENAI,
                        documentationUrl = "https://example.com/docs",
                        configured = true,
                        models = listOf(ModelInfo(id = "preview-1", name = "Preview One")),
                    ),
                ),
            ),
            onBack = {},
            onSearch = {},
            onRefresh = {},
            onConnect = { _, _, _ -> },
            onDisconnect = {},
            onOpenModels = {},
            onMessageShown = {},
        )
    }
}
