package dev.felov.aiyou.domain.model

enum class MessageRole {
    USER,
    ASSISTANT,
}

enum class AttachmentKind {
    IMAGE,
    AUDIO,
    VIDEO,
    FILE,
}

data class ChatAttachment(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val kind: AttachmentKind,
    val localPath: String,
)

data class ChatMessage(
    val id: String,
    val chatId: String,
    val role: MessageRole,
    val content: String,
    val reasoning: String = "",
    val createdAt: Long,
    val isComplete: Boolean = true,
    val parentId: String? = null,
    val attachments: List<ChatAttachment> = emptyList(),
    val versionIndex: Int = 1,
    val versionCount: Int = 1,
) {
    val isStreaming: Boolean get() = !isComplete

    val hasTextOrAttachments: Boolean
        get() = content.isNotBlank() || attachments.isNotEmpty()
}
