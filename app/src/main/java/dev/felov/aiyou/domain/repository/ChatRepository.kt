package dev.felov.aiyou.domain.repository

import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.Chat
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.CompletionEvent
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    fun observeChats(): Flow<List<Chat>>

    fun observeMessages(chatId: String): Flow<List<ChatMessage>>

    suspend fun getChat(chatId: String): Chat?

    suspend fun getMessages(chatId: String): List<ChatMessage>

    suspend fun insertChat(chat: Chat)

    suspend fun touchChat(chatId: String, updatedAt: Long)

    suspend fun insertMessage(message: ChatMessage)

    suspend fun updateMessageContent(messageId: String, content: String, reasoning: String)

    suspend fun completeMessage(messageId: String, content: String, reasoning: String)

    suspend fun deleteMessage(messageId: String)

    suspend fun deleteMessages(messageIds: List<String>)

    suspend fun deleteChat(chatId: String)

    /**
     * Удаляет указанный ответ ассистента и всё, что шло после него.
     * Возвращает false, если ответ не найден или перед ним нет сообщения пользователя.
     */
    suspend fun truncateFromAssistant(chatId: String, assistantMessageId: String): Boolean

    /**
     * Закрывает «зависшие» потоковые сообщения, оставшиеся после смерти процесса.
     * Сообщения, созданные уже в текущем процессе, не затрагиваются.
     */
    suspend fun finalizeInterruptedStreams()

    fun streamCompletion(
        messages: List<ChatMessage>,
        settings: AiSettings,
    ): Flow<CompletionEvent>
}
