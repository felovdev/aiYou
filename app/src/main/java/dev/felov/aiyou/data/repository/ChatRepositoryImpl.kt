package dev.felov.aiyou.data.repository

import dev.felov.aiyou.data.local.ChatDao
import dev.felov.aiyou.data.local.ChatEntity
import dev.felov.aiyou.data.local.MessageEntity
import dev.felov.aiyou.data.remote.AiApiService
import dev.felov.aiyou.data.remote.AiErrorMapper
import dev.felov.aiyou.data.remote.AiJson
import dev.felov.aiyou.data.remote.ChatCompletionRequest
import dev.felov.aiyou.data.remote.ChatMessageDto
import dev.felov.aiyou.data.remote.ChatStreamParser
import dev.felov.aiyou.data.remote.EndpointResolver
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.AiYouException
import dev.felov.aiyou.domain.model.Chat
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.CompletionEvent
import dev.felov.aiyou.domain.model.MessageRole
import dev.felov.aiyou.domain.repository.ChatRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class ChatRepositoryImpl(
    private val dao: ChatDao,
    private val api: AiApiService,
    private val json: Json = AiJson.instance,
) : ChatRepository {
    /**
     * Сообщения, созданные в этом процессе, не считаются «зависшими»:
     * это защищает новую генерацию от гонки с очисткой при старте приложения.
     */
    private val processStartedAt: Long = System.currentTimeMillis()

    override fun observeChats(): Flow<List<Chat>> =
        dao.observeChats().map { chats -> chats.map { it.toDomain() } }

    override fun observeMessages(chatId: String): Flow<List<ChatMessage>> =
        dao.observeMessages(chatId).map { messages -> messages.map { it.toDomain() } }

    override suspend fun getChat(chatId: String): Chat? = dao.getChat(chatId)?.toDomain()

    override suspend fun getMessages(chatId: String): List<ChatMessage> =
        dao.getMessages(chatId).map { it.toDomain() }

    override suspend fun insertChat(chat: Chat) {
        dao.insertChat(chat.toEntity())
    }

    override suspend fun touchChat(chatId: String, updatedAt: Long) {
        dao.touchChat(chatId, updatedAt)
    }

    override suspend fun insertMessage(message: ChatMessage) {
        dao.insertMessage(message.toEntity())
    }

    override suspend fun updateMessageContent(messageId: String, content: String, reasoning: String) {
        dao.updateMessageContent(messageId, content, reasoning)
    }

    override suspend fun completeMessage(messageId: String, content: String, reasoning: String) {
        dao.completeMessage(messageId, content, reasoning)
    }

    override suspend fun deleteMessage(messageId: String) {
        dao.deleteMessage(messageId)
    }

    override suspend fun deleteMessages(messageIds: List<String>) {
        if (messageIds.isNotEmpty()) dao.deleteMessages(messageIds)
    }

    override suspend fun deleteChat(chatId: String) {
        dao.deleteChat(chatId)
    }

    override suspend fun truncateFromAssistant(chatId: String, assistantMessageId: String): Boolean {
        val messages = dao.getMessages(chatId)
        val targetIndex = messages.indexOfFirst { it.id == assistantMessageId }
        if (targetIndex < 0) return false
        if (messages[targetIndex].role != MessageRole.ASSISTANT.name) return false
        if (messages.subList(0, targetIndex).none { it.role == MessageRole.USER.name }) return false

        dao.deleteMessages(messages.drop(targetIndex).map { it.id })
        dao.touchChat(chatId, System.currentTimeMillis())
        return true
    }

    override suspend fun finalizeInterruptedStreams() {
        dao.deleteEmptyIncompleteMessages(processStartedAt)
        dao.completeIncompleteMessages(processStartedAt)
    }

    override fun streamCompletion(
        messages: List<ChatMessage>,
        settings: AiSettings,
    ): Flow<CompletionEvent> = flow {
        val endpoint = EndpointResolver.resolveChatCompletionsUrl(settings.baseUrl)
        val model = settings.model.trim()
        if (model.isEmpty()) {
            throw AiYouException("Не указана модель. Откройте настройки и выберите модель.")
        }

        val requestMessages = buildList {
            if (settings.systemPrompt.isNotBlank()) {
                add(ChatMessageDto(role = "system", content = settings.systemPrompt.trim()))
            }
            messages.filter { it.content.isNotBlank() }.forEach { message ->
                add(
                    ChatMessageDto(
                        role = if (message.role == MessageRole.USER) "user" else "assistant",
                        content = message.content,
                    ),
                )
            }
        }
        if (requestMessages.none { it.role == "user" }) {
            throw AiYouException("В диалоге нет сообщения пользователя.")
        }

        val payload = ChatCompletionRequest(
            model = model,
            messages = requestMessages,
            stream = true,
            temperature = settings.temperature.coerceIn(
                AiSettings.MIN_TEMPERATURE,
                AiSettings.MAX_TEMPERATURE,
            ),
        )
        val requestBody = json.encodeToString(ChatCompletionRequest.serializer(), payload)
            .toRequestBody(JSON_MEDIA_TYPE)
        val authorization = settings.apiKey.trim()
            .takeIf { it.isNotEmpty() }
            ?.let { "Bearer $it" }

        val response = try {
            api.streamChatCompletion(
                url = endpoint,
                authorization = authorization,
                accept = "text/event-stream",
                body = requestBody,
            )
        } catch (error: IOException) {
            currentCoroutineContext().ensureActive()
            throw AiYouException(AiErrorMapper.mapNetworkError(error), error)
        }

        if (!response.isSuccessful) {
            val errorBody = runCatching { response.errorBody()?.string() }.getOrNull()
            throw AiYouException(AiErrorMapper.mapHttpError(response.code(), errorBody))
        }

        val responseBody = response.body()
            ?: throw AiYouException("Сервер вернул пустой ответ. Попробуйте ещё раз.")

        responseBody.use { body ->
            val parser = ChatStreamParser(json)
            val source = body.source()
            var done = false

            while (!done) {
                currentCoroutineContext().ensureActive()
                val line = try {
                    source.readUtf8Line()
                } catch (error: IOException) {
                    currentCoroutineContext().ensureActive()
                    throw AiYouException(AiErrorMapper.mapNetworkError(error), error)
                }
                if (line == null) break

                for (event in parser.parseLine(line)) {
                    emit(event)
                    if (event is CompletionEvent.Done) {
                        done = true
                        break
                    }
                }
            }

            if (!done) emit(CompletionEvent.Done())
        }
    }.flowOn(Dispatchers.IO)

    private fun ChatEntity.toDomain(): Chat = Chat(
        id = id,
        title = title,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun Chat.toEntity(): ChatEntity = ChatEntity(
        id = id,
        title = title,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun MessageEntity.toDomain(): ChatMessage = ChatMessage(
        id = id,
        chatId = chatId,
        role = runCatching { MessageRole.valueOf(role) }.getOrDefault(MessageRole.USER),
        content = content,
        reasoning = reasoning,
        createdAt = createdAt,
        isComplete = isComplete,
    )

    private fun ChatMessage.toEntity(): MessageEntity = MessageEntity(
        id = id,
        chatId = chatId,
        role = role.name,
        content = content,
        reasoning = reasoning,
        createdAt = createdAt,
        isComplete = isComplete,
    )

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
