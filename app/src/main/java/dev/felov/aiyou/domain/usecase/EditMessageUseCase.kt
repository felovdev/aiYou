package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.repository.ChatRepository

/**
 * Создаёт отредактированную версию сообщения пользователя. Предыдущая версия
 * и её продолжение сохраняются, как в DeepSeek.
 */
class EditMessageUseCase(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke(
        chatId: String,
        userMessageId: String,
        newText: String,
    ): String? = repository.editUserMessage(chatId, userMessageId, newText)
}

