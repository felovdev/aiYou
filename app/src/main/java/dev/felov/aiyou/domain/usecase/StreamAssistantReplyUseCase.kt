package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.model.CompletionEvent
import dev.felov.aiyou.domain.model.MessageRole
import dev.felov.aiyou.domain.repository.ChatRepository
import dev.felov.aiyou.domain.util.MemoryContextBuilder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Стримит ответ выбранного API-профиля по текущей ветке чата и инкапсулирует
 * сохранение прогресса/финального состояния ассистента.
 */
class StreamAssistantReplyUseCase(
    private val chatRepository: ChatRepository,
) {
    operator fun invoke(
        chatId: String,
        profile: ApiProfile,
        settings: AiSettings,
    ): Flow<CompletionEvent> = flow {
        val path = chatRepository.getMessages(chatId)
        val history = path.filter { it.isComplete && it.hasTextOrAttachments }
        val memoryContext = if (settings.memoryEnabled) {
            val lastUserMessage = path.lastOrNull {
                it.role == MessageRole.USER && it.isComplete
            }
            val query = lastUserMessage?.let { message ->
                message.content.ifBlank {
                    message.attachments.joinToString(" ") { it.fileName }
                }
            }.orEmpty()
            MemoryContextBuilder.build(
                memories = chatRepository.getMemoryMessages(excludingChatId = chatId),
                query = query,
            )
        } else {
            null
        }
        chatRepository.streamCompletion(history, profile, settings, memoryContext).collect { event ->
            emit(event)
        }
    }

    suspend fun saveProgress(messageId: String, content: String, reasoning: String) {
        chatRepository.updateStreamingMessage(messageId, content, reasoning)
    }

    suspend fun complete(messageId: String, content: String, reasoning: String) {
        chatRepository.completeMessage(messageId, content, reasoning)
    }

    suspend fun discard(messageId: String) {
        chatRepository.discardMessage(messageId)
    }
}
