package dev.felov.aiyou.data.repository

import dev.felov.aiyou.data.files.AttachmentStorage
import dev.felov.aiyou.data.local.AttachmentEntity
import dev.felov.aiyou.data.local.ChatDao
import dev.felov.aiyou.data.local.ChatEntity
import dev.felov.aiyou.data.local.MessageEntity
import dev.felov.aiyou.data.local.MessageWithAttachments
import dev.felov.aiyou.data.remote.AiApiService
import dev.felov.aiyou.data.remote.AiJson
import dev.felov.aiyou.domain.model.AiErrorType
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.AiYouException
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.model.AttachmentKind
import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.CompletionEvent
import dev.felov.aiyou.domain.model.MessageRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Проверяет реальный путь Retrofit/OkHttp: @Streaming, SSE, URL, заголовки,
 * JSON-тело и мультимодальные части вложений.
 */
class ChatRepositoryImplStreamingTest {
    private lateinit var server: MockWebServer
    private lateinit var api: AiApiService

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val client = OkHttpClient.Builder()
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .build()
            .create(AiApiService::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `streams SSE deltas and sends a correct OpenAI-compatible request`() {
        enqueueSse(
            """data: {"choices":[{"delta":{"content":"При"},"finish_reason":null}]}""",
            "",
            """data: {"choices":[{"delta":{"content":"вет"},"finish_reason":null}]}""",
            "",
            """data: {"choices":[{"delta":{},"finish_reason":"stop"}]}""",
            "",
            "data: [DONE]",
            "",
        )

        val events = runBlocking {
            repository().streamCompletion(
                messages = listOf(userMessage("Привет")),
                profile = profile(),
                settings = settings(systemPrompt = "System prompt"),
                memoryContext = null,
            ).toList()
        }

        assertEquals(
            listOf(
                CompletionEvent.Delta(content = "При"),
                CompletionEvent.Delta(content = "вет"),
                CompletionEvent.Done(finishReason = "stop"),
            ),
            events,
        )

        val request = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(request)
        request!!
        assertEquals("POST", request.method)
        assertEquals("/v1/chat/completions", request.path)
        assertEquals("Bearer test-key", request.getHeader("Authorization"))
        assertEquals("text/event-stream", request.getHeader("Accept"))
        assertTrue(request.getHeader("Content-Type").orEmpty().startsWith("application/json"))

        val body = AiJson.instance.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("test-model", body.getValue("model").jsonPrimitive.content)
        assertTrue(body.getValue("stream").jsonPrimitive.boolean)
        assertEquals(0.3, body.getValue("temperature").jsonPrimitive.double, 0.0001)

        val messages = body.getValue("messages").jsonArray
        assertEquals(2, messages.size)
        assertEquals("system", messages[0].jsonObject.getValue("role").jsonPrimitive.content)
        val systemContent = messages[0].jsonObject.getValue("content").jsonPrimitive.content
        assertTrue(systemContent.startsWith("You are aiYou"))
        assertTrue(systemContent.contains("aiYou Android app"))
        assertTrue(systemContent.contains("[User-defined system prompt]"))
        assertTrue(systemContent.contains("System prompt"))
        assertEquals("user", messages[1].jsonObject.getValue("role").jsonPrimitive.content)
        assertEquals(JsonPrimitive("Привет"), messages[1].jsonObject.getValue("content"))
    }

    @Test
    fun `app context system prompt is always sent while empty user prompt is omitted`() {
        enqueueSse("data: [DONE]", "")

        runBlocking {
            repository().streamCompletion(
                messages = listOf(userMessage("Hi")),
                profile = profile(),
                settings = settings(systemPrompt = ""),
                memoryContext = null,
            ).toList()
        }

        val request = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(request)
        val messages = AiJson.instance
            .parseToJsonElement(request!!.body.readUtf8())
            .jsonObject.getValue("messages")
            .jsonArray
        assertEquals(2, messages.size)
        assertEquals("system", messages[0].jsonObject.getValue("role").jsonPrimitive.content)
        val systemContent = messages[0].jsonObject.getValue("content").jsonPrimitive.content
        assertTrue(systemContent.startsWith("You are aiYou"))
        assertFalse(systemContent.contains("[User-defined system prompt]"))
        assertEquals("user", messages[1].jsonObject.getValue("role").jsonPrimitive.content)
        assertEquals(JsonPrimitive("Hi"), messages[1].jsonObject.getValue("content"))
    }

    @Test
    fun `streams reasoning content but does not send stored reasoning back`() {
        enqueueSse(
            """data: {"choices":[{"delta":{"reasoning_content":"Думаю"},"finish_reason":null}]}""",
            "",
            """data: {"choices":[{"delta":{"content":"Ответ"},"finish_reason":null}]}""",
            "",
            """data: {"choices":[{"delta":{},"finish_reason":"stop"}]}""",
            "",
        )

        val history = listOf(
            userMessage("Первый вопрос"),
            ChatMessage(
                id = "a1",
                chatId = CHAT_ID,
                role = MessageRole.ASSISTANT,
                content = "Первый ответ",
                reasoning = "Скрытые рассуждения",
                createdAt = 2,
            ),
            ChatMessage(
                id = "u2",
                chatId = CHAT_ID,
                role = MessageRole.USER,
                content = "Второй вопрос",
                createdAt = 3,
            ),
        )
        val events = runBlocking {
            repository().streamCompletion(
                history,
                profile(),
                settings(systemPrompt = ""),
                memoryContext = null,
            ).toList()
        }

        assertEquals(
            listOf(
                CompletionEvent.Delta(content = "", reasoning = "Думаю"),
                CompletionEvent.Delta(content = "Ответ"),
                CompletionEvent.Done(finishReason = "stop"),
            ),
            events,
        )

        val request = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(request)
        val messages = AiJson.instance
            .parseToJsonElement(request!!.body.readUtf8())
            .jsonObject.getValue("messages")
            .jsonArray
        assertEquals(4, messages.size)
        assertEquals("system", messages[0].jsonObject.getValue("role").jsonPrimitive.content)
        val assistant = messages[2].jsonObject
        assertEquals("assistant", assistant.getValue("role").jsonPrimitive.content)
        assertEquals("Первый ответ", assistant.getValue("content").jsonPrimitive.content)
        assertFalse(assistant.containsKey("reasoning_content"))
        assertFalse(assistant.containsKey("reasoning"))
        assertEquals("Второй вопрос", messages[3].jsonObject.getValue("content").jsonPrimitive.content)
    }

    @Test
    fun `omits the Authorization header for keyless local servers`() {
        enqueueSse("data: [DONE]", "")

        val events = runBlocking {
            repository().streamCompletion(
                messages = listOf(userMessage("Hi")),
                profile = profile().copy(apiKey = ""),
                settings = settings(systemPrompt = ""),
                memoryContext = null,
            ).toList()
        }

        assertEquals(listOf(CompletionEvent.Done()), events)
        val request = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(request)
        assertNull(request!!.getHeader("Authorization"))
    }

    @Test
    fun `maps HTTP errors to typed exceptions`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"error":{"message":"Incorrect API key"}}"""),
        )

        val thrown = runBlocking {
            runCatching {
                repository().streamCompletion(
                    messages = listOf(userMessage("Hi")),
                    profile = profile(),
                    settings = settings(systemPrompt = ""),
                    memoryContext = null,
                ).toList()
            }.exceptionOrNull()
        }

        assertTrue(thrown is AiYouException)
        val error = thrown as AiYouException
        assertEquals(AiErrorType.HTTP_UNAUTHORIZED, error.type)
        assertEquals(401, error.statusCode)
        assertFalse(error.isLimit)
    }

    @Test
    fun `429 reaches the caller as a limit error for fallback`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"error":{"message":"You exceeded your current quota"}}"""),
        )

        val thrown = runBlocking {
            runCatching {
                repository().streamCompletion(
                    messages = listOf(userMessage("Hi")),
                    profile = profile(),
                    settings = settings(systemPrompt = ""),
                    memoryContext = null,
                ).toList()
            }.exceptionOrNull()
        }

        assertTrue(thrown is AiYouException)
        val error = thrown as AiYouException
        assertEquals(AiErrorType.HTTP_RATE_LIMITED, error.type)
        assertTrue(error.isLimit)
    }

    @Test
    fun `missing model and invalid URL are rejected before any HTTP request`() {
        val missingModel = runBlocking {
            runCatching {
                repository().streamCompletion(
                    messages = listOf(userMessage("Hi")),
                    profile = profile().copy(model = "  "),
                    settings = settings(),
                    memoryContext = null,
                ).toList()
            }.exceptionOrNull()
        }
        assertTrue(missingModel is AiYouException)
        assertEquals(AiErrorType.MODEL_MISSING, (missingModel as AiYouException).type)

        val invalidUrl = runBlocking {
            runCatching {
                repository().streamCompletion(
                    messages = listOf(userMessage("Hi")),
                    profile = profile().copy(baseUrl = "not a url"),
                    settings = settings(),
                    memoryContext = null,
                ).toList()
            }.exceptionOrNull()
        }
        assertTrue(invalidUrl is AiYouException)
        assertEquals(AiErrorType.BASE_URL_INVALID, (invalidUrl as AiYouException).type)

        val emptyUrl = runBlocking {
            runCatching {
                repository().streamCompletion(
                    messages = listOf(userMessage("Hi")),
                    profile = profile().copy(baseUrl = ""),
                    settings = settings(),
                    memoryContext = null,
                ).toList()
            }.exceptionOrNull()
        }
        assertTrue(emptyUrl is AiYouException)
        assertEquals(AiErrorType.BASE_URL_EMPTY, (emptyUrl as AiYouException).type)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `builds multimodal content parts for images audio video and files`() {
        val directory = Files.createTempDirectory("aiyou-attachments").toFile()
        try {
            val imageBytes = byteArrayOf(1, 2, 3)
            val audioBytes = byteArrayOf(4, 5)
            val videoBytes = byteArrayOf(6)
            val fileBytes = byteArrayOf(7, 8, 9)
            val imageFile = File(directory, "photo.png").apply { writeBytes(imageBytes) }
            val audioFile = File(directory, "voice.mp3").apply { writeBytes(audioBytes) }
            val videoFile = File(directory, "clip.mp4").apply { writeBytes(videoBytes) }
            val documentFile = File(directory, "doc.pdf").apply { writeBytes(fileBytes) }

            val attachments = listOf(
                ChatAttachment(
                    id = "img",
                    fileName = "photo.png",
                    mimeType = "image/png",
                    sizeBytes = imageBytes.size.toLong(),
                    kind = AttachmentKind.IMAGE,
                    localPath = imageFile.absolutePath,
                ),
                ChatAttachment(
                    id = "aud",
                    fileName = "voice.mp3",
                    mimeType = "audio/mpeg",
                    sizeBytes = audioBytes.size.toLong(),
                    kind = AttachmentKind.AUDIO,
                    localPath = audioFile.absolutePath,
                ),
                ChatAttachment(
                    id = "vid",
                    fileName = "clip.mp4",
                    mimeType = "video/mp4",
                    sizeBytes = videoBytes.size.toLong(),
                    kind = AttachmentKind.VIDEO,
                    localPath = videoFile.absolutePath,
                ),
                ChatAttachment(
                    id = "doc",
                    fileName = "doc.pdf",
                    mimeType = "application/pdf",
                    sizeBytes = fileBytes.size.toLong(),
                    kind = AttachmentKind.FILE,
                    localPath = documentFile.absolutePath,
                ),
            )
            enqueueSse("data: [DONE]", "")

            val events = runBlocking {
                repository().streamCompletion(
                    messages = listOf(userMessage("Look at these").copy(attachments = attachments)),
                    profile = profile(),
                    settings = settings(systemPrompt = ""),
                    memoryContext = null,
                ).toList()
            }
            assertEquals(listOf(CompletionEvent.Done()), events)

            val request = server.takeRequest(5, TimeUnit.SECONDS)
            assertNotNull(request)
            val messages = AiJson.instance
                .parseToJsonElement(request!!.body.readUtf8())
                .jsonObject.getValue("messages")
                .jsonArray
            assertEquals(2, messages.size)
            assertEquals("system", messages[0].jsonObject.getValue("role").jsonPrimitive.content)
            val content = messages[1].jsonObject.getValue("content")
            assertTrue(content is JsonArray)
            val parts = content as JsonArray
            assertEquals(5, parts.size)

            val textPart = parts[0].jsonObject
            assertEquals("text", textPart.getValue("type").jsonPrimitive.content)
            assertEquals("Look at these", textPart.getValue("text").jsonPrimitive.content)

            val imageUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(imageBytes)
            val imagePart = parts[1].jsonObject
            assertEquals("image_url", imagePart.getValue("type").jsonPrimitive.content)
            assertEquals(
                imageUrl,
                imagePart.getValue("image_url").jsonObject.getValue("url").jsonPrimitive.content,
            )

            val audioPart = parts[2].jsonObject
            assertEquals("input_audio", audioPart.getValue("type").jsonPrimitive.content)
            val inputAudio = audioPart.getValue("input_audio").jsonObject
            assertEquals(
                Base64.getEncoder().encodeToString(audioBytes),
                inputAudio.getValue("data").jsonPrimitive.content,
            )
            assertEquals("mp3", inputAudio.getValue("format").jsonPrimitive.content)

            val videoPart = parts[3].jsonObject
            assertEquals("video_url", videoPart.getValue("type").jsonPrimitive.content)
            assertEquals(
                "data:video/mp4;base64," + Base64.getEncoder().encodeToString(videoBytes),
                videoPart.getValue("video_url").jsonObject.getValue("url").jsonPrimitive.content,
            )

            val filePart = parts[4].jsonObject
            assertEquals("file", filePart.getValue("type").jsonPrimitive.content)
            val fileObject = filePart.getValue("file").jsonObject
            assertEquals("doc.pdf", fileObject.getValue("filename").jsonPrimitive.content)
            assertEquals(
                "data:application/pdf;base64," + Base64.getEncoder().encodeToString(fileBytes),
                fileObject.getValue("file_data").jsonPrimitive.content,
            )
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `memory context is injected into the system prompt`() {
        enqueueSse("data: [DONE]", "")

        runBlocking {
            repository().streamCompletion(
                messages = listOf(userMessage("Hi")),
                profile = profile(),
                settings = settings(systemPrompt = ""),
                memoryContext = "[Long-term memory test sentinel]",
            ).toList()
        }

        val request = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(request)
        val messages = AiJson.instance
            .parseToJsonElement(request!!.body.readUtf8())
            .jsonObject.getValue("messages")
            .jsonArray
        assertEquals(2, messages.size)
        val systemContent = messages[0].jsonObject.getValue("content").jsonPrimitive.content
        assertTrue(systemContent.startsWith("You are aiYou"))
        assertTrue(systemContent.contains("Long-term memory test sentinel"))
        assertFalse(systemContent.contains("[User-defined system prompt]"))
    }

    @Test
    fun `transient 503 is retried once before streaming`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(503)
                .setHeader("Content-Type", "text/plain")
                .setBody("upstream temporarily unavailable"),
        )
        enqueueSse("data: [DONE]", "")

        val events = runBlocking {
            repository().streamCompletion(
                messages = listOf(userMessage("Hi")),
                profile = profile(),
                settings = settings(systemPrompt = ""),
                memoryContext = null,
            ).toList()
        }

        assertEquals(listOf(CompletionEvent.Done()), events)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `persistent 503 is reported after the retry`() {
        repeat(2) {
            server.enqueue(
                MockResponse()
                    .setResponseCode(503)
                    .setHeader("Content-Type", "text/plain")
                    .setBody("upstream still unavailable"),
            )
        }

        val thrown = runBlocking {
            runCatching {
                repository().streamCompletion(
                    messages = listOf(userMessage("Hi")),
                    profile = profile(),
                    settings = settings(systemPrompt = ""),
                    memoryContext = null,
                ).toList()
            }.exceptionOrNull()
        }

        assertTrue(thrown is AiYouException)
        val error = thrown as AiYouException
        assertEquals(AiErrorType.HTTP_SERVER_ERROR, error.type)
        assertEquals(503, error.statusCode)
        assertEquals(2, server.requestCount)
    }

    private fun enqueueSse(vararg lines: String) {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/event-stream")
                .setBody(lines.joinToString("\n")),
        )
    }

    private fun repository(): ChatRepositoryImpl =
        ChatRepositoryImpl(
            dao = FakeChatDao(),
            api = api,
            attachmentStorage = FakeAttachmentStorage(),
        )

    private fun profile(): ApiProfile = ApiProfile(
        id = "p1",
        name = "Test API",
        baseUrl = server.url("/v1").toString().trimEnd('/'),
        model = "test-model",
        apiKey = "test-key",
    )

    private fun settings(systemPrompt: String = "System prompt"): AiSettings = AiSettings(
        systemPrompt = systemPrompt,
        temperature = 0.3f,
    )

    private fun userMessage(text: String): ChatMessage = ChatMessage(
        id = "u1",
        chatId = CHAT_ID,
        role = MessageRole.USER,
        content = text,
        createdAt = 1,
    )

    private companion object {
        const val CHAT_ID = "chat-1"
    }
}

