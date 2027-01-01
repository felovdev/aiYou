package dev.felov.aiyou.domain.model

/**
 * Одно сообщение из другого чата, доступное долговременной памяти.
 * [chatId] нужен для группировки, [chatTitle] — для заголовка блока памяти.
 */
data class MemoryMessage(
    val chatId: String,
    val chatTitle: String,
    val role: MessageRole,
    val content: String,
    val createdAt: Long,
)

