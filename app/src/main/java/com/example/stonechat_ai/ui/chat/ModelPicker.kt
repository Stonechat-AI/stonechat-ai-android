package com.example.stonechat_ai.ui.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.stonechat_ai.R
import com.example.stonechat_ai.domain.model.CustomModel
import com.example.stonechat_ai.domain.model.ModelInfo
import com.example.stonechat_ai.domain.model.ModelSelection
import com.example.stonechat_ai.domain.model.ProviderInfo
import com.example.stonechat_ai.domain.model.ProviderProtocol
import com.example.stonechat_ai.ui.components.StonechatIcon
import com.example.stonechat_ai.ui.theme.StonechatAITheme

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

    BackHandler(enabled = pending != null) {
        pending = null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surface,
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
            ModelPickerContent(
                providers = providers,
                selection = selection,
                query = query,
                expandedProviders = expandedProviders,
                onQueryChange = { query = it },
                onDismiss = onDismiss,
                onToggleProvider = { providerId ->
                    expandedProviders = if (providerId in expandedProviders) {
                        expandedProviders - providerId
                    } else {
                        expandedProviders + providerId
                    }
                },
                onModelClick = { provider, model ->
                    effort = model.reasoningEfforts.firstOrNull { it.equals("medium", true) }
                        ?: if (model.reasoning) "on" else null
                    pending = provider to model
                },
                onAddCustom = { customProvider = it },
                onManageProviders = onManageProviders,
            )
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
private fun ModelPickerContent(
    providers: List<ProviderInfo>,
    selection: ModelSelection?,
    query: String,
    expandedProviders: List<String>,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onToggleProvider: (String) -> Unit,
    onModelClick: (ProviderInfo, ModelInfo) -> Unit,
    onAddCustom: (ProviderInfo) -> Unit,
    onManageProviders: () -> Unit,
) {
    val trimmedQuery = query.trim()
    val searchActive = trimmedQuery.isNotEmpty()
    val totalModels = providers.sumOf { it.models.size }
    val matchingProviders = providers.mapNotNull { provider ->
        val providerMatches = searchActive &&
            (provider.name.contains(trimmedQuery, true) || provider.id.contains(trimmedQuery, true))
        val matchingModels = when {
            !searchActive || providerMatches -> provider.models
            else -> provider.models.filter {
                it.name.contains(trimmedQuery, true) || it.id.contains(trimmedQuery, true)
            }
        }
        if (matchingModels.isEmpty() && !providerMatches) null else provider to matchingModels
    }
    val selectedProvider = providers.firstOrNull { it.id == selection?.providerId }
    val selectedModel = selectedProvider?.models?.firstOrNull { it.id == selection?.modelId }
    val listState = rememberLazyListState()

    LaunchedEffect(trimmedQuery) {
        if (providers.isNotEmpty()) listState.scrollToItem(0)
    }

    Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    StonechatIcon(
                        R.drawable.ic_assistant,
                        null,
                        Modifier.size(25.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    "Choose a model",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (providers.isEmpty()) {
                        "Connect a provider to get started"
                    } else {
                        "${providers.size} ${if (providers.size == 1) "provider" else "providers"} • " +
                            "$totalModels ${if (totalModels == 1) "model" else "models"} available"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalIconButton(
                onClick = onDismiss,
                modifier = Modifier.size(40.dp),
            ) {
                StonechatIcon(R.drawable.ic_close, "Close model picker", Modifier.size(18.dp))
            }
        }

        if (providers.isEmpty()) {
            EmptyProviders(
                onManageProviders = onManageProviders,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            return@Column
        }

        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            placeholder = { Text("Search models or providers") },
            leadingIcon = { StonechatIcon(R.drawable.ic_search, null) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        StonechatIcon(R.drawable.ic_close, "Clear search")
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(26.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!searchActive && selectedProvider != null && selectedModel != null) {
                item(key = "current-model") {
                    CurrentModelCard(
                        provider = selectedProvider,
                        model = selectedModel,
                        reasoningEffort = selection?.reasoningEffort,
                        onClick = { onModelClick(selectedProvider, selectedModel) },
                    )
                }
            }

            if (matchingProviders.isEmpty()) {
                item(key = "no-results") {
                    NoMatchingModels(
                        query = trimmedQuery,
                        onClear = { onQueryChange("") },
                        modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
                    )
                }
            }

            matchingProviders.forEach { (provider, matchingModels) ->
                val expanded = searchActive || provider.id in expandedProviders
                item(key = "provider-${provider.id}") {
                    ProviderHeader(
                        provider = provider,
                        modelCount = matchingModels.size,
                        expanded = expanded,
                        containsSelection = selection?.providerId == provider.id,
                        showToggle = !searchActive,
                        onToggle = { onToggleProvider(provider.id) },
                    )
                }
                if (expanded) {
                    matchingModels.forEach { model ->
                        item(key = "model-${provider.id}-${model.id}") {
                            ModelRow(
                                model = model,
                                selected = selection?.providerId == provider.id && selection.modelId == model.id,
                                onClick = { onModelClick(provider, model) },
                            )
                        }
                    }
                    if (matchingModels.isEmpty()) {
                        item(key = "no-models-${provider.id}") {
                            Text(
                                "No models listed for this provider.",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item(key = "custom-${provider.id}") {
                        FilledTonalButton(
                            onClick = { onAddCustom(provider) },
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp).height(48.dp),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            StonechatIcon(R.drawable.ic_add, null, Modifier.size(18.dp))
                            Text("Add custom model", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    item(key = "section-end-${provider.id}") {
                        Box(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrentModelCard(
    provider: ProviderInfo,
    model: ModelInfo,
    reasoningEffort: String?,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    StonechatIcon(
                        R.drawable.ic_assistant,
                        null,
                        Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "CURRENT MODEL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                )
                Text(
                    model.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        append(provider.name)
                        reasoningEffort?.let { append(" • $it") }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StonechatIcon(
                R.drawable.ic_expand_more,
                "Adjust current model",
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun ProviderHeader(
    provider: ProviderInfo,
    modelCount: Int,
    expanded: Boolean,
    containsSelection: Boolean,
    showToggle: Boolean,
    onToggle: () -> Unit,
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(16.dp),
                color = if (containsSelection) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    StonechatIcon(
                        R.drawable.ic_key,
                        null,
                        Modifier.size(21.dp),
                        tint = if (containsSelection) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    provider.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        append("$modelCount ${if (modelCount == 1) "model" else "models"}")
                        if (containsSelection) append(" • Current")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showToggle) {
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        StonechatIcon(
                            if (expanded) R.drawable.ic_expand_more else R.drawable.ic_chevron_right,
                            if (expanded) "Collapse ${provider.name}" else "Expand ${provider.name}",
                            Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
    val shape = RoundedCornerShape(24.dp)
    val color = if (containsSelection) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    if (showToggle) {
        Surface(
            onClick = onToggle,
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = color,
            content = content,
        )
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = color,
            content = content,
        )
    }
}

@Composable
private fun ModelRow(
    model: ModelInfo,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val capabilities = buildList {
        if (model.custom) add("Custom")
        if (model.reasoning) add("Reasoning")
        if (model.supportsImages) add("Images")
        if (model.supportsVideo) add("Video")
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(38.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    StonechatIcon(
                        R.drawable.ic_assistant,
                        null,
                        Modifier.size(19.dp),
                        tint = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    model.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (model.id != model.name) {
                    Text(
                        model.id,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (capabilities.isNotEmpty()) {
                    Text(
                        capabilities.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) secondaryColor else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (selected) {
                Surface(
                    modifier = Modifier.size(30.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        StonechatIcon(
                            R.drawable.ic_check,
                            "Selected",
                            Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            } else {
                StonechatIcon(
                    R.drawable.ic_chevron_right,
                    "Configure ${model.name}",
                    Modifier.size(18.dp),
                    tint = secondaryColor,
                )
            }
        }
    }
}

@Composable
private fun NoMatchingModels(
    query: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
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
        Text("No models found", style = MaterialTheme.typography.titleMedium)
        Text(
            "Nothing matches “$query”. Try a model name, ID, or provider.",
            modifier = Modifier.padding(horizontal = 24.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onClear) {
            StonechatIcon(R.drawable.ic_close, null, Modifier.size(17.dp))
            Text("Clear search", modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun EmptyProviders(
    onManageProviders: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(68.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                StonechatIcon(
                    R.drawable.ic_key,
                    null,
                    Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Text(
            "No providers connected",
            modifier = Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            "Connect a model provider to browse its models and start chatting.",
            modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onManageProviders,
            modifier = Modifier.height(48.dp),
        ) {
            Text("Connect a provider")
        }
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
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledTonalIconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp),
            ) {
                StonechatIcon(R.drawable.ic_arrow_back, "Back to all models")
            }
            Column(Modifier.weight(1f).padding(top = 2.dp)) {
                Text(
                    "MODEL SETTINGS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    model.name,
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    provider.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        StonechatIcon(
                            R.drawable.ic_assistant,
                            null,
                            Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Model ID",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        model.id,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (model.custom) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            "Custom",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(15.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            StonechatIcon(
                                if (model.reasoning) R.drawable.ic_reasoning else R.drawable.ic_check,
                                null,
                                Modifier.size(21.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (model.reasoning) "Reasoning mode" else "Fixed reasoning",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            if (model.reasoning) {
                                "Choose how deeply the model should think before responding."
                            } else {
                                "This model does not advertise configurable reasoning modes."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (model.reasoning) {
                    val modes = buildList {
                        add("on")
                        if (model.reasoningToggle) add("off")
                        addAll(model.reasoningEfforts)
                    }.distinct()
                    FlowRow(
                        modifier = Modifier.padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        modes.forEach { mode ->
                            val selected = effort == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onEffort(mode) },
                                label = { Text(reasoningModeLabel(mode)) },
                                leadingIcon = if (selected) {
                                    {
                                        StonechatIcon(
                                            R.drawable.ic_check,
                                            null,
                                            Modifier.size(16.dp),
                                        )
                                    }
                                } else null,
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(52.dp),
            shape = RoundedCornerShape(20.dp),
        ) {
            Text("Use this model")
        }
    }
}

private fun reasoningModeLabel(mode: String): String = when (mode.lowercase()) {
    "xhigh", "x-high" -> "Extra high"
    else -> mode.replaceFirstChar { it.uppercase() }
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
        icon = {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    StonechatIcon(
                        R.drawable.ic_add,
                        null,
                        Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        },
        title = { Text("Add custom model") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Use the exact model ID expected by ${provider.name}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = id,
                    onValueChange = { id = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Exact model ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Display name (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                )
                Text(
                    "Capabilities",
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CapabilityChip("Image input", images) { images = it }
                    CapabilityChip("Video input", video) { video = it }
                    CapabilityChip("Reasoning modes", reasoning) { reasoning = it }
                    CapabilityChip("Web tool calls", tools) { tools = it }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = id.isNotBlank(),
                onClick = {
                    onAdd(
                        CustomModel(
                            providerId = provider.id,
                            modelId = id.trim(),
                            displayName = name.trim().ifBlank { id.trim() },
                            supportsImages = images,
                            supportsVideo = video,
                            reasoning = reasoning,
                            toolCall = tools,
                        ),
                    )
                },
            ) { Text("Add model") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CapabilityChip(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    FilterChip(
        selected = checked,
        onClick = { onChange(!checked) },
        label = { Text(label) },
        leadingIcon = if (checked) {
            {
                StonechatIcon(R.drawable.ic_check, null, Modifier.size(16.dp))
            }
        } else null,
    )
}

private val previewProviders = listOf(
    ProviderInfo(
        id = "preview",
        name = "Preview AI",
        apiUrl = "https://example.com",
        protocol = ProviderProtocol.OPENAI,
        configured = true,
        models = listOf(
            ModelInfo(
                id = "preview-reasoner",
                name = "Preview Reasoner",
                attachment = true,
                reasoning = true,
                inputModalities = listOf("text", "image"),
                reasoningEfforts = listOf("low", "medium", "high"),
                reasoningToggle = true,
            ),
            ModelInfo(id = "preview-fast", name = "Preview Fast", toolCall = true),
            ModelInfo(
                id = "preview-video",
                name = "Preview Video",
                attachment = true,
                inputModalities = listOf("text", "image", "video"),
            ),
        ),
    ),
)

@Preview(showBackground = true, widthDp = 400, heightDp = 800)
@Composable
private fun ModelPickerPreview() {
    StonechatAITheme {
        Surface(Modifier.fillMaxHeight(), color = MaterialTheme.colorScheme.surface) {
            ModelPickerContent(
                providers = previewProviders,
                selection = ModelSelection("preview", "preview-reasoner", "Preview Reasoner", "medium"),
                query = "",
                expandedProviders = listOf("preview"),
                onQueryChange = {},
                onDismiss = {},
                onToggleProvider = {},
                onModelClick = { _, _ -> },
                onAddCustom = {},
                onManageProviders = {},
            )
        }
    }
}
