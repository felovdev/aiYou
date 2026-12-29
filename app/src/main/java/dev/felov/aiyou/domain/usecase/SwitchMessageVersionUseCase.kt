package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.repository.ChatRepository

class SwitchMessageVersionUseCase(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke(
        chatId: String,
        messageId: String,
        direction: Int,
    ): String? = repository.switchMessageVersion(chatId, messageId, direction)
}

