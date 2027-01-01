package dev.felov.aiyou.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.felov.aiyou.domain.model.AiErrorType
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.AiYouException
import dev.felov.aiyou.domain.model.AttachmentLimits
import dev.felov.aiyou.domain.model.Chat
import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.CompletionEvent
import dev.felov.aiyou.domain.model.MessageRole
import dev.felov.aiyou.domain.repository.SettingsRepository
import dev.felov.aiyou.domain.util.ApiProfileFallback
import dev.felov.aiyou.domain.usecase.DeleteChatUseCase
import dev.felov.aiyou.domain.usecase.DeletePendingAttachmentsUseCase
import dev.felov.aiyou.domain.usecase.EditMessageUseCase
import dev.felov.aiyou.domain.usecase.ImportAttachmentsUseCase
import dev.felov.aiyou.domain.usecase.ObserveChatsUseCase
import dev.felov.aiyou.domain.usecase.ObserveMessagesUseCase
import dev.felov.aiyou.domain.usecase.RegenerateResponseUseCase
import dev.felov.aiyou.domain.usecase.RetryUserMessageUseCase
import dev.felov.aiyou.domain.usecase.SendMessageUseCase
import dev.felov.aiyou.domain.usecase.StreamAssistantReplyUseCase
import dev.felov.aiyou.domain.usecase.SwitchMessageVersionUseCase
import dev.felov.aiyou.ui.i18n.UiMessageResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class ChatUiState(
    val chats: List<Chat> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val activeChatId: String? = null,
    val isLoadingMessages: Boolean = false,
    val searchQuery: String = "",
    val input: String = "",
    val pendingAttachments: List<ChatAttachment> = emptyList(),
    val isImportingAttachments: Boolean = false,
    val isStreaming: Boolean = false,
    val streamingMessageId: String? = null,
    val errorMessage: String? = null,
    val editingMessageId: String? = null,
    val editDraft: String = "",
) {
    val filteredChats: List<Chat>
        get() {
            val query = searchQuery.trim()
            if (query.isEmpty()) return chats
            return chats.filter { it.title.contains(query, ignoreCase = true) }
        }

    val activeChat: Chat?
        get() = activeChatId?.let { id -> chats.firstOrNull { it.id == id } }
}

