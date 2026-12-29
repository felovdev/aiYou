package dev.felov.aiyou.domain.model

/**
 * Структурированная ошибка приложения. Текст для пользователя строится
 * в UI-слое через локализованные строковые ресурсы.
 */
class AiYouException(
    val type: AiErrorType,
    val detail: String? = null,
    val statusCode: Int? = null,
    val isLimit: Boolean = false,
    cause: Throwable? = null,
) : Exception(
    buildString {
        append(type.name)
        if (!detail.isNullOrBlank()) append(": ").append(detail)
        if (statusCode != null) append(" [HTTP ").append(statusCode).append(']')
    },
    cause,
)
