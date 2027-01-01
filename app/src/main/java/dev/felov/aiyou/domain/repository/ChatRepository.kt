package dev.felov.aiyou.domain.repository

import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.model.Chat
import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.CompletionEvent
import dev.felov.aiyou.domain.model.MemoryMessage
import dev.felov.aiyou.domain.model.SendMessageResult
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    fun observeChats(): Flow<List<Chat>>

    /**
     * Возвращает сообщения текущей ветки (путь от корня до активного листа)
     * с номерами версий среди соседей.
     */
    fun observeMessages(chatId: String): Flow<List<ChatMessage>>

    suspend fun getChat(chatId: String): Chat?

    suspend fun getMessages(chatId: String): List<ChatMessage>

    /**
     * Добавляет сообщение пользователя в текущую ветку и создаёт заготовку
     * ответа ассистента. Для нового чата создаёт сам чат.
     */
    suspend fun sendMessage(
        chatId: String?,
        text: String,
        titleForNewChat: String,
        attachments: List<ChatAttachment>,
    ): SendMessageResult

    /**
     * Создаёт новую версию ответа ассистента (дочернюю к тому же сообщению
     * пользователя) и делает её активной. Старая ветка сохраняется.
     */
    suspend fun regenerateAssistant(chatId: String, assistantMessageId: String): String?

    /**
     * Создаёт новую версию сообщения пользователя с тем же родителем,
     * копирует его вложения, добавляет заготовку ответа и активирует ветку.
     */
    suspend fun editUserMessage(chatId: String, userMessageId: String, newText: String): String?

    /**
     * Создаёт ответ-заготовку для сообщения пользователя, у которого ещё нет
     * ответа (например, после сетевой ошибки). Используется кнопкой «Повторить».
     */
    suspend fun retryUserMessage(chatId: String, userMessageId: String): String?

    /**
     * Переключает версию сообщения среди соседей (direction = -1/+1) и делает
     * активным последний лист выбранной ветки.
     */
    suspend fun switchMessageVersion(chatId: String, messageId: String, direction: Int): String?

    suspend fun updateStreamingMessage(messageId: String, content: String, reasoning: String)

    suspend fun completeMessage(messageId: String, content: String, reasoning: String)

    /**
     * Удаляет пустую заготовку ответа; если она была активным листом,
     * активным становится родительский узел (или последний доступный лист).
     */
    suspend fun discardMessage(messageId: String)

    suspend fun deleteChat(chatId: String)

    /** Копирует выбранные пользователем файлы во внутреннее хранилище приложения. */
    suspend fun importAttachments(uris: List<String>): List<ChatAttachment>

    /** Удаляет файлы ещё не отправленных вложений. */
    suspend fun deletePendingAttachments(attachments: List<ChatAttachment>)

    /**
     * Закрывает «зависшие» потоковые сообщения, оставшиеся после смерти процесса,
     * и удаляет неиспользуемые файлы вложений.
     */
    suspend fun finalizeInterruptedStreams()

    /**
     * Возвращает сообщения активных веток всех остальных чатов для памяти ИИ.
     * Чаты идут от новых к старым, сообщения внутри чата — в хронологическом порядке.
     */
    suspend fun getMemoryMessages(excludingChatId: String): List<MemoryMessage>

    fun streamCompletion(
        messages: List<ChatMessage>,
        profile: ApiProfile,
        settings: AiSettings,
        memoryContext: String?,
    ): Flow<CompletionEvent>
}
