@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.stonechat_ai.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import com.example.stonechat_ai.R
import com.example.stonechat_ai.domain.model.Conversation
import com.example.stonechat_ai.domain.model.MessageRole
import com.example.stonechat_ai.ui.components.AttachmentRow
import com.example.stonechat_ai.ui.components.MessageItem
import com.example.stonechat_ai.ui.components.StonechatIcon
import com.example.stonechat_ai.ui.components.ToolActivityGroup
import com.example.stonechat_ai.ui.theme.StonechatAITheme
import kotlinx.coroutines.launch

@Composable
fun ChatRoute(
    onOpenConversation: (String?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProviders: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.navigationEvent.collect { id ->
            onOpenConversation(if (id == ChatViewModel.NEW_CONVERSATION) null else id)
        }
    }
    ChatScreen(
        state = state,
        onInput = viewModel::updateInput,
        onAttachments = viewModel::addAttachments,
        onRemoveAttachment = viewModel::removeAttachment,
        onSend = viewModel::send,
        onStop = viewModel::stop,
        onSelectModel = viewModel::selectModel,
        onAddCustomModel = viewModel::addCustomModel,
        onRegenerate = viewModel::regenerate,
        onEdit = viewModel::editMessage,
        onOpenConversation = onOpenConversation,
        onDeleteConversation = viewModel::deleteConversation,
        onOpenSettings = onOpenSettings,
        onOpenProviders = onOpenProviders,
        onErrorShown = viewModel::errorShown,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    state: ChatUiState,
    onInput: (String) -> Unit,
    onAttachments: (List<android.net.Uri>) -> Unit,
    onRemoveAttachment: (com.example.stonechat_ai.domain.model.Attachment) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onSelectModel: (com.example.stonechat_ai.domain.model.ModelSelection) -> Unit,
    onAddCustomModel: (com.example.stonechat_ai.domain.model.CustomModel) -> Unit,
    onRegenerate: (String) -> Unit,
    onEdit: (String, String) -> Unit,
    onOpenConversation: (String?) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProviders: () -> Unit,
    onErrorShown: () -> Unit,
) {
    val expanded = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var modelPicker by rememberSaveable { mutableStateOf(false) }
    var composerFocusRequest by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        state.error?.let {
            snackbar.showSnackbar(it)
            onErrorShown()
        }
    }
    val openConversation: (String?) -> Unit = { id ->
        onOpenConversation(id)
        if (!expanded) scope.launch { drawerState.close() }
    }
    val drawerContent: @Composable () -> Unit = {
        ConversationDrawer(
            conversations = state.conversations,
            selectedId = state.conversationId,
            onNew = { openConversation(null) },
            onSelect = { openConversation(it) },
            onDelete = onDeleteConversation,
            onSettings = {
                onOpenSettings()
                if (!expanded) scope.launch { drawerState.close() }
            },
        )
    }
    val chatContent = @Composable {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        if (!expanded) {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                StonechatIcon(R.drawable.ic_menu, "Recent chats")
                            }
                        }
                    },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                state.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            ModelSelectionButton(
                                label = state.selection?.let { selection ->
                                    selection.modelName + selection.reasoningEffort?.let { " • $it" }.orEmpty()
                                } ?: "Choose model",
                                onClick = { modelPicker = true },
                            )
                        }
                    },
                    actions = {
                        FilledTonalIconButton(
                            onClick = { onOpenConversation(null) },
                            modifier = Modifier.padding(end = 8.dp),
                        ) {
                            StonechatIcon(R.drawable.ic_add, "New chat")
                        }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    if (state.messages.isEmpty()) {
                        EmptyChat(
                            hasProvider = state.providers.isNotEmpty(),
                            hasModel = state.selection != null,
                            onChooseModel = { modelPicker = true },
                            onConnect = onOpenProviders,
                            onSuggestion = {
                                onInput(it)
                                composerFocusRequest++
                            },
                            modifier = Modifier.align(Alignment.Center),
                        )
                    } else {
                        MessageList(
                            state = state,
                            onRegenerate = onRegenerate,
                            onEdit = onEdit,
                            modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth(),
                        )
                    }
                }
                Composer(
                    state = state,
                    onInput = onInput,
                    onAttachments = onAttachments,
                    onRemoveAttachment = onRemoveAttachment,
                    onSend = onSend,
                    onStop = onStop,
                    focusRequest = composerFocusRequest,
                    modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 900.dp).fillMaxWidth(),
                )
            }
        }
    }

    if (expanded) {
        PermanentNavigationDrawer(
            drawerContent = { PermanentDrawerSheet(Modifier.width(304.dp)) { drawerContent() } },
            content = chatContent,
        )
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = { ModalDrawerSheet(Modifier.width(304.dp)) { drawerContent() } },
            content = chatContent,
        )
    }

    if (modelPicker) {
        ModelPicker(
            providers = state.providers,
            selection = state.selection,
            onSelect = onSelectModel,
            onAddCustom = onAddCustomModel,
            onManageProviders = {
                modelPicker = false
                onOpenProviders()
            },
            onDismiss = { modelPicker = false },
        )
    }
}

