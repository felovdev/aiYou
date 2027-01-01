package dev.felov.aiyou.data.repository

import dev.felov.aiyou.data.files.AttachmentStorage
import dev.felov.aiyou.data.local.AttachmentEntity
import dev.felov.aiyou.data.local.ChatDao
import dev.felov.aiyou.data.local.ChatEntity
import dev.felov.aiyou.data.local.MessageEntity
import dev.felov.aiyou.data.local.MessageWithAttachments
import dev.felov.aiyou.data.remote.AiApiService
import dev.felov.aiyou.data.remote.AiErrorMapper
import dev.felov.aiyou.data.remote.AiJson
import dev.felov.aiyou.data.remote.ChatCompletionRequest
import dev.felov.aiyou.data.remote.ChatMessageDto
import dev.felov.aiyou.data.remote.ChatRequestContent
import dev.felov.aiyou.data.remote.ChatStreamParser
import dev.felov.aiyou.data.remote.EndpointResolver
import dev.felov.aiyou.domain.model.AiErrorType
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.AiYouException
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.model.AttachmentKind
import dev.felov.aiyou.domain.model.Chat
import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.CompletionEvent
import dev.felov.aiyou.domain.model.MemoryMessage
import dev.felov.aiyou.domain.model.MessageRole
import dev.felov.aiyou.domain.model.SendMessageResult
import dev.felov.aiyou.domain.repository.ChatRepository
import dev.felov.aiyou.domain.util.AiSystemPrompt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException
import java.util.Base64
import java.util.UUID

