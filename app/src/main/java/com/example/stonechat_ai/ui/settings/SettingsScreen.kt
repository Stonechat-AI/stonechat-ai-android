package com.example.stonechat_ai.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.stonechat_ai.R
import com.example.stonechat_ai.ui.components.StonechatIcon
import com.example.stonechat_ai.ui.theme.StonechatAITheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onProviders: () -> Unit, onWebTools: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { StonechatIcon(R.drawable.ic_arrow_back, "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            ListItem(
                headlineContent = { Text("Model providers") },
                supportingContent = { Text("Connect models.dev providers and manage API keys") },
                leadingContent = { StonechatIcon(R.drawable.ic_key, null) },
                trailingContent = { StonechatIcon(R.drawable.ic_chevron_right, null) },
                modifier = Modifier.clickable(onClick = onProviders),
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Web search & fetching") },
                supportingContent = { Text("Exa, Firecrawl, TinySearch and TinyFetch") },
                leadingContent = { StonechatIcon(R.drawable.ic_language, null) },
                trailingContent = { StonechatIcon(R.drawable.ic_chevron_right, null) },
                modifier = Modifier.clickable(onClick = onWebTools),
            )
            HorizontalDivider()
            Text(
                "Privacy & background behavior",
                modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                "Provider and web API keys are encrypted with an Android Keystore-backed key and excluded from backups. Chats remain on this device. Active responses show a notification so they can continue in the background.",
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview
@Composable
private fun SettingsPreview() {
    StonechatAITheme { SettingsScreen({}, {}, {}) }
}
