package com.example.stonechat_ai.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.stonechat_ai.R
import com.example.stonechat_ai.domain.model.CustomModel
import com.example.stonechat_ai.domain.model.ModelInfo
import com.example.stonechat_ai.domain.model.ModelSelection
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.ui.components.StonechatIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPicker(
    providers: List<ProviderInfo>,
    selection: ModelSelection?,
    onSelect: (ModelSelection) -> Unit,
    onAddCustom: (CustomModel) -> Unit,
    onManageProviders: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var expandedProviders by rememberSaveable { mutableStateOf(listOf<String>()) }
    var pending by remember { mutableStateOf<Pair<ProviderInfo, ModelInfo>?>(null) }
    var effort by rememberSaveable { mutableStateOf<String?>(null) }
    var customProvider by remember { mutableStateOf<ProviderInfo?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        modifier = Modifier.fillMaxHeight(0.92f),
    ) {
        val currentPending = pending
        if (currentPending != null) {
            ReasoningSelection(
                provider = currentPending.first,
                model = currentPending.second,
                effort = effort,
                onEffort = { effort = it },
                onBack = { pending = null },
                onConfirm = {
                    onSelect(
                        ModelSelection(
                            providerId = currentPending.first.id,
                            modelId = currentPending.second.id,
                            modelName = currentPending.second.name,
                            reasoningEffort = if (currentPending.second.reasoning) effort else null,
                        ),
                    )
                    onDismiss()
                },
            )
        } else {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("Choose a model", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Select a configured model for this conversation",
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    placeholder = { Text("Search all configured models") },
                    leadingIcon = { StonechatIcon(R.drawable.ic_search, null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        { IconButton(onClick = { query = "" }) { StonechatIcon(R.drawable.ic_close, "Clear search") } }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                )
            }
            if (providers.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StonechatIcon(
                        R.drawable.ic_key,
                        null,
                        Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text("No providers connected yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Connect a provider to browse its models.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onManageProviders, modifier = Modifier.height(48.dp)) {
                        Text("Connect a provider")
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    providers.forEach { provider ->
                        val matchingModels = provider.models.filter {
                            query.isBlank() || it.name.contains(query, true) || it.id.contains(query, true)
                        }
                        if (query.isNotBlank() && matchingModels.isEmpty() && !provider.name.contains(query, true)) {
                            return@forEach
                        }
                        val expanded = provider.id in expandedProviders || query.isNotBlank()
                        item(key = "provider-${provider.id}") {
                            Column {
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        expandedProviders = if (provider.id in expandedProviders) {
                                            expandedProviders - provider.id
                                        } else expandedProviders + provider.id
                                    }.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(provider.name, fontWeight = FontWeight.SemiBold)
                                        Text("${matchingModels.size} ${if (matchingModels.size == 1) "model" else "models"}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    StonechatIcon(if (expanded) R.drawable.ic_expand_more else R.drawable.ic_chevron_right, if (expanded) "Collapse ${provider.name}" else "Expand ${provider.name}")
                                }
                                HorizontalDivider()
                            }
                        }
                        if (expanded) {
                            matchingModels.forEach { model ->
                                item(key = "model-${provider.id}-${model.id}") {
                                    val selected = selection?.providerId == provider.id && selection.modelId == model.id
                                    Surface(
                                        onClick = {
                                            effort = model.reasoningEfforts.firstOrNull { it.equals("medium", true) }
                                                ?: if (model.reasoning) "on" else null
                                            pending = provider to model
                                        },
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            Color.Transparent
                                        },
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(model.name, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    buildList {
                                                        add(model.id)
                                                        if (model.custom) add("custom")
                                                        if (model.supportsImages) add("images")
                                                        if (model.supportsVideo) add("video")
                                                        if (model.reasoning) add("reasoning")
                                                    }.joinToString(" • "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (selected) {
                                                Surface(
                                                    modifier = Modifier.size(32.dp),
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        StonechatIcon(R.drawable.ic_check, "Selected", Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "custom-${provider.id}") {
                                TextButton(
                                    onClick = { customProvider = provider },
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                ) {
                                    StonechatIcon(R.drawable.ic_add, null)
                                    Text(" Add custom model", modifier = Modifier.padding(start = 4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    customProvider?.let { provider ->
        CustomModelDialog(
            provider = provider,
            onDismiss = { customProvider = null },
            onAdd = { model ->
                onAddCustom(model)
                customProvider = null
            },
        )
    }
}

@Composable
private fun ReasoningSelection(
    provider: ProviderInfo,
    model: ModelInfo,
    effort: String?,
    onEffort: (String?) -> Unit,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClick = onBack) {
            StonechatIcon(R.drawable.ic_arrow_back, null)
            Text(" All models")
        }
        Text(model.name, style = MaterialTheme.typography.headlineSmall)
        Text("${provider.name} • ${model.id}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (model.reasoning) {
            Text("Reasoning mode", style = MaterialTheme.typography.titleMedium)
            val modes = buildList {
                add("on")
                if (model.reasoningToggle) add("off")
                addAll(model.reasoningEfforts)
            }.distinct()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                modes.forEach { mode ->
                    FilterChip(
                        selected = effort == mode,
                        onClick = { onEffort(mode) },
                        label = { Text(mode.replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        } else {
            Text("This model does not advertise a configurable reasoning mode.")
        }
        Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Use model") }
    }
}

@Composable
private fun CustomModelDialog(
    provider: ProviderInfo,
    onDismiss: () -> Unit,
    onAdd: (CustomModel) -> Unit,
) {
    var id by rememberSaveable(provider.id) { mutableStateOf("") }
    var name by rememberSaveable(provider.id) { mutableStateOf("") }
    var images by rememberSaveable(provider.id) { mutableStateOf(false) }
    var video by rememberSaveable(provider.id) { mutableStateOf(false) }
    var reasoning by rememberSaveable(provider.id) { mutableStateOf(false) }
    var tools by rememberSaveable(provider.id) { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom ${provider.name} model") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    id,
                    { id = it },
                    label = { Text("Exact model ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                )
                OutlinedTextField(
                    name,
                    { name = it },
                    label = { Text("Display name (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                )
                CapabilityCheckbox("Image input", images) { images = it }
                CapabilityCheckbox("Video input", video) { video = it }
                CapabilityCheckbox("Reasoning modes", reasoning) { reasoning = it }
                CapabilityCheckbox("Web tool calls", tools) { tools = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = id.isNotBlank(),
                onClick = {
                    onAdd(CustomModel(provider.id, id.trim(), name.trim().ifBlank { id.trim() }, images, video, reasoning, tools))
                },
            ) { Text("Add model") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CapabilityCheckbox(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange)
        Text(label)
    }
}