class ChatRepositoryImpl(
    private val dao: ChatDao,
    private val api: AiApiService,
    private val attachmentStorage: AttachmentStorage,
    private val json: Json = AiJson.instance,
) : ChatRepository {
    /**
     * Сообщения, созданные в этом процессе, не считаются «зависшими»:
     * это защищает новую генерацию от гонки с очисткой при старте приложения.
     */
    private val processStartedAt: Long = System.currentTimeMillis()

    override fun observeChats(): Flow<List<Chat>> =
        dao.observeChats().map { chats -> chats.map { it.toDomain() } }

    override fun observeMessages(chatId: String): Flow<List<ChatMessage>> = combine(
        dao.observeMessagesWithAttachments(chatId),
        dao.observeChat(chatId),
    ) { entities, chat ->
        val all = entities.map { it.toDomain() }
        val path = ConversationTree.activePath(all, chat?.activeLeafId)
        ConversationTree.withVersionInfo(path, all)
    }

    override suspend fun getChat(chatId: String): Chat? = dao.getChat(chatId)?.toDomain()

    override suspend fun getMessages(chatId: String): List<ChatMessage> {
        val chat = dao.getChat(chatId) ?: return emptyList()
        val all = loadAll(chatId)
        val path = ConversationTree.activePath(all, chat.activeLeafId)
        return ConversationTree.withVersionInfo(path, all)
    }

    override suspend fun sendMessage(
        chatId: String?,
        text: String,
        titleForNewChat: String,
        attachments: List<ChatAttachment>,
    ): SendMessageResult {
        val now = System.currentTimeMillis()
        val resolvedChatId: String
        val chat: ChatEntity

        if (chatId == null) {
            resolvedChatId = UUID.randomUUID().toString()
            chat = ChatEntity(
                id = resolvedChatId,
                title = titleForNewChat.trim(),
                createdAt = now,
                updatedAt = now,
                activeLeafId = null,
            )
            dao.insertChat(chat)
        } else {
            resolvedChatId = chatId
            chat = dao.getChat(chatId)
                ?: throw AiYouException(AiErrorType.GENERIC, detail = "Chat not found")
        }

        val all = loadAll(resolvedChatId)
        val maxCreatedAt = all.maxOfOrNull { it.createdAt } ?: 0L
        val parentId = chat.activeLeafId?.takeIf { leafId -> all.any { it.id == leafId } }
            ?: all.lastOrNull()?.let { ConversationTree.latestLeaf(it.id, all) }

        val userTimestamp = maxOf(now, maxCreatedAt + 1)
        val userId = UUID.randomUUID().toString()
        val userMessage = ChatMessage(
            id = userId,
            chatId = resolvedChatId,
            role = MessageRole.USER,
            content = text.trim(),
            createdAt = userTimestamp,
            isComplete = true,
            parentId = parentId,
        )
        val assistantId = UUID.randomUUID().toString()
        val assistantMessage = ChatMessage(
            id = assistantId,
            chatId = resolvedChatId,
            role = MessageRole.ASSISTANT,
            content = "",
            reasoning = "",
            createdAt = userTimestamp + 1,
            isComplete = false,
            parentId = userId,
        )

        dao.insertMessage(userMessage.toEntity())
        if (attachments.isNotEmpty()) {
            dao.insertAttachments(attachments.mapIndexed { index, attachment ->
                attachment.toEntity(messageId = userId, position = index)
            })
        }
        dao.insertMessage(assistantMessage.toEntity())
        dao.updateActiveLeaf(
            chatId = resolvedChatId,
            activeLeafId = assistantId,
            updatedAt = userTimestamp + 1,
        )

        return SendMessageResult(chatId = resolvedChatId, assistantMessageId = assistantId)
    }

    override suspend fun regenerateAssistant(chatId: String, assistantMessageId: String): String? {
        dao.getChat(chatId) ?: return null
        val all = loadAll(chatId)
        val target = all.firstOrNull { it.id == assistantMessageId && it.role == MessageRole.ASSISTANT }
            ?: return null
        val parentId = target.parentId ?: return null
        val parent = all.firstOrNull { it.id == parentId } ?: return null
        if (parent.role != MessageRole.USER) return null

        val timestamp = maxOf(System.currentTimeMillis(), (all.maxOfOrNull { it.createdAt } ?: 0L) + 1)
        val newId = UUID.randomUUID().toString()
        val regenerated = ChatMessage(
            id = newId,
            chatId = chatId,
            role = MessageRole.ASSISTANT,
            content = "",
            reasoning = "",
            createdAt = timestamp,
            isComplete = false,
            parentId = parentId,
        )
        dao.insertMessage(regenerated.toEntity())
        dao.updateActiveLeaf(chatId, newId, timestamp)
        return newId
    }

    override suspend fun retryUserMessage(chatId: String, userMessageId: String): String? {
        dao.getChat(chatId) ?: return null
        val all = loadAll(chatId)
        val target = all.firstOrNull { it.id == userMessageId && it.role == MessageRole.USER }
            ?: return null
        val timestamp = maxOf(System.currentTimeMillis(), (all.maxOfOrNull { it.createdAt } ?: 0L) + 1)
        val newId = UUID.randomUUID().toString()
        val placeholder = ChatMessage(
            id = newId,
            chatId = chatId,
            role = MessageRole.ASSISTANT,
            content = "",
            reasoning = "",
            createdAt = timestamp,
            isComplete = false,
            parentId = target.id,
        )
        dao.insertMessage(placeholder.toEntity())
        dao.updateActiveLeaf(chatId, newId, timestamp)
        return newId
    }

    override suspend fun editUserMessage(
        chatId: String,
        userMessageId: String,
        newText: String,
    ): String? {
        dao.getChat(chatId) ?: return null
        val all = loadAll(chatId)
        val target = all.firstOrNull { it.id == userMessageId && it.role == MessageRole.USER }
            ?: return null
        val trimmed = newText.trim()
        if (trimmed.isEmpty() && target.attachments.isEmpty()) return null

        val timestamp = maxOf(System.currentTimeMillis(), (all.maxOfOrNull { it.createdAt } ?: 0L) + 1)
        val newUserId = UUID.randomUUID().toString()
        val newUser = ChatMessage(
            id = newUserId,
            chatId = chatId,
            role = MessageRole.USER,
            content = trimmed,
            createdAt = timestamp,
            isComplete = true,
            parentId = target.parentId,
        )
        dao.insertMessage(newUser.toEntity())

        if (target.attachments.isNotEmpty()) {
            val copied = target.attachments.mapIndexed { index, attachment ->
                attachment.copy(id = UUID.randomUUID().toString())
                    .toEntity(messageId = newUserId, position = index)
            }
            dao.insertAttachments(copied)
        }

        val assistantId = UUID.randomUUID().toString()
        val placeholder = ChatMessage(
            id = assistantId,
            chatId = chatId,
            role = MessageRole.ASSISTANT,
            content = "",
            reasoning = "",
            createdAt = timestamp + 1,
            isComplete = false,
            parentId = newUserId,
        )
        dao.insertMessage(placeholder.toEntity())
        dao.updateActiveLeaf(chatId, assistantId, timestamp + 1)
        return assistantId
    }

    override suspend fun switchMessageVersion(
        chatId: String,
        messageId: String,
        direction: Int,
    ): String? {
        if (direction == 0) return null
        dao.getChat(chatId) ?: return null
        val all = loadAll(chatId)
        val target = all.firstOrNull { it.id == messageId } ?: return null
        val siblings = ConversationTree.siblingsOf(target, all)
        val currentIndex = siblings.indexOfFirst { it.id == messageId }
        if (currentIndex < 0) return null
        val targetIndex = currentIndex + direction
        if (targetIndex !in siblings.indices) return null

        val targetSibling = siblings[targetIndex]
        val leafId = ConversationTree.latestLeaf(targetSibling.id, all) ?: targetSibling.id
        dao.updateActiveLeaf(chatId, leafId, System.currentTimeMillis())
        return leafId
    }

    override suspend fun updateStreamingMessage(messageId: String, content: String, reasoning: String) {
        dao.updateMessageContent(messageId, content, reasoning)
    }

    override suspend fun completeMessage(messageId: String, content: String, reasoning: String) {
        dao.completeMessage(messageId, content, reasoning)
    }

    override suspend fun discardMessage(messageId: String) {
        val chatId = dao.getChatIdForMessage(messageId) ?: return
        val chat = dao.getChat(chatId)
        val allBefore = loadAll(chatId)
        val target = allBefore.firstOrNull { it.id == messageId }
        val wasActive = chat?.activeLeafId == messageId

        dao.deleteMessage(messageId)

        if (wasActive) {
            val remaining = allBefore.filter { it.id != messageId }
            val parentId = target?.parentId
            // Если под тем же родителем остались другие версии ответа
            // (например, после неудачной перегенерации), возвращаемся в самую
            // свежую из них. Если нет — остаёмся на сообщении пользователя.
            val fallbackSiblingLeaf = parentId?.let { id ->
                remaining.filter { it.parentId == id }
                    .lastOrNull()
                    ?.let { sibling -> ConversationTree.latestLeaf(sibling.id, remaining) }
            }
            val parentInTree = parentId?.takeIf { id -> remaining.any { it.id == id } }
            val newLeaf = fallbackSiblingLeaf
                ?: parentInTree
                ?: remaining.lastOrNull()?.let { last ->
                    ConversationTree.latestLeaf(last.id, remaining)
                }
            dao.updateActiveLeaf(chatId, newLeaf, System.currentTimeMillis())
        }
    }

    override suspend fun deleteChat(chatId: String) {
        val paths = dao.getAttachmentPathsForChat(chatId)
        dao.deleteChat(chatId)
        attachmentStorage.deletePaths(paths)
    }

    override suspend fun importAttachments(uris: List<String>): List<ChatAttachment> =
        attachmentStorage.importAttachments(uris)

    override suspend fun deletePendingAttachments(attachments: List<ChatAttachment>) {
        attachmentStorage.deleteFiles(attachments)
    }

    override suspend fun finalizeInterruptedStreams() {
        dao.deleteEmptyIncompleteMessages(processStartedAt)
        dao.repairMissingActiveLeaves()
        dao.completeIncompleteMessages(processStartedAt)
        val usedPaths = dao.getAllAttachmentPaths().toSet()
        attachmentStorage.cleanupOrphans(usedPaths)
    }

    override suspend fun getMemoryMessages(excludingChatId: String): List<MemoryMessage> {
        val otherChats = dao.getAllChats().filter { it.id != excludingChatId }
        if (otherChats.isEmpty()) return emptyList()
        val grouped = dao.getAllMessagesWithAttachments().groupBy { it.message.chatId }
        val memories = ArrayList<MemoryMessage>()
        otherChats.forEach { chat ->
            val all = grouped[chat.id].orEmpty().map { it.toDomain() }
            val path = ConversationTree.activePath(all, chat.activeLeafId)
            path.forEach messageLoop@{ message ->
                if (!message.isComplete || !message.hasTextOrAttachments) return@messageLoop
                val content = message.content.ifBlank {
                    if (message.attachments.isNotEmpty()) {
                        "[Attachments: " + message.attachments.joinToString(", ") { it.fileName } + "]"
                    } else {
                        ""
                    }
                }
                if (content.isNotBlank()) {
                    memories += MemoryMessage(
                        chatId = chat.id,
                        chatTitle = chat.title,
                        role = message.role,
                        content = content,
                        createdAt = message.createdAt,
                    )
                }
            }
        }
        return memories
    }

    override fun streamCompletion(
        messages: List<ChatMessage>,
        profile: ApiProfile,
        settings: AiSettings,
        memoryContext: String?,
    ): Flow<CompletionEvent> = flow {
        val endpoint = try {
            EndpointResolver.resolveChatCompletionsUrl(profile.baseUrl)
        } catch (error: IllegalArgumentException) {
            throw AiYouException(
                type = if (profile.baseUrl.isBlank()) {
                    AiErrorType.BASE_URL_EMPTY
                } else {
                    AiErrorType.BASE_URL_INVALID
                },
                cause = error,
            )
        }
        val model = profile.model.trim()
        if (model.isEmpty()) {
            throw AiYouException(AiErrorType.MODEL_MISSING)
        }

        // Читаем вложения и кодируем их в base64 только для актуальной ветки.
        val encodedAttachments = mutableMapOf<String, String>()
        messages.filter { it.attachments.isNotEmpty() }.forEach { message ->
            message.attachments.forEach { attachment ->
                val bytes = attachmentStorage.readBytes(attachment)
                encodedAttachments[attachment.id] = Base64.getEncoder().encodeToString(bytes)
            }
        }

        val requestMessages = buildList {
            add(
                ChatMessageDto(
                    role = "system",
                    content = JsonPrimitive(AiSystemPrompt.build(settings.systemPrompt, memoryContext)),
                ),
            )
            messages.filter { it.hasTextOrAttachments }.forEach { message ->
                add(
                    ChatMessageDto(
                        role = if (message.role == MessageRole.USER) "user" else "assistant",
                        content = ChatRequestContent.contentFor(message, encodedAttachments),
                    ),
                )
            }
        }
        if (requestMessages.none { it.role == "user" }) {
            throw AiYouException(AiErrorType.NO_USER_MESSAGE)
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
        val authorization = profile.apiKey.trim()
            .takeIf { it.isNotEmpty() }
            ?.let { "Bearer $it" }

        var transientRetries = 0
        var receivedResponse: Response<ResponseBody>? = null
        while (true) {
            val attemptResponse: Response<ResponseBody>
            try {
                attemptResponse = api.streamChatCompletion(
                    url = endpoint,
                    authorization = authorization,
                    accept = "text/event-stream",
                    body = requestBody,
                )
            } catch (error: IOException) {
                currentCoroutineContext().ensureActive()
                if (transientRetries < MAX_TRANSIENT_RETRIES) {
                    transientRetries++
                    delay(TRANSIENT_RETRY_DELAY_MS)
                    continue
                }
                throw AiErrorMapper.mapNetworkError(error)
            }
            if (attemptResponse.isSuccessful ||
                attemptResponse.code() !in TRANSIENT_HTTP_CODES ||
                transientRetries >= MAX_TRANSIENT_RETRIES
            ) {
                receivedResponse = attemptResponse
                break
            }
            runCatching { attemptResponse.errorBody()?.close() }
            transientRetries++
            delay(TRANSIENT_RETRY_DELAY_MS)
        }
        val response = receivedResponse ?: throw AiYouException(AiErrorType.NETWORK_GENERIC)

        if (!response.isSuccessful) {
            val errorBody = runCatching { response.errorBody()?.string() }.getOrNull()
            throw AiErrorMapper.mapHttpError(response.code(), errorBody)
        }

        val responseBody = response.body()
            ?: throw AiYouException(AiErrorType.EMPTY_RESPONSE)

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
                    throw AiErrorMapper.mapNetworkError(error)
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

    private suspend fun loadAll(chatId: String): List<ChatMessage> =
        dao.getMessagesWithAttachments(chatId).map { it.toDomain() }

    private fun ChatEntity.toDomain(): Chat = Chat(
        id = id,
        title = title,
        createdAt = createdAt,
        updatedAt = updatedAt,
        activeLeafId = activeLeafId,
    )

    private fun MessageWithAttachments.toDomain(): ChatMessage {
        val entity = message
        return ChatMessage(
            id = entity.id,
            chatId = entity.chatId,
            role = runCatching { MessageRole.valueOf(entity.role) }.getOrDefault(MessageRole.USER),
            content = entity.content,
            reasoning = entity.reasoning,
            createdAt = entity.createdAt,
            isComplete = entity.isComplete,
            parentId = entity.parentId,
            attachments = attachments
                .sortedBy { it.position }
                .map { it.toDomain() },
        )
    }

    private fun AttachmentEntity.toDomain(): ChatAttachment = ChatAttachment(
        id = id,
        fileName = fileName,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        kind = runCatching { AttachmentKind.valueOf(kind) }.getOrDefault(AttachmentKind.FILE),
        localPath = localPath,
    )

    private fun ChatAttachment.toEntity(messageId: String, position: Int): AttachmentEntity =
        AttachmentEntity(
            id = id,
            messageId = messageId,
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            localPath = localPath,
            kind = kind.name,
            position = position,
        )

    private fun ChatMessage.toEntity(): MessageEntity = MessageEntity(
        id = id,
        chatId = chatId,
        role = role.name,
        content = content,
        reasoning = reasoning,
        createdAt = createdAt,
        isComplete = isComplete,
        parentId = parentId,
    )

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val TRANSIENT_HTTP_CODES = setOf(502, 503, 504)
        const val MAX_TRANSIENT_RETRIES = 1
        const val TRANSIENT_RETRY_DELAY_MS = 700L
    }
}
