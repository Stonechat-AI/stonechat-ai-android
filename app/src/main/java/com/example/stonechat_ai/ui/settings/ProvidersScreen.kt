package com.example.stonechat_ai.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stonechat_ai.R
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.ui.components.StonechatIcon

@Composable
fun ProvidersRoute(onBack: () -> Unit, viewModel: ProvidersViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProvidersScreen(
        state = state,
        onBack = onBack,
        onSearch = viewModel::search,
        onRefresh = viewModel::refresh,
        onConnect = viewModel::connect,
        onDisconnect = viewModel::disconnect,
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
    onMessageShown: () -> Unit,
) {
    var connectingProvider by remember { mutableStateOf<ProviderInfo?>(null) }
    var expanded by rememberSaveable { mutableStateOf(listOf<String>()) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Model providers") },
                navigationIcon = { IconButton(onClick = onBack) { StonechatIcon(R.drawable.ic_arrow_back, "Back") } },
                actions = {
                    IconButton(enabled = !state.refreshing, onClick = onRefresh) {
                        if (state.refreshing) CircularProgressIndicator(Modifier.padding(12.dp))
                        else StonechatIcon(R.drawable.ic_refresh, "Refresh models.dev")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onSearch,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                label = { Text("Search providers") },
                leadingIcon = { StonechatIcon(R.drawable.ic_search, null) },
                singleLine = true,
            )
            Box(Modifier.weight(1f)) {
                LazyColumn {
                    state.providers.forEach { provider ->
                        item(key = provider.id) {
                            val isExpanded = provider.id in expanded
                            ListItem(
                                headlineContent = { Text(provider.name) },
                                supportingContent = {
                                    Text(
                                        when {
                                            !provider.supported -> "Requires an unsupported authentication or API protocol"
                                            provider.configured -> "Connected • ${provider.models.size} models"
                                            else -> "${provider.models.size} models • API key"
                                        },
                                    )
                                },
                                leadingContent = { StonechatIcon(R.drawable.ic_key, null) },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (provider.configured) {
                                            IconButton(onClick = { onDisconnect(provider) }) {
                                                StonechatIcon(R.drawable.ic_delete, "Disconnect ${provider.name}")
                                            }
                                        }
                                        if (provider.supported && provider.configured) {
                                            IconButton(onClick = {
                                                expanded = if (isExpanded) expanded - provider.id else expanded + provider.id
                                            }) {
                                                StonechatIcon(if (isExpanded) R.drawable.ic_expand_more else R.drawable.ic_chevron_right, "Show models")
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.clickable(enabled = provider.supported) {
                                    if (provider.configured) {
                                        expanded = if (isExpanded) expanded - provider.id else expanded + provider.id
                                    } else connectingProvider = provider
                                },
                            )
                            if (isExpanded && provider.configured) {
                                provider.models.forEach { model ->
                                    Column(Modifier.padding(start = 56.dp, end = 16.dp, bottom = 12.dp)) {
                                        Text(model.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(model.id, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
                if (state.loading) CircularProgressIndicator(Modifier.align(Alignment.Center))
                if (!state.loading && state.providers.isEmpty()) {
                    Text("No providers found", Modifier.align(Alignment.Center))
                }
            }
        }
    }
    connectingProvider?.let { provider ->
        ConnectProviderDialog(
            provider = provider,
            connecting = state.connecting,
            onDismiss = { if (!state.connecting) connectingProvider = null },
            onConnect = { key -> onConnect(provider, key) { connectingProvider = null } },
        )
    }
}

@Composable
private fun ConnectProviderDialog(
    provider: ProviderInfo,
    connecting: Boolean,
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit,
) {
    var key by rememberSaveable(provider.id) { mutableStateOf("") }
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect ${provider.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter your ${provider.name} API key. It will be encrypted on this device and sent only to ${provider.apiUrl}.")
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                provider.documentationUrl?.let { url ->
                    TextButton(onClick = { uriHandler.openUri(url) }) { Text("Provider documentation") }
                }
            }
        },
        confirmButton = {
            Button(enabled = key.isNotBlank() && !connecting, onClick = { onConnect(key) }) {
                if (connecting) CircularProgressIndicator(Modifier.padding(4.dp)) else Text("Connect")
            }
        },
        dismissButton = { TextButton(enabled = !connecting, onClick = onDismiss) { Text("Cancel") } },
    )
}
