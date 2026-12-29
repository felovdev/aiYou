package dev.felov.aiyou.data.remote

import dev.felov.aiyou.domain.model.AttachmentKind
import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.MessageRole
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRequestContentTest {
    @Test
    fun `message without attachments stays a plain string`() {
        val content = ChatRequestContent.contentFor(message(content = "Hello"), emptyMap())
        assertEquals(JsonPrimitive("Hello"), content)
    }

    @Test
    fun `attachment-only message produces a content array without a text part`() {
        val attachment = attachment(
            id = "image",
            kind = AttachmentKind.IMAGE,
            fileName = "photo.png",
            mimeType = "image/png",
        )
        val content = ChatRequestContent.contentFor(
            message(content = "", attachments = listOf(attachment)),
            mapOf("image" to "AQID"),
        )
        assertTrue(content is JsonArray)
        val parts = content as JsonArray
        assertEquals(1, parts.size)
        val imagePart = parts[0].jsonObject
        assertEquals("image_url", imagePart.getValue("type").jsonPrimitive.content)
        assertEquals(
            "data:image/png;base64,AQID",
            imagePart.getValue("image_url").jsonObject.getValue("url").jsonPrimitive.content,
        )
    }

    @Test
    fun `audio format prefers a usable file extension and falls back to MIME`() {
        assertEquals("mp3", ChatRequestContent.audioFormat("voice.mp3", "audio/mp4"))
        assertEquals("m4a", ChatRequestContent.audioFormat("voice.m4a", "audio/mp4"))
        assertEquals("mp3", ChatRequestContent.audioFormat("voice.bin", "audio/mpeg"))
        assertEquals("wav", ChatRequestContent.audioFormat("voice.bin", "audio/x-wav"))
        assertEquals("m4a", ChatRequestContent.audioFormat("voice", "audio/mp4"))
        assertEquals("ogg", ChatRequestContent.audioFormat("voice", "audio/ogg"))
        assertEquals("flac", ChatRequestContent.audioFormat("voice", "audio/flac"))
        assertEquals("wav", ChatRequestContent.audioFormat("voice", "audio/unknown"))
    }

    private fun message(
        content: String,
        attachments: List<ChatAttachment> = emptyList(),
    ): ChatMessage = ChatMessage(
        id = "m1",
        chatId = "chat",
        role = MessageRole.USER,
        content = content,
        createdAt = 1,
        attachments = attachments,
    )

    private fun attachment(
        id: String,
        kind: AttachmentKind,
        fileName: String,
        mimeType: String,
    ): ChatAttachment = ChatAttachment(
        id = id,
        fileName = fileName,
        mimeType = mimeType,
        sizeBytes = 3,
        kind = kind,
        localPath = "/tmp/$fileName",
    )
}

