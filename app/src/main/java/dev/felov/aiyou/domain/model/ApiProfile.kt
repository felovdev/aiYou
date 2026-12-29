package dev.felov.aiyou.domain.model

import dev.felov.aiyou.domain.util.EndpointUrl

/**
 * Пользовательское API-подключение. Никаких встроенных пресетов:
 * название, Base URL, модель и ключ вводит сам пользователь.
 */
data class ApiProfile(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String,
    val apiKey: String = "",
) {
    val isConfigured: Boolean
        get() = EndpointUrl.isValidHttpUrl(baseUrl) && model.isNotBlank()
}

