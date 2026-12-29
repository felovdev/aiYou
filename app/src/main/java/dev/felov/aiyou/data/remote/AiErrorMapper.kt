package dev.felov.aiyou.data.remote

import dev.felov.aiyou.domain.model.AiErrorType
import dev.felov.aiyou.domain.model.AiYouException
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
    private val HTML_TAG = Regex("<[^>]+>")
    private val WHITESPACE = Regex("\\s+")
    private val LIMIT_PATTERN = Regex(
        "(?i)(insufficient[_\\s-]*quota|quota|billing|balance|credit|payment|funds|" +
            "out of money|exceeded your current quota)",
    )

    fun mapHttpError(code: Int, body: String?): AiYouException {
        val detail = extractServerMessage(body)
        val type = when (code) {
            400 -> AiErrorType.HTTP_BAD_REQUEST
            401 -> AiErrorType.HTTP_UNAUTHORIZED
            402 -> AiErrorType.HTTP_PAYMENT_REQUIRED
            403 -> AiErrorType.HTTP_FORBIDDEN
            404 -> AiErrorType.HTTP_NOT_FOUND
            408, 504 -> AiErrorType.HTTP_TIMEOUT
            413 -> AiErrorType.HTTP_PAYLOAD_TOO_LARGE
            422 -> AiErrorType.HTTP_UNPROCESSABLE
            429 -> AiErrorType.HTTP_RATE_LIMITED
            in 500..599 -> AiErrorType.HTTP_SERVER_ERROR
            else -> AiErrorType.HTTP_UNKNOWN
        }
        return AiYouException(
            type = type,
            detail = detail,
            statusCode = code,
            isLimit = isLimitResponse(code, body),
        )
    }

    fun mapNetworkError(error: IOException): AiYouException {
        val type = when (error) {
            is SocketTimeoutException -> AiErrorType.NETWORK_TIMEOUT
            is UnknownHostException -> AiErrorType.NETWORK_UNKNOWN_HOST
            is ConnectException -> AiErrorType.NETWORK_CONNECT
            is SSLException -> AiErrorType.NETWORK_SSL
            else -> AiErrorType.NETWORK_GENERIC
        }
        return AiYouException(type = type, cause = error)
    }

    fun isLimitResponse(code: Int, body: String?): Boolean =
        code == 402 || code == 429 || LIMIT_PATTERN.containsMatchIn(body.orEmpty())

    fun isLimitText(text: String?): Boolean =
        LIMIT_PATTERN.containsMatchIn(text.orEmpty())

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
}

