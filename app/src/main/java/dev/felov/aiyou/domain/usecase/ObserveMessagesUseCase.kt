package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow

class ObserveMessagesUseCase(
    private val repository: ChatRepository,
) {
    operator fun invoke(chatId: String): Flow<List<ChatMessage>> = repository.observeMessages(chatId)
}

