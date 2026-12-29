package dev.felov.aiyou.data.remote

import dev.felov.aiyou.domain.model.AiYouException
import dev.felov.aiyou.domain.model.AiErrorType
import dev.felov.aiyou.domain.model.CompletionEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Разбирает строки SSE-потока OpenAI-совместимого API.
 *
 * Поддерживает как обычные дельты (`choices[0].delta`), так и ответ
 * нестримингового формата (`choices[0].message`), а также reasoning-поля
 * DeepSeek (`reasoning_content`) и совместимые (`reasoning`).
 */
class ChatStreamParser(
    private val json: Json = AiJson.instance,
) {
    fun parseLine(rawLine: String): List<CompletionEvent> {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith(":")) return emptyList()
        if (line.startsWith("event:") || line.startsWith("id:") || line.startsWith("retry:")) {
            return emptyList()
        }

        val payload = when {
            line == "[DONE]" -> "[DONE]"
            line.startsWith("data:") -> line.removePrefix("data:").trim()
            line.startsWith("{") -> line
            else -> return emptyList()
        }
        if (payload.isEmpty()) return emptyList()
        if (payload == "[DONE]") return listOf(CompletionEvent.Done())
        if (!payload.startsWith("{")) return emptyList()

        val root = try {
            json.parseToJsonElement(payload).jsonObjectOrNull()
        } catch (error: Exception) {
            throw AiYouException(
                type = AiErrorType.STREAM_CORRUPTED,
                cause = error,
            )
        } ?: return emptyList()

        val error = root["error"]
        if (error != null && error !is JsonNull) {
            val detail = extractError(error)
            throw AiYouException(
                type = AiErrorType.PROVIDER_ERROR,
                detail = detail,
                isLimit = AiErrorMapper.isLimitText(detail),
            )
        }

        val choices = root["choices"] as? JsonArray ?: return emptyList()
        val choice = choices.firstOrNull()?.jsonObjectOrNull() ?: return emptyList()
        val delta = (choice["delta"] as? JsonObject) ?: (choice["message"] as? JsonObject)

        val content = delta?.stringOrNull("content").orEmpty()
        val reasoning = delta?.stringOrNull("reasoning_content")
            ?: delta?.stringOrNull("reasoning")
            ?: ""
        val finishReason = choice.stringOrNull("finish_reason")

        val events = mutableListOf<CompletionEvent>()
        if (content.isNotEmpty() || reasoning.isNotEmpty()) {
            events += CompletionEvent.Delta(content = content, reasoning = reasoning)
        }
        if (!finishReason.isNullOrBlank()) {
            events += CompletionEvent.Done(finishReason)
        }
        return events
    }

    private fun extractError(error: JsonElement): String {
        val message = when (error) {
            is JsonObject -> error.stringOrNull("message")
                ?: error.stringOrNull("detail")
                ?: error.stringOrNull("code")
            is JsonPrimitive -> error.takeIf { it.isString }?.content
            else -> null
        } ?: error.toString()
        return message.replace(Regex("\\s+"), " ").trim().take(300)
            .ifBlank { "Provider returned an error." }
    }

    private fun JsonElement.jsonObjectOrNull(): JsonObject? = this as? JsonObject

    private fun JsonObject.stringOrNull(key: String): String? {
        val element = this[key]
        return (element as? JsonPrimitive)?.takeIf { it.isString }?.content
    }
}
