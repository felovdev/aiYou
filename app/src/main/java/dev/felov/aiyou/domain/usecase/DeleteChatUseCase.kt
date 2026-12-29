package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.repository.ChatRepository

class DeleteChatUseCase(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke(chatId: String) {
        repository.deleteChat(chatId)
    }
}