@Composable
private fun ModelSelectionButton(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        StonechatIcon(
            R.drawable.ic_expand_more,
            null,
            Modifier.padding(start = 2.dp).size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ConversationDrawer(
    conversations: List<Conversation>,
    selectedId: String?,
    onNew: () -> Unit,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onSettings: () -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<Conversation?>(null) }
    Column(Modifier.fillMaxHeight().padding(horizontal = 12.dp, vertical = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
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
                        Modifier.size(27.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Stonechat AI", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Your models. Your conversations.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Button(
            onClick = onNew,
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).height(50.dp),
            shape = RoundedCornerShape(20.dp),
        ) {
            StonechatIcon(R.drawable.ic_add, null, Modifier.size(20.dp))
            Text("New chat", modifier = Modifier.padding(start = 8.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Recent chats",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (conversations.isNotEmpty()) {
                Text(
                    conversations.size.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(conversations, key = { it.id }) { conversation ->
                val selected = conversation.id == selectedId
                DrawerRow(
                    label = conversation.title,
                    icon = R.drawable.ic_chat,
                    selected = selected,
                    onClick = { onSelect(conversation.id) },
                    trailing = {
                        IconButton(
                            onClick = { pendingDelete = conversation },
                            modifier = Modifier.size(40.dp),
                        ) {
                            StonechatIcon(
                                R.drawable.ic_delete,
                                "Delete ${conversation.title}",
                                Modifier.size(18.dp),
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    },
                )
            }
            if (conversations.isEmpty()) {
                item {
                    Text(
                        "Your conversations will appear here.",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        DrawerRow(
            label = "Settings",
            icon = R.drawable.ic_settings,
            selected = false,
            onClick = onSettings,
        )
    }
    pendingDelete?.let { conversation ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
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
            title = { Text("Delete chat?") },
            text = {
                Text("“${conversation.title}” and its messages will be removed from this device.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(conversation.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DrawerRow(
    label: String,
    icon: Int,
    selected: Boolean,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(start = 14.dp, end = if (trailing != null) 4.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StonechatIcon(
                icon,
                null,
                Modifier.size(20.dp),
                tint = if (selected) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                label,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
            )
            trailing?.invoke()
        }
    }
}

@Composable
private fun MessageList(
    state: ChatUiState,
    onRegenerate: (String) -> Unit,
    onEdit: (String, String) -> Unit,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val messages = state.messages
    val entries = remember(messages) { buildChatEntries(messages) }
    val last = messages.lastOrNull()
    LaunchedEffect(last?.id) {
        if (entries.isNotEmpty()) listState.scrollToItem(0)
    }
    LaunchedEffect(last?.content?.length, last?.reasoning?.length) {
        if (entries.isNotEmpty() &&
            listState.firstVisibleItemIndex == 0 &&
            listState.firstVisibleItemScrollOffset == 0
        ) {
            listState.scrollToItem(0)
        }
    }
    val lastAssistantId = entries.asReversed()
        .filterIsInstance<ChatEntry.Message>()
        .firstOrNull { it.message.role == MessageRole.ASSISTANT }
        ?.message?.id
    LazyColumn(
        state = listState,
        reverseLayout = true,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(entries.asReversed(), key = { it.key }) { entry ->
            when (entry) {
                is ChatEntry.Message -> MessageItem(
                    message = entry.message,
                    isLastAssistant = entry.message.id == lastAssistantId,
                    generating = state.generating,
                    onRegenerate = onRegenerate,
                    onEdit = onEdit,
                )
                is ChatEntry.ToolRun -> ToolActivityGroup(entry.messages)
            }
        }
    }
}

@Composable
private fun Composer(
    state: ChatUiState,
    onInput: (String) -> Unit,
    onAttachments: (List<android.net.Uri>) -> Unit,
    onRemoveAttachment: (com.example.stonechat_ai.domain.model.Attachment) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    focusRequest: Int,
    modifier: Modifier,
) {
    val model = state.providers.firstOrNull { it.id == state.selection?.providerId }
        ?.models?.firstOrNull { it.id == state.selection?.modelId }
    val mediaEnabled = model?.supportsImages == true || model?.supportsVideo == true
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(8)) { uris ->
        onAttachments(uris)
    }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    Surface(
        modifier = modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 1.dp,
    ) {
        Column(Modifier.padding(6.dp)) {
            if (state.attachments.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    AttachmentRow(state.attachments, onRemoveAttachment)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilledTonalIconButton(
                    enabled = mediaEnabled && !state.importingAttachments && !state.generating,
                    onClick = {
                        val mediaType = when {
                            model?.supportsImages == true && model.supportsVideo ->
                                ActivityResultContracts.PickVisualMedia.ImageAndVideo
                            model?.supportsVideo == true -> ActivityResultContracts.PickVisualMedia.VideoOnly
                            else -> ActivityResultContracts.PickVisualMedia.ImageOnly
                        }
                        picker.launch(PickVisualMediaRequest(mediaType))
                    },
                    modifier = Modifier.padding(bottom = 4.dp).size(48.dp),
                    shape = CircleShape,
                ) {
                    if (state.importingAttachments) {
                        LoadingIndicator(Modifier.size(24.dp))
                    } else {
                        StonechatIcon(
                            R.drawable.ic_attach,
                            if (mediaEnabled) "Attach images or video" else "The selected model does not support attachments",
                            Modifier.size(22.dp),
                        )
                    }
                }
                TextField(
                    value = state.input,
                    onValueChange = onInput,
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                    placeholder = { Text("Message Stonechat") },
                    minLines = 1,
                    maxLines = 6,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                )
                if (state.generating) {
                    FilledIconButton(
                        onClick = onStop,
                        modifier = Modifier.padding(bottom = 4.dp).size(48.dp),
                        shape = CircleShape,
                    ) {
                        StonechatIcon(R.drawable.ic_stop, "Stop generating", Modifier.size(22.dp))
                    }
                } else {
                    FilledIconButton(
                        enabled = !state.busy && !state.importingAttachments &&
                            (state.input.isNotBlank() || state.attachments.isNotEmpty()),
                        onClick = onSend,
                        modifier = Modifier.padding(bottom = 4.dp).size(48.dp),
                        shape = CircleShape,
                    ) {
                        StonechatIcon(R.drawable.ic_send, "Send", Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

private data class PromptSuggestion(
    val title: String,
    val prompt: String,
    val icon: Int,
)

@Composable
private fun EmptyChat(
    hasProvider: Boolean,
    hasModel: Boolean,
    onChooseModel: () -> Unit,
    onConnect: () -> Unit,
    onSuggestion: (String) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.widthIn(max = 700.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                StonechatIcon(
                    R.drawable.ic_assistant,
                    null,
                    Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Text(
            when {
                !hasProvider -> "Welcome to Stonechat"
                !hasModel -> "Pick your model"
                else -> "How can I help?"
            },
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            when {
                !hasProvider -> "Connect a model provider to get started. Your keys stay encrypted on this device."
                !hasModel -> "Choose any configured model and make this conversation your own."
                else -> "Start with an idea, or write your own message below."
            },
            modifier = Modifier.widthIn(max = 480.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (!hasModel) {
            Button(
                onClick = if (hasProvider) onChooseModel else onConnect,
                modifier = Modifier.padding(top = 4.dp).height(48.dp),
            ) {
                Text(if (hasProvider) "Choose model" else "Connect provider")
            }
        } else {
            val suggestions = listOf(
                PromptSuggestion("Brainstorm", "Help me brainstorm creative ideas for ", R.drawable.ic_edit),
                PromptSuggestion("Explain a topic", "Explain a complex topic to me in simple terms: ", R.drawable.ic_reasoning),
                PromptSuggestion("Make a plan", "Help me make a practical step-by-step plan for ", R.drawable.ic_check),
                PromptSuggestion("Explore the web", "Help me research and summarize the latest information about ", R.drawable.ic_language),
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                suggestions.chunked(2).forEach { rowSuggestions ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowSuggestions.forEach { suggestion ->
                            SuggestionCard(
                                suggestion = suggestion,
                                onClick = { onSuggestion(suggestion.prompt) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                        if (rowSuggestions.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionCard(
    suggestion: PromptSuggestion,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StonechatIcon(
                suggestion.icon,
                null,
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                suggestion.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun ChatPreview() {
    StonechatAITheme {
        ChatScreen(
            state = ChatUiState(input = "Hello"),
            onInput = {}, onAttachments = {}, onRemoveAttachment = {}, onSend = {}, onStop = {},
            onSelectModel = {}, onAddCustomModel = {}, onRegenerate = { _ -> }, onEdit = { _, _ -> },
            onOpenConversation = {}, onDeleteConversation = {}, onOpenSettings = {}, onOpenProviders = {}, onErrorShown = {},
        )
    }
}
