package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.model.SendMessageResult
import dev.felov.aiyou.domain.repository.ChatRepository
import dev.felov.aiyou.domain.util.ChatTitleGenerator

/**
 * Готовит текст и заголовок нового чата, затем делегирует создание ветки
 * репозиторию. Сообщение может быть только текстом, только вложениями или всем сразу.
 */
class SendMessageUseCase(
    private val repository: ChatRepository,
    private val titleGenerator: ChatTitleGenerator = ChatTitleGenerator(),
) {
    suspend operator fun invoke(
        chatId: String?,
        text: String,
        attachments: List<ChatAttachment> = emptyList(),
    ): SendMessageResult {
        val messageText = text.trim()
        require(messageText.isNotEmpty() || attachments.isNotEmpty()) {
            "Message must contain text or at least one attachment."
        }

        val titleSource = messageText.ifBlank { attachments.firstOrNull()?.fileName.orEmpty() }
        val title = titleGenerator.generate(titleSource)
        return repository.sendMessage(
            chatId = chatId,
            text = messageText,
            titleForNewChat = title,
            attachments = attachments,
        )
    }
}

