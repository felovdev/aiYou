package dev.felov.aiyou.domain.model

enum class MessageRole {
    USER,
    ASSISTANT,
}

data class ChatMessage(
    val id: String,
    val chatId: String,
    val role: MessageRole,
    val content: String,
    val reasoning: String = "",
    val createdAt: Long,
    val isComplete: Boolean = true,
) {
    val isStreaming: Boolean get() = !isComplete
}