class ChatViewModel(
    private val observeChats: ObserveChatsUseCase,
    private val observeMessages: ObserveMessagesUseCase,
    private val sendMessageUseCase: SendMessageUseCase,
    private val regenerateResponse: RegenerateResponseUseCase,
    private val retryUserMessage: RetryUserMessageUseCase,
    private val editMessage: EditMessageUseCase,
    private val switchMessageVersion: SwitchMessageVersionUseCase,
    private val streamAssistantReply: StreamAssistantReplyUseCase,
    private val deleteChatUseCase: DeleteChatUseCase,
    private val importAttachments: ImportAttachmentsUseCase,
    private val deletePendingAttachments: DeletePendingAttachmentsUseCase,
    private val settingsRepository: SettingsRepository,
    private val messageResolver: UiMessageResolver,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var messagesJob: Job? = null
    private var streamJob: Job? = null
    private var importJob: Job? = null
    private var pendingGeneration: Long = 0L
    private val conversationMutex = Mutex()

    init {
        viewModelScope.launch {
            observeChats().collect { chats ->
                _uiState.update { it.copy(chats = chats) }
            }
        }
    }

    fun onInputChange(value: String) {
        _uiState.update { it.copy(input = value) }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onErrorConsumed() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun selectChat(chatId: String) {
        if (chatId == _uiState.value.activeChatId) return
        viewModelScope.launch {
            conversationMutex.withLock {
                if (chatId == _uiState.value.activeChatId) return@withLock
                stopGenerationAndJoin()
                clearPendingAttachments()
                openChat(chatId, clearInput = true)
            }
        }
    }

    fun newChat() {
        viewModelScope.launch {
            conversationMutex.withLock {
                stopGenerationAndJoin()
                clearPendingAttachments()
                openChat(null, clearInput = true)
            }
        }
    }

    fun addAttachments(uris: List<String>) {
        if (uris.isEmpty() || importJob?.isActive == true) return
        val current = _uiState.value
        if (current.pendingAttachments.size + uris.size > AttachmentLimits.MAX_FILES_PER_MESSAGE) {
            val error = AiYouException(
                type = AiErrorType.ATTACHMENT_TOO_MANY,
                detail = AttachmentLimits.MAX_FILES_PER_MESSAGE.toString(),
            )
            _uiState.update { it.copy(errorMessage = messageResolver.resolve(error)) }
            return
        }

        val generation = pendingGeneration
        _uiState.update { it.copy(isImportingAttachments = true, errorMessage = null) }
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val myJob = currentCoroutineContext()[Job]
            try {
                val imported = importAttachments.invoke(uris)
                if (generation != pendingGeneration) {
                    runCatching { deletePendingAttachments.invoke(imported) }
                    return@launch
                }
                _uiState.update { state ->
                    state.copy(pendingAttachments = state.pendingAttachments + imported)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (generation == pendingGeneration) {
                    _uiState.update { it.copy(errorMessage = messageResolver.resolve(error)) }
                }
            } finally {
                if (importJob === myJob) {
                    importJob = null
                    _uiState.update { it.copy(isImportingAttachments = false) }
                }
            }
        }
        importJob = job
        job.start()
    }

    fun removePendingAttachment(attachment: ChatAttachment) {
        val exists = _uiState.value.pendingAttachments.any { it.id == attachment.id }
        if (!exists) return
        _uiState.update { state ->
            state.copy(pendingAttachments = state.pendingAttachments.filterNot { it.id == attachment.id })
        }
        viewModelScope.launch {
            runCatching { deletePendingAttachments.invoke(listOf(attachment)) }
        }
    }

    fun sendMessage() {
        val state = _uiState.value
        val text = state.input.trim()
        val attachments = state.pendingAttachments
        if (state.isStreaming || state.isImportingAttachments) return
        if (text.isEmpty() && attachments.isEmpty()) return
        if (settingsRepository.settings.value.activeProfile == null) {
            _uiState.update { it.copy(errorMessage = messageResolver.profileMissing()) }
            return
        }

        _uiState.update { it.copy(input = "", errorMessage = null) }
        viewModelScope.launch {
            conversationMutex.withLock {
                if (_uiState.value.isStreaming) {
                    _uiState.update { current ->
                        if (current.input.isBlank()) current.copy(input = text) else current
                    }
                    return@withLock
                }
                val chatId = _uiState.value.activeChatId
                try {
                    val result = sendMessageUseCase.invoke(chatId, text, attachments)
                    if (_uiState.value.activeChatId != result.chatId) {
                        openChat(result.chatId, clearInput = false)
                    }
                    val sentIds = attachments.map { it.id }.toSet()
                    _uiState.update { current ->
                        current.copy(
                            pendingAttachments = current.pendingAttachments.filterNot { it.id in sentIds },
                        )
                    }
                    startStreaming(result.chatId, result.assistantMessageId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update { current ->
                        current.copy(
                            errorMessage = messageResolver.resolve(error),
                            input = if (current.input.isBlank()) text else current.input,
                        )
                    }
                }
            }
        }
    }

    fun regenerate(assistantMessageId: String) {
        if (_uiState.value.isStreaming) return
        val initialChatId = _uiState.value.activeChatId ?: return
        if (settingsRepository.settings.value.activeProfile == null) {
            _uiState.update { it.copy(errorMessage = messageResolver.profileMissing()) }
            return
        }

        viewModelScope.launch {
            conversationMutex.withLock {
                if (_uiState.value.isStreaming) return@withLock
                if (_uiState.value.activeChatId != initialChatId) return@withLock
                stopGenerationAndJoin()
                try {
                    val newId = regenerateResponse(initialChatId, assistantMessageId)
                    if (newId == null) {
                        _uiState.update { it.copy(errorMessage = messageResolver.regenerateFailed()) }
                    } else {
                        startStreaming(initialChatId, newId)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update { it.copy(errorMessage = messageResolver.resolve(error)) }
                }
            }
        }
    }

    /**
     * Повторная отправка вопроса, на который ИИ не ответил (например, из-за
     * сетевой ошибки или 503). Сам вопрос не дублируется.
     */
    fun retryMessage(userMessageId: String) {
        if (_uiState.value.isStreaming) return
        val initialChatId = _uiState.value.activeChatId ?: return
        if (settingsRepository.settings.value.activeProfile == null) {
            _uiState.update { it.copy(errorMessage = messageResolver.profileMissing()) }
            return
        }

        viewModelScope.launch {
            conversationMutex.withLock {
                if (_uiState.value.isStreaming) return@withLock
                if (_uiState.value.activeChatId != initialChatId) return@withLock
                stopGenerationAndJoin()
                try {
                    val newId = retryUserMessage.invoke(initialChatId, userMessageId)
                    if (newId == null) {
                        _uiState.update { it.copy(errorMessage = messageResolver.retryFailed()) }
                    } else {
                        startStreaming(initialChatId, newId)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update { it.copy(errorMessage = messageResolver.resolve(error)) }
                }
            }
        }
    }

    fun startEditing(messageId: String) {
        if (_uiState.value.isStreaming) return
        val message = _uiState.value.messages.firstOrNull {
            it.id == messageId && it.role == MessageRole.USER
        } ?: return
        _uiState.update {
            it.copy(
                editingMessageId = message.id,
                editDraft = message.content,
                errorMessage = null,
            )
        }
    }

    fun onEditDraftChange(value: String) {
        if (_uiState.value.editingMessageId == null) return
        _uiState.update { it.copy(editDraft = value) }
    }

    fun cancelEditing() {
        _uiState.update { it.copy(editingMessageId = null, editDraft = "") }
    }

    fun saveEditing() {
        val state = _uiState.value
        val messageId = state.editingMessageId ?: return
        val chatId = state.activeChatId ?: return
        if (state.isStreaming) return
        val target = state.messages.firstOrNull { it.id == messageId } ?: run {
            cancelEditing()
            return
        }
        val newText = state.editDraft.trim()
        if (newText.isEmpty() && target.attachments.isEmpty()) return
        if (settingsRepository.settings.value.activeProfile == null) {
            _uiState.update { it.copy(errorMessage = messageResolver.profileMissing()) }
            return
        }

        _uiState.update { it.copy(editingMessageId = null, editDraft = "", errorMessage = null) }
        viewModelScope.launch {
            conversationMutex.withLock {
                if (_uiState.value.activeChatId != chatId) return@withLock
                try {
                    val assistantId = editMessage.invoke(chatId, messageId, newText)
                    if (assistantId == null) {
                        _uiState.update { it.copy(errorMessage = messageResolver.editFailed()) }
                    } else {
                        startStreaming(chatId, assistantId)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update { it.copy(errorMessage = messageResolver.resolve(error)) }
                }
            }
        }
    }

    fun switchMessageVersion(messageId: String, direction: Int) {
        if (_uiState.value.isStreaming || direction == 0) return
        val chatId = _uiState.value.activeChatId ?: return
        viewModelScope.launch {
            conversationMutex.withLock {
                if (_uiState.value.isStreaming) return@withLock
                if (_uiState.value.activeChatId != chatId) return@withLock
                try {
                    switchMessageVersion.invoke(chatId, messageId, direction)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update { it.copy(errorMessage = messageResolver.resolve(error)) }
                }
            }
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            conversationMutex.withLock {
                val wasActive = _uiState.value.activeChatId == chatId
                if (wasActive) {
                    stopGenerationAndJoin()
                    clearPendingAttachments()
                    openChat(null, clearInput = true)
                }
                try {
                    deleteChatUseCase(chatId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update { it.copy(errorMessage = messageResolver.resolve(error)) }
                }
            }
        }
    }

    fun stopGeneration() {
        streamJob?.cancel()
    }

    override fun onCleared() {
        val pending = _uiState.value.pendingAttachments
        if (pending.isNotEmpty()) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { deletePendingAttachments.invoke(pending) }
            }
        }
        super.onCleared()
    }

    private fun clearPendingAttachments() {
        pendingGeneration++
        importJob?.cancel()
        importJob = null
        val pending = _uiState.value.pendingAttachments
        _uiState.update {
            it.copy(
                pendingAttachments = emptyList(),
                isImportingAttachments = false,
            )
        }
        if (pending.isNotEmpty()) {
            viewModelScope.launch {
                runCatching { deletePendingAttachments.invoke(pending) }
            }
        }
    }

    private fun openChat(chatId: String?, clearInput: Boolean) {
        messagesJob?.cancel()
        messagesJob = null
        _uiState.update { state ->
            state.copy(
                activeChatId = chatId,
                messages = emptyList(),
                isLoadingMessages = chatId != null,
                errorMessage = null,
                input = if (clearInput) "" else state.input,
                editingMessageId = null,
                editDraft = "",
            )
        }
        if (chatId == null) return

        messagesJob = viewModelScope.launch {
            observeMessages(chatId).collect { messages ->
                _uiState.update { state ->
                    if (state.activeChatId == chatId) {
                        state.copy(messages = messages, isLoadingMessages = false)
                    } else {
                        state
                    }
                }
            }
        }
    }

    private suspend fun stopGenerationAndJoin() {
        val job = streamJob
        if (job != null) {
            job.cancel()
            job.join()
        }
    }

    private fun startStreaming(chatId: String, assistantMessageId: String) {
        _uiState.update {
            it.copy(
                isStreaming = true,
                streamingMessageId = assistantMessageId,
                errorMessage = null,
            )
        }
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                runStream(chatId, assistantMessageId)
            } finally {
                _uiState.update { state ->
                    if (state.streamingMessageId == assistantMessageId) {
                        state.copy(isStreaming = false, streamingMessageId = null)
                    } else {
                        state
                    }
                }
                streamJob = null
            }
        }
        streamJob = job
        job.start()
    }

    private suspend fun runStream(chatId: String, assistantMessageId: String) {
        val settingsSnapshot = settingsRepository.settings.value
        val candidates = ApiProfileFallback.candidates(settingsSnapshot)
        if (candidates.isEmpty()) {
            withContext(NonCancellable) {
                runCatching { streamAssistantReply.discard(assistantMessageId) }
                _uiState.update { it.copy(errorMessage = messageResolver.profileMissing()) }
            }
            return
        }

        var attempt = 0
        while (attempt < candidates.size) {
            val profile = candidates[attempt]
            val buffer = StreamBuffer()
            try {
                if (attempt > 0) {
                    settingsRepository.setActiveProfile(profile.id)
                    _uiState.update { it.copy(errorMessage = null) }
                }
                streamAssistantReply(
                    chatId = chatId,
                    profile = profile,
                    settings = settingsSnapshot,
                ).collect { event ->
                    when (event) {
                        is CompletionEvent.Delta -> {
                            buffer.append(event.content, event.reasoning)
                            val now = System.nanoTime()
                            if (now - buffer.lastSavedAt >= FLUSH_INTERVAL_NANOS) {
                                buffer.lastSavedAt = now
                                streamAssistantReply.saveProgress(
                                    messageId = assistantMessageId,
                                    content = buffer.content.toString(),
                                    reasoning = buffer.reasoning.toString(),
                                )
                            }
                        }

                        is CompletionEvent.Done -> Unit
                    }
                }

                withContext(NonCancellable) {
                    if (buffer.hasText) {
                        streamAssistantReply.complete(
                            messageId = assistantMessageId,
                            content = buffer.content.toString(),
                            reasoning = buffer.reasoning.toString(),
                        )
                    } else {
                        runCatching { streamAssistantReply.discard(assistantMessageId) }
                        _uiState.update { it.copy(errorMessage = messageResolver.emptyResponse()) }
                    }
                }
                return
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) {
                    if (buffer.hasText) {
                        runCatching {
                            streamAssistantReply.complete(
                                messageId = assistantMessageId,
                                content = buffer.content.toString(),
                                reasoning = buffer.reasoning.toString(),
                            )
                        }
                    } else {
                        runCatching { streamAssistantReply.discard(assistantMessageId) }
                    }
                }
                throw cancelled
            } catch (error: Exception) {
                val canFallback = !buffer.hasText &&
                    (error as? AiYouException)?.isLimit == true &&
                    attempt < candidates.lastIndex
                if (canFallback) {
                    attempt++
                    continue
                }
                withContext(NonCancellable) {
                    if (buffer.hasText) {
                        runCatching {
                            streamAssistantReply.complete(
                                messageId = assistantMessageId,
                                content = buffer.content.toString(),
                                reasoning = buffer.reasoning.toString(),
                            )
                        }
                    } else {
                        runCatching { streamAssistantReply.discard(assistantMessageId) }
                    }
                    _uiState.update { it.copy(errorMessage = messageResolver.resolve(error)) }
                }
                return
            }
        }
    }

    private class StreamBuffer {
        val content = StringBuilder()
        val reasoning = StringBuilder()
        var lastSavedAt: Long = 0L
        var hasText: Boolean = false
            private set

        fun append(contentDelta: String, reasoningDelta: String) {
            if (contentDelta.isNotEmpty()) {
                content.append(contentDelta)
                hasText = true
            }
            if (reasoningDelta.isNotEmpty()) {
                reasoning.append(reasoningDelta)
                hasText = true
            }
        }
    }

    private companion object {
        const val FLUSH_INTERVAL_NANOS = 80_000_000L
    }
}
