package dev.felov.aiyou.ui.chat

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.FileProvider
import dev.felov.aiyou.R
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.AppUpdateState
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.model.AssistantMessageStyle
import dev.felov.aiyou.domain.model.AttachmentLimits
import dev.felov.aiyou.domain.model.Chat
import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.MessageRole
import dev.felov.aiyou.ui.adaptive.ChatContentMaxWidth
import dev.felov.aiyou.ui.adaptive.rememberAdaptiveChatLayout
import dev.felov.aiyou.ui.update.UpdateBanner
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File

/**
 * Экран чата. На телефонах список диалогов открывается в ModalNavigationDrawer,
 * на планшетах и в широких окнах он всегда виден как отдельная левая панель.
 * В верхней панели можно быстро переключать API-профили.
 */
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    settings: AiSettings,
    onSelectProfile: (String) -> Unit,
    onOpenSettings: () -> Unit,
    updateState: AppUpdateState,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val adaptiveLayout = rememberAdaptiveChatLayout()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusRequester = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current
    val copiedLabel = stringResource(R.string.copied)
    val context = LocalContext.current
    val cameraUnavailableMessage = stringResource(R.string.error_camera_unavailable)
    var pendingDelete by remember { mutableStateOf<Chat?>(null) }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    val attachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addAttachments(uris.map { it.toString() })
        }
    }
    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(
            AttachmentLimits.MAX_FILES_PER_MESSAGE,
        ),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addAttachments(uris.map { it.toString() })
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        if (success) {
            cameraUri?.let { uri -> viewModel.addAttachments(listOf(uri.toString())) }
        }
    }

    fun copyText(text: String) {
        clipboard.setText(AnnotatedString(text))
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = copiedLabel,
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

    // При переходе в двухпанельный режим (поворот, разворачивание складного
    // устройства, изменение размера окна) модальный Drawer должен быть закрыт.
    LaunchedEffect(adaptiveLayout.useTwoPane) {
        if (adaptiveLayout.useTwoPane) {
            drawerState.close()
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
    val pickAttachments: () -> Unit = { showAttachmentMenu = true }

    fun launchGallery() {
        showAttachmentMenu = false
        runCatching {
            galleryPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
            )
        }
    }

    fun launchFiles() {
        showAttachmentMenu = false
        attachmentPicker.launch(arrayOf("*/*"))
    }

    fun launchCamera() {
        showAttachmentMenu = false
        val uri = createCameraOutputUri(context)
        if (uri == null) {
            scope.launch { snackbarHostState.showSnackbar(cameraUnavailableMessage) }
            return
        }
        cameraUri = uri
        if (runCatching { cameraLauncher.launch(uri) }.isFailure) {
            cameraUri = null
            scope.launch { snackbarHostState.showSnackbar(cameraUnavailableMessage) }
        }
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
                settings = settings,
                snackbarHostState = snackbarHostState,
                focusRequester = focusRequester,
                showMenuButton = false,
                onOpenDrawer = {},
                onOpenSettings = openSettings,
                onNewChat = startNewChat,
                onSelectProfile = onSelectProfile,
                onInputChange = viewModel::onInputChange,
                onSend = viewModel::sendMessage,
                onStop = viewModel::stopGeneration,
                onRegenerate = viewModel::regenerate,
                onCopy = handleCopy,
                onEdit = viewModel::startEditing,
                onRetry = viewModel::retryMessage,
                onSwitchVersion = viewModel::switchMessageVersion,
                onPickAttachments = pickAttachments,
                onRemoveAttachment = viewModel::removePendingAttachment,
                updateState = updateState,
                onDownloadUpdate = onDownloadUpdate,
                onInstallUpdate = onInstallUpdate,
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
                settings = settings,
                snackbarHostState = snackbarHostState,
                focusRequester = focusRequester,
                showMenuButton = true,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onOpenSettings = openSettings,
                onNewChat = startNewChat,
                onSelectProfile = onSelectProfile,
                onInputChange = viewModel::onInputChange,
                onSend = viewModel::sendMessage,
                onStop = viewModel::stopGeneration,
                onRegenerate = viewModel::regenerate,
                onCopy = handleCopy,
                onEdit = viewModel::startEditing,
                onRetry = viewModel::retryMessage,
                onSwitchVersion = viewModel::switchMessageVersion,
                onPickAttachments = pickAttachments,
                onRemoveAttachment = viewModel::removePendingAttachment,
                updateState = updateState,
                onDownloadUpdate = onDownloadUpdate,
                onInstallUpdate = onInstallUpdate,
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

    val editingMessage = uiState.editingMessageId?.let { id ->
        uiState.messages.firstOrNull { it.id == id }
    }
    if (editingMessage != null) {
        EditMessageDialog(
            draft = uiState.editDraft,
            canSave = uiState.editDraft.trim().isNotEmpty() || editingMessage.attachments.isNotEmpty(),
            onDraftChange = viewModel::onEditDraftChange,
            onConfirm = viewModel::saveEditing,
            onDismiss = viewModel::cancelEditing,
        )
    }

    if (showAttachmentMenu) {
        AttachmentSourceSheet(
            onDismiss = { showAttachmentMenu = false },
            onCamera = { launchCamera() },
            onGallery = { launchGallery() },
            onFile = { launchFiles() },
        )
    }
}

private fun createCameraOutputUri(context: Context): Uri? = runCatching {
    val directory = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(directory, "IMG_${System.currentTimeMillis()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachmentSourceSheet(
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onFile: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.attach_files),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
            )
            AttachmentSourceItem(
                icon = Icons.Rounded.PhotoCamera,
                label = stringResource(R.string.attach_camera),
                onClick = onCamera,
            )
            AttachmentSourceItem(
                icon = Icons.Rounded.PhotoLibrary,
                label = stringResource(R.string.attach_gallery),
                onClick = onGallery,
            )
            AttachmentSourceItem(
                icon = Icons.Rounded.AttachFile,
                label = stringResource(R.string.attach_file),
                onClick = onFile,
            )
        }
    }
}

