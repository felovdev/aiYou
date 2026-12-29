package dev.felov.aiyou.data.repository

import dev.felov.aiyou.data.local.ChatDao
import dev.felov.aiyou.data.local.ChatEntity
import dev.felov.aiyou.data.local.MessageEntity
import dev.felov.aiyou.data.remote.AiApiService
import dev.felov.aiyou.data.remote.AiJson
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.AiYouException
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.CompletionEvent
import dev.felov.aiyou.domain.model.MessageRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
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
import java.util.concurrent.TimeUnit

/**
 * Проверяет реальный путь Retrofit/OkHttp: @Streaming, SSE, URL, заголовки и JSON-тело.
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
        val sse = listOf(
            """data: {"choices":[{"delta":{"content":"При"},"finish_reason":null}]}""",
            "",
            """data: {"choices":[{"delta":{"content":"вет"},"finish_reason":null}]}""",
            "",
            """data: {"choices":[{"delta":{},"finish_reason":"stop"}]}""",
            "",
            "data: [DONE]",
            "",
        ).joinToString("\n")
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/event-stream")
                .setBody(sse),
        )

        val events = runBlocking {
            repository().streamCompletion(
                messages = listOf(userMessage("Привет")),
                settings = settings(),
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
        assertEquals("System prompt", messages[0].jsonObject.getValue("content").jsonPrimitive.content)
        assertEquals("user", messages[1].jsonObject.getValue("role").jsonPrimitive.content)
        assertEquals("Привет", messages[1].jsonObject.getValue("content").jsonPrimitive.content)
    }

    @Test
    fun `streams reasoning content but does not send stored reasoning back`() {
        val sse = listOf(
            """data: {"choices":[{"delta":{"reasoning_content":"Думаю"},"finish_reason":null}]}""",
            "",
            """data: {"choices":[{"delta":{"content":"Ответ"},"finish_reason":null}]}""",
            "",
            """data: {"choices":[{"delta":{},"finish_reason":"stop"}]}""",
            "",
        ).joinToString("\n")
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/event-stream")
                .setBody(sse),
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
            repository().streamCompletion(history, settings()).toList()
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
        val assistant = messages[2].jsonObject
        assertEquals("assistant", assistant.getValue("role").jsonPrimitive.content)
        assertEquals("Первый ответ", assistant.getValue("content").jsonPrimitive.content)
        assertFalse(assistant.containsKey("reasoning_content"))
        assertFalse(assistant.containsKey("reasoning"))
        assertEquals("Второй вопрос", messages[3].jsonObject.getValue("content").jsonPrimitive.content)
    }

    @Test
    fun `omits the Authorization header for keyless local servers`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/event-stream")
                .setBody("data: [DONE]\n\n"),
        )

        val events = runBlocking {
            repository().streamCompletion(
                messages = listOf(userMessage("Hi")),
                settings = settings().copy(apiKey = ""),
            ).toList()
        }

        assertEquals(listOf(CompletionEvent.Done()), events)
        val request = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(request)
        assertNull(request!!.getHeader("Authorization"))
    }

    @Test
    fun `maps HTTP errors to friendly AiYouException messages`() {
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
                    settings = settings(),
                ).toList()
            }.exceptionOrNull()
        }

        assertTrue(thrown is AiYouException)
        assertEquals(
            "Неверный API-ключ. Проверьте ключ в настройках.",
            thrown?.message,
        )
    }

    @Test
    fun `missing model is rejected before any HTTP request`() {
        val thrown = runBlocking {
            runCatching {
                repository().streamCompletion(
                    messages = listOf(userMessage("Hi")),
                    settings = settings().copy(model = "  "),
                ).toList()
            }.exceptionOrNull()
        }

        assertTrue(thrown is AiYouException)
        assertTrue(thrown?.message.orEmpty().contains("Не указана модель"))
        assertEquals(0, server.requestCount)
    }

    private fun repository(): ChatRepositoryImpl =
        ChatRepositoryImpl(dao = FakeChatDao(), api = api)

    private fun settings(): AiSettings = AiSettings(
        apiKey = "test-key",
        baseUrl = server.url("/v1").toString().trimEnd('/'),
        model = "test-model",
        systemPrompt = "System prompt",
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

private class FakeChatDao : ChatDao {
    override fun observeChats(): Flow<List<ChatEntity>> = emptyFlow()

    override fun observeMessages(chatId: String): Flow<List<MessageEntity>> = emptyFlow()

    override suspend fun getMessages(chatId: String): List<MessageEntity> = emptyList()

    override suspend fun getChat(chatId: String): ChatEntity? = null

    override suspend fun insertChat(chat: ChatEntity) = Unit

    override suspend fun touchChat(chatId: String, updatedAt: Long) = Unit

    override suspend fun insertMessage(message: MessageEntity) = Unit

    override suspend fun updateMessageContent(messageId: String, content: String, reasoning: String) = Unit

    override suspend fun completeMessage(messageId: String, content: String, reasoning: String) = Unit

    override suspend fun deleteMessage(messageId: String) = Unit

    override suspend fun deleteMessages(messageIds: List<String>) = Unit

    override suspend fun deleteChat(chatId: String) = Unit

    override suspend fun deleteEmptyIncompleteMessages(cutoff: Long) = Unit

    override suspend fun completeIncompleteMessages(cutoff: Long) = Unit
}
