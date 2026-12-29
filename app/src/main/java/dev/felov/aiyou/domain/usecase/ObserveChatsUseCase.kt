package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.model.Chat
import dev.felov.aiyou.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow

class ObserveChatsUseCase(
    private val repository: ChatRepository,
) {
    operator fun invoke(): Flow<List<Chat>> = repository.observeChats()
}

