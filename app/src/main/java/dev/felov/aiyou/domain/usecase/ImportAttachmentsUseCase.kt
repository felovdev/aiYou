package dev.felov.aiyou.domain.usecase

import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.repository.ChatRepository

class ImportAttachmentsUseCase(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke(uris: List<String>): List<ChatAttachment> =
        repository.importAttachments(uris)
}

