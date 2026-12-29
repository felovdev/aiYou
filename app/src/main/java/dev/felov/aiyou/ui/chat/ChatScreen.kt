package dev.felov.aiyou.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.felov.aiyou.R
import dev.felov.aiyou.domain.model.Chat
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.MessageRole
import dev.felov.aiyou.ui.adaptive.ChatContentMaxWidth
import dev.felov.aiyou.ui.adaptive.rememberAdaptiveChatLayout
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Экран чата. На телефонах список диалогов открывается в ModalNavigationDrawer,
 * на планшетах и в широких окнах он всегда виден как отдельная левая панель,
 * а область диалога занимает оставшееся место.
 */
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    modelName: String,
    needsApiKey: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val adaptiveLayout = rememberAdaptiveChatLayout()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusRequester = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current
    var pendingDelete by remember { mutableStateOf<Chat?>(null) }

    fun copyText(text: String) {
        clipboard.setText(AnnotatedString(text))
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = "Скопировано",
                duration = SnackbarDuration.Short,
            )
        }
    }

    // На телефоне ждём закрытия Drawer, чтобы при возврате из настроек
    // меню не открылось снова. На планшете Drawer не используется.
    val openSettings: () -> Unit = {
        if (adaptiveLayout.useTwoPane) {
            onOpenSettings()
        } else {
            scope.launch {
                drawerState.close()
                onOpenSettings()
            }
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage
        if (message != null) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            viewModel.onErrorConsumed()
        }
    }

    val selectChat: (String) -> Unit = { chatId ->
        viewModel.selectChat(chatId)
        if (!adaptiveLayout.useTwoPane) {
            scope.launch { drawerState.close() }
        }
    }
    val startNewChat: () -> Unit = {
        if (!adaptiveLayout.useTwoPane) {
            scope.launch { drawerState.close() }
        }
        viewModel.newChat()
    }
    val requestDelete: (Chat) -> Unit = { chat -> pendingDelete = chat }
    val handleCopy: (String) -> Unit = { text -> copyText(text) }
    val suggestionClick: (String) -> Unit = { prompt ->
        viewModel.onInputChange(prompt)
        focusRequester.requestFocus()
    }

    if (adaptiveLayout.useTwoPane) {
        Row(modifier = modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .width(adaptiveLayout.paneWidth)
                    .fillMaxHeight(),
            ) {
                ChatDrawerContent(
                    chats = uiState.filteredChats,
                    activeChatId = uiState.activeChatId,
                    searchQuery = uiState.searchQuery,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onNewChat = startNewChat,
                    onSelectChat = selectChat,
                    onDeleteRequest = requestDelete,
                    onOpenSettings = openSettings,
                    onCloseDrawer = {},
                    showCloseButton = false,
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.Start,
                        ),
                    ),
                )
            }
            VerticalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
            ChatPane(
                uiState = uiState,
                modelName = modelName,
                needsApiKey = needsApiKey,
                snackbarHostState = snackbarHostState,
                focusRequester = focusRequester,
                showMenuButton = false,
                onOpenDrawer = {},
                onOpenSettings = openSettings,
                onNewChat = startNewChat,
                onInputChange = viewModel::onInputChange,
                onSend = viewModel::sendMessage,
                onStop = viewModel::stopGeneration,
                onRegenerate = viewModel::regenerate,
                onCopy = handleCopy,
                onSuggestionClick = suggestionClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = true,
            modifier = modifier.fillMaxSize(),
            drawerContent = {
                ChatDrawer(
                    chats = uiState.filteredChats,
                    activeChatId = uiState.activeChatId,
                    searchQuery = uiState.searchQuery,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onNewChat = startNewChat,
                    onSelectChat = selectChat,
                    onDeleteRequest = requestDelete,
                    onOpenSettings = openSettings,
                    onCloseDrawer = { scope.launch { drawerState.close() } },
                )
            },
        ) {
            ChatPane(
                uiState = uiState,
                modelName = modelName,
                needsApiKey = needsApiKey,
                snackbarHostState = snackbarHostState,
                focusRequester = focusRequester,
                showMenuButton = true,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onOpenSettings = openSettings,
                onNewChat = startNewChat,
                onInputChange = viewModel::onInputChange,
                onSend = viewModel::sendMessage,
                onStop = viewModel::stopGeneration,
                onRegenerate = viewModel::regenerate,
                onCopy = handleCopy,
                onSuggestionClick = suggestionClick,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    pendingDelete?.let { chat ->
        DeleteChatDialog(
            chat = chat,
            onConfirm = {
                viewModel.deleteChat(chat.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatPane(
    uiState: ChatUiState,
    modelName: String,
    needsApiKey: Boolean,
    snackbarHostState: SnackbarHostState,
    focusRequester: FocusRequester,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onNewChat: () -> Unit,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onRegenerate: (String) -> Unit,
    onCopy: (String) -> Unit,
    onSuggestionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    if (uiState.activeChatId == null && !uiState.isLoadingMessages) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.ic_sparkle),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "aiYou",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        Column {
                            Text(
                                text = uiState.activeTitle,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (modelName.isNotBlank()) {
                                Text(
                                    text = modelName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    if (showMenuButton) {
                        IconButton(onClick = onOpenDrawer) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Открыть меню чатов",
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onNewChat) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Новый чат",
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Настройки",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = {
            ChatInputBar(
                value = uiState.input,
                onValueChange = onInputChange,
                isStreaming = uiState.isStreaming,
                onSend = onSend,
                onStop = onStop,
                focusRequester = focusRequester,
            )
        },
        snackbarHost = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                SnackbarHost(hostState = snackbarHostState)
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = ChatContentMaxWidth)
                    .fillMaxWidth()
                    .fillMaxHeight(),
            ) {
                when {
                    uiState.isLoadingMessages -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                strokeWidth = 3.dp,
                            )
                        }
                    }

                    uiState.messages.isEmpty() && !uiState.isStreaming -> {
                        EmptyChatState(
                            needsApiKey = needsApiKey,
                            onOpenSettings = onOpenSettings,
                            onSuggestionClick = onSuggestionClick,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    else -> {
                        ChatMessageList(
                            messages = uiState.messages,
                            activeChatId = uiState.activeChatId,
                            isAnyStreaming = uiState.isStreaming,
                            onCopy = onCopy,
                            onRegenerate = onRegenerate,
                            onStop = onStop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteChatDialog(
    chat: Chat,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
            )
        },
        title = {
            Text(
                text = "Удалить чат?",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = "Чат «${chat.title}» и все его сообщения будут удалены " +
                    "без возможности восстановления.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text("Удалить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        },
    )
}

@Composable
private fun ChatMessageList(
    messages: List<ChatMessage>,
    activeChatId: String?,
    isAnyStreaming: Boolean,
    onCopy: (String) -> Unit,
    onRegenerate: (String) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reversedMessages = remember(messages) { messages.asReversed() }
    val listState = rememberLazyListState()
    var autoScroll by remember { mutableStateOf(true) }
    var previousCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeChatId) {
        if (reversedMessages.isNotEmpty()) listState.scrollToItem(0)
        autoScroll = true
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }
            .distinctUntilChanged()
            .collect { (index, offset) ->
                autoScroll = index == 0 && offset < 180
            }
    }

    LaunchedEffect(reversedMessages.size) {
        if (reversedMessages.size > previousCount && reversedMessages.isNotEmpty()) {
            autoScroll = true
            listState.animateScrollToItem(0)
        }
        previousCount = reversedMessages.size
    }

    val lastMessageLength = reversedMessages.firstOrNull()?.let { message ->
        message.content.length + message.reasoning.length
    } ?: 0
    LaunchedEffect(lastMessageLength, isAnyStreaming) {
        if (isAnyStreaming && autoScroll && reversedMessages.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    LazyColumn(
        state = listState,
        reverseLayout = true,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(
            items = reversedMessages,
            key = { _, message -> message.id },
        ) { index, message ->
            val isLastAssistant = index == 0 && message.role == MessageRole.ASSISTANT
            ChatMessageItem(
                message = message,
                isLastAssistant = isLastAssistant,
                isAnyStreaming = isAnyStreaming,
                onCopy = { onCopy(message.content) },
                onRegenerate = { onRegenerate(message.id) },
                onStop = onStop,
            )
        }
    }
}

