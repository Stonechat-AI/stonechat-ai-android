package com.example.stonechat_ai.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import com.example.stonechat_ai.R
import com.example.stonechat_ai.domain.model.Conversation
import com.example.stonechat_ai.ui.components.AttachmentRow
import com.example.stonechat_ai.ui.components.MessageItem
import com.example.stonechat_ai.ui.components.StonechatIcon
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
                        Column {
                            Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton(
                                onClick = { modelPicker = true },
                                modifier = Modifier.padding(0.dp),
                            ) {
                                Text(
                                    state.selection?.let { "${it.modelName}${it.reasoningEffort?.let { effort -> " • $effort" } ?: ""}" }
                                        ?: "Choose model",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                StonechatIcon(R.drawable.ic_expand_more, null, Modifier.size(18.dp))
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { onOpenConversation(null) }) {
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
                            onChooseModel = { modelPicker = true },
                            onConnect = onOpenProviders,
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
                    modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 900.dp).fillMaxWidth(),
                )
            }
        }
    }

    if (expanded) {
        PermanentNavigationDrawer(
            drawerContent = { PermanentDrawerSheet(Modifier.width(300.dp)) { drawerContent() } },
            content = chatContent,
        )
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = { ModalDrawerSheet(Modifier.width(300.dp)) { drawerContent() } },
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
private fun ConversationDrawer(
    conversations: List<Conversation>,
    selectedId: String?,
    onNew: () -> Unit,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onSettings: () -> Unit,
) {
    Column(Modifier.fillMaxHeight().padding(horizontal = 12.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
            StonechatIcon(R.drawable.ic_assistant, null)
            Text("Stonechat", Modifier.padding(start = 10.dp).weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
            StonechatIcon(R.drawable.ic_add, null)
            Text(" New chat", modifier = Modifier.padding(start = 4.dp))
        }
        Text("Recent", modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
        LazyColumn(Modifier.weight(1f)) {
            items(conversations, key = { it.id }) { conversation ->
                NavigationDrawerItem(
                    label = { Text(conversation.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    selected = conversation.id == selectedId,
                    onClick = { onSelect(conversation.id) },
                    badge = {
                        IconButton(onClick = { onDelete(conversation.id) }, modifier = Modifier.size(28.dp)) {
                            StonechatIcon(R.drawable.ic_delete, "Delete ${conversation.title}", Modifier.size(16.dp))
                        }
                    },
                )
            }
        }
        NavigationDrawerItem(
            label = { Text("Settings") },
            icon = { StonechatIcon(R.drawable.ic_settings, null) },
            selected = false,
            onClick = onSettings,
        )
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
    val last = state.messages.lastOrNull()
    LaunchedEffect(state.messages.size, last?.content?.length, last?.reasoning?.length) {
        if (state.messages.isNotEmpty()) listState.scrollToItem(state.messages.lastIndex)
    }
    val lastAssistantId = state.messages.lastOrNull { it.role == com.example.stonechat_ai.domain.model.MessageRole.ASSISTANT }?.id
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(state.messages, key = { it.id }) { message ->
            MessageItem(
                message = message,
                isLastAssistant = message.id == lastAssistantId,
                generating = state.generating,
                onRegenerate = onRegenerate,
                onEdit = onEdit,
            )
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
    modifier: Modifier,
) {
    val model = state.providers.firstOrNull { it.id == state.selection?.providerId }
        ?.models?.firstOrNull { it.id == state.selection?.modelId }
    val mediaEnabled = model?.supportsImages == true || model?.supportsVideo == true
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(8)) { uris ->
        onAttachments(uris)
    }
    Surface(tonalElevation = 2.dp) {
        Column(modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (state.attachments.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    AttachmentRow(state.attachments)
                    state.attachments.forEach { attachment ->
                        TextButton(onClick = { onRemoveAttachment(attachment) }) { Text("Remove ${attachment.fileName}", maxLines = 1) }
                    }
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                IconButton(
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
                ) {
                    if (state.importingAttachments) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else StonechatIcon(R.drawable.ic_attach, if (mediaEnabled) "Attach images or video" else "The selected model does not support attachments")
                }
                OutlinedTextField(
                    value = state.input,
                    onValueChange = onInput,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Message Stonechat") },
                    minLines = 1,
                    maxLines = 6,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                )
                Spacer(Modifier.width(6.dp))
                if (state.generating) {
                    IconButton(onClick = onStop) { StonechatIcon(R.drawable.ic_stop, "Stop generating") }
                } else {
                    IconButton(
                        enabled = !state.busy && !state.importingAttachments && (state.input.isNotBlank() || state.attachments.isNotEmpty()),
                        onClick = onSend,
                    ) { StonechatIcon(R.drawable.ic_send, "Send") }
                }
            }
        }
    }
}

@Composable
private fun EmptyChat(hasProvider: Boolean, onChooseModel: () -> Unit, onConnect: () -> Unit, modifier: Modifier) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StonechatIcon(R.drawable.ic_assistant, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text("How can I help?", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (hasProvider) "Choose a model, then start a conversation." else "Connect a model provider to get started. Your keys stay encrypted on this device.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = if (hasProvider) onChooseModel else onConnect) {
            Text(if (hasProvider) "Choose model" else "Connect provider")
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
