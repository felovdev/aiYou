package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.repository.ChatRepository

/**
 * Повторная отправка сообщения, которое не дошло до ИИ: создаёт новый ответ
 * под тем же сообщением пользователя, не дублируя сам вопрос.
 */
class RetryUserMessageUseCase(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke(chatId: String, userMessageId: String): String? =
        repository.retryUserMessage(chatId, userMessageId)
}

