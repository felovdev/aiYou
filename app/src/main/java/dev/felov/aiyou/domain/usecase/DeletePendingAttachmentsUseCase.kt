package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.repository.ChatRepository

class DeletePendingAttachmentsUseCase(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke(attachments: List<ChatAttachment>) {
        repository.deletePendingAttachments(attachments)
    }
}

