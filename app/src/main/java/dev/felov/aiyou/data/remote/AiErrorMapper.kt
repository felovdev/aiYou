package dev.felov.aiyou.data.remote

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

object AiErrorMapper {
    fun mapHttpError(code: Int, body: String?): String {
        val detail = extractServerMessage(body)
        val base = when (code) {
            400 -> "Некорректный запрос (400)."
            401 -> "Неверный API-ключ. Проверьте ключ в настройках."
            402 -> "Недостаточно средств на счёте провайдера. Проверьте баланс и лимиты."
            403 -> "Доступ запрещён (403). Проверьте права API-ключа и доступ к модели."
            404 -> "Эндпоинт или модель не найдены (404). Проверьте Base URL и название модели."
            408, 504 -> "Сервер не ответил вовремя. Попробуйте ещё раз."
            413 -> "Слишком большой запрос. Сократите сообщение или начните новый чат."
            422 -> "Провайдер не принял параметры запроса (422)."
            429 -> "Слишком много запросов или закончилась квота (429). Подождите и повторите."
            in 500..599 -> "Ошибка на стороне провайдера ($code). Попробуйте позже."
            else -> "Ошибка API ($code)."
        }
        val includeDetail = code == 400 || code == 403 || code == 404 || code == 422
        return if (includeDetail && !detail.isNullOrBlank()) "$base $detail" else base
    }

    fun mapNetworkError(error: IOException): String = when (error) {
        is SocketTimeoutException ->
            "Сервер не ответил вовремя. Проверьте подключение и повторите."
        is UnknownHostException ->
            "Не удалось найти сервер. Проверьте Base URL и подключение к интернету."
        is ConnectException ->
            "Не удалось подключиться к серверу. Проверьте Base URL и доступность сети."
        is SSLException ->
            "Не удалось установить защищённое соединение (SSL). Проверьте адрес сервера."
        else ->
            "Сетевая ошибка: ${error.message?.take(160)?.ifBlank { "проверьте подключение" } ?: "проверьте подключение"}."
    }

    fun extractServerMessage(body: String?): String? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { AiJson.instance.parseToJsonElement(body) }.getOrNull()
            ?: return body
                .replace(HTML_TAG, " ")
                .replace(WHITESPACE, " ")
                .trim()
                .take(240)
                .ifBlank { null }
        val json = root as? JsonObject ?: return null
        val error = json["error"]
        val message = when (error) {
            is JsonObject -> error.text("message") ?: error.text("detail") ?: error.text("code")
            is JsonPrimitive -> error.content
            is JsonArray -> error.firstOrNull()?.let { (it as? JsonObject)?.text("message") }
            else -> null
        } ?: json.text("message") ?: json.text("detail")
        return message?.replace(WHITESPACE, " ")?.trim()?.take(300)?.ifBlank { null }
    }

    private fun JsonObject.text(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private val HTML_TAG = Regex("<[^>]+>")
    private val WHITESPACE = Regex("\\s+")
}
