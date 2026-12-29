package dev.felov.aiyou.domain.model

/**
 * Ошибка с уже готовым для показа пользователю сообщением.
 */
class AiYouException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

