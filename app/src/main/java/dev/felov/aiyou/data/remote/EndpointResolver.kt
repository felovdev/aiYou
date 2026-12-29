package dev.felov.aiyou.data.remote

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Приводит пользовательский Base URL к полному адресу /chat/completions.
 *
 * Поддерживаются:
 *  - https://api.openai.com/v1           → https://api.openai.com/v1/chat/completions
 *  - https://api.openai.com              → https://api.openai.com/v1/chat/completions
 *  - https://host/custom                 → https://host/custom/chat/completions
 *  - https://host/v1/chat/completions    → без изменений
 */
object EndpointResolver {
    fun resolveChatCompletionsUrl(rawBaseUrl: String): String {
        val trimmed = rawBaseUrl.trim()
        require(trimmed.isNotEmpty()) { "Укажите Base URL в настройках." }

        val base = trimmed.toHttpUrlOrNull()
            ?: throw IllegalArgumentException(
                "Некорректный Base URL. Пример: https://api.openai.com/v1",
            )

        val currentPath = base.encodedPath.trimEnd('/')
        val endpointPath = when {
            currentPath.isEmpty() -> "/v1/chat/completions"
            currentPath.endsWith("/chat/completions") -> currentPath
            else -> "$currentPath/chat/completions"
        }

        return base.newBuilder()
            .encodedPath(endpointPath)
            .fragment(null)
            .build()
            .toString()
    }
}

