package dev.felov.aiyou.domain.model

sealed interface CompletionEvent {
    data class Delta(
        val content: String = "",
        val reasoning: String = "",
    ) : CompletionEvent

    data class Done(
        val finishReason: String? = null,
    ) : CompletionEvent
}

