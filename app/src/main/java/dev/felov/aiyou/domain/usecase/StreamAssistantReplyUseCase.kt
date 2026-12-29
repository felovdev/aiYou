package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.model.CompletionEvent
import dev.felov.aiyou.domain.repository.ChatRepository
import dev.felov.aiyou.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Стримит ответ на последнее сообщение чата и инкапсулирует сохранение
 * прогресса/финального состояния ассистента.
 */
class StreamAssistantReplyUseCase(
    private val chatRepository: ChatRepository,
    private val settingsRepository: SettingsRepository,
) {
    operator fun invoke(chatId: String): Flow<CompletionEvent> = flow {
        val settings = settingsRepository.settings.value
        val history = chatRepository.getMessages(chatId)
            .filter { it.isComplete && it.content.isNotBlank() }
        chatRepository.streamCompletion(history, settings).collect { event ->
            emit(event)
        }
    }

    suspend fun saveProgress(messageId: String, content: String, reasoning: String) {
        chatRepository.updateMessageContent(messageId, content, reasoning)
    }

    suspend fun complete(messageId: String, content: String, reasoning: String) {
        chatRepository.completeMessage(messageId, content, reasoning)
    }

    suspend fun discard(messageId: String) {
        chatRepository.deleteMessage(messageId)
    }
}

