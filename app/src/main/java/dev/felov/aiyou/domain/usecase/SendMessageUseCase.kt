package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.model.Chat
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.MessageRole
import dev.felov.aiyou.domain.repository.ChatRepository
import dev.felov.aiyou.domain.util.ChatTitleGenerator
import java.util.UUID

data class SendMessageResult(
    val chatId: String,
    val assistantMessageId: String,
)

/**
 * Создаёт чат (если нужно), сохраняет сообщение пользователя и пустую
 * заготовку ответа ассистента. Сама генерация запускается отдельно.
 */
class SendMessageUseCase(
    private val repository: ChatRepository,
    private val titleGenerator: ChatTitleGenerator = ChatTitleGenerator(),
) {
    suspend operator fun invoke(chatId: String?, text: String): SendMessageResult {
        val messageText = text.trim()
        require(messageText.isNotEmpty()) { "Сообщение не может быть пустым." }

        val now = System.currentTimeMillis()
        val resolvedChatId = if (chatId == null) {
            UUID.randomUUID().toString().also { newChatId ->
                repository.insertChat(
                    Chat(
                        id = newChatId,
                        title = titleGenerator.generate(messageText),
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
        } else {
            chatId
        }

        val history = repository.getMessages(resolvedChatId)
        val lastTimestamp = history.maxOfOrNull { it.createdAt } ?: 0L
        val userTimestamp = maxOf(now, lastTimestamp + 1)

        repository.insertMessage(
            ChatMessage(
                id = UUID.randomUUID().toString(),
                chatId = resolvedChatId,
                role = MessageRole.USER,
                content = messageText,
                createdAt = userTimestamp,
            ),
        )

        val assistantMessageId = UUID.randomUUID().toString()
        repository.insertMessage(
            ChatMessage(
                id = assistantMessageId,
                chatId = resolvedChatId,
                role = MessageRole.ASSISTANT,
                content = "",
                reasoning = "",
                createdAt = userTimestamp + 1,
                isComplete = false,
            ),
        )
        repository.touchChat(resolvedChatId, userTimestamp)

        return SendMessageResult(
            chatId = resolvedChatId,
            assistantMessageId = assistantMessageId,
        )
    }
}

