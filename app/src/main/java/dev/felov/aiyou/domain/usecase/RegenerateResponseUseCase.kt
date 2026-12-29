package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.MessageRole
import dev.felov.aiyou.domain.repository.ChatRepository
import java.util.UUID

/**
 * Отбрасывает выбранный ответ и все последующие сообщения, затем создаёт
 * новую заготовку ответа на тот же вопрос пользователя.
 */
class RegenerateResponseUseCase(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke(chatId: String, assistantMessageId: String): String? {
        if (!repository.truncateFromAssistant(chatId, assistantMessageId)) return null

        val now = System.currentTimeMillis()
        val history = repository.getMessages(chatId)
        val lastTimestamp = history.maxOfOrNull { it.createdAt } ?: 0L
        val newAssistantMessageId = UUID.randomUUID().toString()

        repository.insertMessage(
            ChatMessage(
                id = newAssistantMessageId,
                chatId = chatId,
                role = MessageRole.ASSISTANT,
                content = "",
                reasoning = "",
                createdAt = maxOf(now, lastTimestamp + 1),
                isComplete = false,
            ),
        )
        repository.touchChat(chatId, now)
        return newAssistantMessageId
    }
}

