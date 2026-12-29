package dev.felov.aiyou.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.felov.aiyou.domain.model.AiYouException
import dev.felov.aiyou.domain.model.Chat
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.CompletionEvent
import dev.felov.aiyou.domain.usecase.DeleteChatUseCase
import dev.felov.aiyou.domain.usecase.ObserveChatsUseCase
import dev.felov.aiyou.domain.usecase.ObserveMessagesUseCase
import dev.felov.aiyou.domain.usecase.RegenerateResponseUseCase
import dev.felov.aiyou.domain.usecase.SendMessageUseCase
import dev.felov.aiyou.domain.usecase.StreamAssistantReplyUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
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
    val isStreaming: Boolean = false,
    val streamingMessageId: String? = null,
    val errorMessage: String? = null,
) {
    val filteredChats: List<Chat>
        get() {
            val query = searchQuery.trim()
            if (query.isEmpty()) return chats
            return chats.filter { it.title.contains(query, ignoreCase = true) }
        }

    val activeChat: Chat?
        get() = activeChatId?.let { id -> chats.firstOrNull { it.id == id } }

    val activeTitle: String
        get() = activeChat?.title ?: "aiYou"
}

class ChatViewModel(
    private val observeChats: ObserveChatsUseCase,
    private val observeMessages: ObserveMessagesUseCase,
    private val sendMessage: SendMessageUseCase,
    private val regenerateResponse: RegenerateResponseUseCase,
    private val streamAssistantReply: StreamAssistantReplyUseCase,
    private val deleteChatUseCase: DeleteChatUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var messagesJob: Job? = null
    private var streamJob: Job? = null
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
                openChat(chatId, clearInput = true)
            }
        }
    }

    fun newChat() {
        viewModelScope.launch {
            conversationMutex.withLock {
                stopGenerationAndJoin()
                openChat(null, clearInput = true)
            }
        }
    }

    fun sendMessage() {
        val text = _uiState.value.input.trim()
        if (text.isEmpty() || _uiState.value.isStreaming) return
        _uiState.update { it.copy(input = "", errorMessage = null) }

        viewModelScope.launch {
            conversationMutex.withLock {
                if (_uiState.value.isStreaming) {
                    _uiState.update { state ->
                        if (state.input.isBlank()) state.copy(input = text) else state
                    }
                    return@withLock
                }
                val chatId = _uiState.value.activeChatId
                try {
                    val result = sendMessage.invoke(chatId, text)
                    if (_uiState.value.activeChatId != result.chatId) {
                        openChat(result.chatId, clearInput = false)
                    }
                    startStreaming(result.chatId, result.assistantMessageId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update { state ->
                        state.copy(
                            errorMessage = error.toUserMessage(),
                            input = if (state.input.isBlank()) text else state.input,
                        )
                    }
                }
            }
        }
    }

    fun regenerate(assistantMessageId: String) {
        if (_uiState.value.isStreaming) return
        val initialChatId = _uiState.value.activeChatId ?: return

        viewModelScope.launch {
            conversationMutex.withLock {
                if (_uiState.value.isStreaming) return@withLock
                val chatId = _uiState.value.activeChatId ?: return@withLock
                if (chatId != initialChatId) return@withLock
                stopGenerationAndJoin()
                try {
                    val newAssistantMessageId =
                        regenerateResponse(chatId, assistantMessageId)
                    if (newAssistantMessageId == null) {
                        _uiState.update {
                            it.copy(
                                errorMessage = "Не удалось перегенерировать ответ. " +
                                    "Возможно, чат уже изменился.",
                            )
                        }
                    } else {
                        startStreaming(chatId, newAssistantMessageId)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update { it.copy(errorMessage = error.toUserMessage()) }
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
                    openChat(null, clearInput = true)
                }
                try {
                    deleteChatUseCase(chatId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update { it.copy(errorMessage = error.toUserMessage()) }
                }
            }
        }
    }

    fun stopGeneration() {
        streamJob?.cancel()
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
            runStream(chatId, assistantMessageId)
        }
        streamJob = job
        job.start()
    }

    private suspend fun runStream(chatId: String, assistantMessageId: String) {
        val buffer = StreamBuffer()
        try {
            streamAssistantReply(chatId).collect { event ->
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
                    streamAssistantReply.discard(assistantMessageId)
                    _uiState.update { it.copy(errorMessage = EMPTY_RESPONSE_MESSAGE) }
                }
            }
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
                _uiState.update { it.copy(errorMessage = error.toUserMessage()) }
            }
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

    private fun Throwable.toUserMessage(): String {
        val raw = message?.trim().orEmpty()
        return when {
            this is AiYouException && raw.isNotEmpty() -> raw
            this is IllegalArgumentException && raw.isNotEmpty() -> raw
            else -> "Не удалось выполнить запрос. Попробуйте ещё раз."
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
        const val EMPTY_RESPONSE_MESSAGE =
            "Модель вернула пустой ответ. Попробуйте перегенерировать его."
    }
}