private class FakeAttachmentStorage : AttachmentStorage {
    override suspend fun importAttachments(uris: List<String>): List<ChatAttachment> = emptyList()

    override suspend fun readBytes(attachment: ChatAttachment): ByteArray =
        File(attachment.localPath).readBytes()

    override suspend fun deleteFiles(attachments: List<ChatAttachment>) = Unit

    override suspend fun deletePaths(paths: List<String>) = Unit

    override suspend fun cleanupOrphans(usedPaths: Set<String>) = Unit
}

private class FakeChatDao : ChatDao {
    override fun observeChats(): Flow<List<ChatEntity>> = emptyFlow()

    override fun observeChat(chatId: String): Flow<ChatEntity?> = emptyFlow()

    override fun observeMessagesWithAttachments(chatId: String): Flow<List<MessageWithAttachments>> =
        emptyFlow()

    override suspend fun getMessagesWithAttachments(chatId: String): List<MessageWithAttachments> =
        emptyList()

    override suspend fun getChat(chatId: String): ChatEntity? = null

    override suspend fun getAllChats(): List<ChatEntity> = emptyList()

    override suspend fun getChatIdForMessage(messageId: String): String? = null

    override suspend fun insertChat(chat: ChatEntity) = Unit

    override suspend fun touchChat(chatId: String, updatedAt: Long) = Unit

    override suspend fun updateActiveLeaf(chatId: String, activeLeafId: String?, updatedAt: Long) = Unit

    override suspend fun insertMessage(message: MessageEntity) = Unit

    override suspend fun getAllMessagesWithAttachments(): List<MessageWithAttachments> = emptyList()

    override suspend fun insertAttachments(attachments: List<AttachmentEntity>) = Unit

    override suspend fun updateMessageContent(messageId: String, content: String, reasoning: String) = Unit

    override suspend fun completeMessage(messageId: String, content: String, reasoning: String) = Unit

    override suspend fun deleteMessage(messageId: String) = Unit

    override suspend fun deleteChat(chatId: String) = Unit

    override suspend fun deleteEmptyIncompleteMessages(cutoff: Long) = Unit

    override suspend fun completeIncompleteMessages(cutoff: Long) = Unit

    override suspend fun repairMissingActiveLeaves() = Unit

    override suspend fun getAllAttachmentPaths(): List<String> = emptyList()

    override suspend fun getAttachmentPathsForChat(chatId: String): List<String> = emptyList()
}
