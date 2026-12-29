package dev.felov.aiyou.data.remote

import dev.felov.aiyou.domain.model.AttachmentKind
import dev.felov.aiyou.domain.model.ChatMessage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Строит content сообщения в формате OpenAI Chat Completions:
 *  - изображения (image/…) → image_url с data URL;
 *  - аудио (audio/…) → input_audio { data, format } (формат определяется по файлу/MIME);
 *  - видео (video/…) → video_url с data URL (расширение, поддерживаемое рядом провайдеров);
 *  - остальные файлы (PDF, документы и т.д.) → file { filename, file_data }.
 *
 * Без вложений content остаётся обычной строкой, чтобы не ломать
 * текстовые модели и провайдеров, не принимающих массивы частей.
 */
internal object ChatRequestContent {
    fun contentFor(
        message: ChatMessage,
        base64ByAttachmentId: Map<String, String>,
    ): JsonElement {
        if (message.attachments.isEmpty()) return JsonPrimitive(message.content)

        return buildJsonArray {
            if (message.content.isNotBlank()) {
                add(
                    buildJsonObject {
                        put("type", "text")
                        put("text", message.content)
                    },
                )
            }
            message.attachments.forEach { attachment ->
                val base64 = base64ByAttachmentId[attachment.id]
                    ?: error("Missing encoded data for attachment ${attachment.id}")
                val dataUrl = "data:${attachment.mimeType};base64,$base64"
                when (attachment.kind) {
                    AttachmentKind.IMAGE -> add(
                        buildJsonObject {
                            put("type", "image_url")
                            put(
                                "image_url",
                                buildJsonObject { put("url", dataUrl) },
                            )
                        },
                    )

                    AttachmentKind.AUDIO -> add(
                        buildJsonObject {
                            put("type", "input_audio")
                            put(
                                "input_audio",
                                buildJsonObject {
                                    put("data", base64)
                                    put(
                                        "format",
                                        audioFormat(attachment.fileName, attachment.mimeType),
                                    )
                                },
                            )
                        },
                    )

                    AttachmentKind.VIDEO -> add(
                        buildJsonObject {
                            put("type", "video_url")
                            put(
                                "video_url",
                                buildJsonObject { put("url", dataUrl) },
                            )
                        },
                    )

                    AttachmentKind.FILE -> add(
                        buildJsonObject {
                            put("type", "file")
                            put(
                                "file",
                                buildJsonObject {
                                    put("filename", attachment.fileName)
                                    put("file_data", dataUrl)
                                },
                            )
                        },
                    )
                }
            }
        }
    }

    fun audioFormat(fileName: String, mimeType: String): String {
        val fromName = fileName.substringAfterLast('.', "")
            .lowercase()
            .filter { it in 'a'..'z' || it in '0'..'9' }
        if (fromName.isNotEmpty() && fromName != "bin") return fromName

        return when (mimeType.lowercase().substringBefore(';').trim()) {
            "audio/mpeg", "audio/mp3" -> "mp3"
            "audio/mp4", "audio/m4a", "audio/x-m4a" -> "m4a"
            "audio/wav", "audio/x-wav", "audio/wave" -> "wav"
            "audio/ogg", "application/ogg" -> "ogg"
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/aac", "audio/x-aac" -> "aac"
            "audio/webm" -> "webm"
            else -> {
                val subtype = mimeType.substringAfter('/', "").substringBefore(';').trim()
                if (subtype in setOf("aiff", "pcm16", "pcm24", "opus", "amr", "wma")) subtype else "wav"
            }
        }
    }

}