@Composable
private fun AttachmentSourceItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatPane(
    uiState: ChatUiState,
    settings: AiSettings,
    snackbarHostState: SnackbarHostState,
    focusRequester: FocusRequester,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onNewChat: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onRegenerate: (String) -> Unit,
    onCopy: (String) -> Unit,
    onEdit: (String) -> Unit,
    onRetry: (String) -> Unit,
    onSwitchVersion: (String, Int) -> Unit,
    onPickAttachments: () -> Unit,
    onRemoveAttachment: (ChatAttachment) -> Unit,
    updateState: AppUpdateState,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var profileMenuExpanded by remember { mutableStateOf(false) }
    val activeProfile = settings.activeProfile

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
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
                            Text(
                                text = uiState.activeChat?.title?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.new_chat),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { profileMenuExpanded = true }
                                    .padding(end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = activeProfile?.let { profile ->
                                        listOf(profile.name, profile.model)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · ")
                                    } ?: stringResource(R.string.no_api_selected),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = stringResource(R.string.choose_api),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = profileMenuExpanded,
                                onDismissRequest = { profileMenuExpanded = false },
                            ) {
                                settings.profiles.forEach { profile ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = profile.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = profile.model,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        },
                                        onClick = {
                                            profileMenuExpanded = false
                                            onSelectProfile(profile.id)
                                        },
                                        leadingIcon = if (profile.id == activeProfile?.id) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }
                                if (settings.profiles.isNotEmpty()) {
                                    HorizontalDivider()
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.add_api_short)) },
                                    onClick = {
                                        profileMenuExpanded = false
                                        onOpenSettings()
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                        )
                                    },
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
                                contentDescription = stringResource(R.string.open_chat_menu),
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onNewChat) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.new_chat),
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.settings),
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
                pendingAttachments = uiState.pendingAttachments,
                isImportingAttachments = uiState.isImportingAttachments,
                isStreaming = uiState.isStreaming,
                onSend = onSend,
                onStop = onStop,
                onPickAttachments = onPickAttachments,
                onRemoveAttachment = onRemoveAttachment,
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
            Column(
                modifier = Modifier
                    .widthIn(max = ChatContentMaxWidth)
                    .fillMaxWidth()
                    .fillMaxHeight(),
            ) {
                when (updateState) {
                    is AppUpdateState.Available,
                    is AppUpdateState.Downloading,
                    is AppUpdateState.ReadyToInstall,
                    -> UpdateBanner(
                        state = updateState,
                        onDownload = onDownloadUpdate,
                        onInstall = onInstallUpdate,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )

                    else -> Unit
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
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
                        EmptyChatState(modifier = Modifier.fillMaxSize())
                    }

                    else -> {
                        ChatMessageList(
                            messages = uiState.messages,
                            activeChatId = uiState.activeChatId,
                            isAnyStreaming = uiState.isStreaming,
                            onCopy = onCopy,
                            onRegenerate = onRegenerate,
                            onStop = onStop,
                            onEdit = onEdit,
                            onRetry = onRetry,
                            onSwitchVersion = onSwitchVersion,
                            assistantStyle = settings.assistantStyle,
                            showAssistantAvatar = settings.showAssistantAvatar,
                            activeProfile = settings.activeProfile,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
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
    val displayTitle = chat.title.ifBlank { stringResource(R.string.new_chat) }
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
                text = stringResource(R.string.delete_chat_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.delete_chat_message, displayTitle),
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
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun EditMessageDialog(
    draft: String,
    canSave: Boolean,
    onDraftChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.edit_message_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.edit_message_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    minLines = 3,
                    maxLines = 8,
                )
                if (!canSave) {
                    Text(
                        text = stringResource(R.string.message_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = canSave,
            ) {
                Text(stringResource(R.string.save_and_send))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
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
    onEdit: (String) -> Unit,
    onRetry: (String) -> Unit,
    onSwitchVersion: (String, Int) -> Unit,
    assistantStyle: AssistantMessageStyle,
    showAssistantAvatar: Boolean,
    activeProfile: ApiProfile?,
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
                isLastMessage = index == 0,
                isAnyStreaming = isAnyStreaming,
                assistantStyle = assistantStyle,
                showAssistantAvatar = showAssistantAvatar,
                activeProfile = activeProfile,
                onCopy = { onCopy(message.content) },
                onRegenerate = { onRegenerate(message.id) },
                onStop = onStop,
                onEdit = { onEdit(message.id) },
                onRetry = { onRetry(message.id) },
                onSwitchVersion = { direction -> onSwitchVersion(message.id, direction) },
            )
        }
    }
}
