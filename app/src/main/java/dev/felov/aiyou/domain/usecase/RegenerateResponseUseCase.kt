package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.repository.ChatRepository

/**
 * Создаёт новую версию ответа, не удаляя предыдущую: старый вариант остаётся
 * доступен стрелками версий под сообщением.
 */
class RegenerateResponseUseCase(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke(chatId: String, assistantMessageId: String): String? =
        repository.regenerateAssistant(chatId, assistantMessageId)
}

