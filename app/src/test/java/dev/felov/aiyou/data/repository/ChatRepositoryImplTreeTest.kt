package dev.felov.aiyou.data.repository

import dev.felov.aiyou.data.files.AttachmentStorage
import dev.felov.aiyou.data.local.AttachmentEntity
import dev.felov.aiyou.data.local.ChatDao
import dev.felov.aiyou.data.local.ChatEntity
import dev.felov.aiyou.data.local.MessageEntity
import dev.felov.aiyou.data.local.MessageWithAttachments
import dev.felov.aiyou.data.remote.AiApiService
import dev.felov.aiyou.domain.model.AttachmentKind
import dev.felov.aiyou.domain.model.ChatAttachment
import dev.felov.aiyou.domain.model.MessageRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import okhttp3.RequestBody
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

/**
 * Проверяет операции над деревом сообщений через ChatRepositoryImpl
 * с in-memory реализацией DAO: ветки, версии, редактирование и откат
 * неудачной перегенерации.
 */
class ChatRepositoryImplTreeTest {
    @Test
    fun `new chat regenerate and version switching keep old answers`() = runBlocking {
        val repository = repository()
        val sent = repository.sendMessage(
            chatId = null,
            text = "Hello",
            titleForNewChat = "Hello",
            attachments = emptyList(),
        )
        repository.updateStreamingMessage(sent.assistantMessageId, "First answer", "")
        repository.completeMessage(sent.assistantMessageId, "First answer", "")

        var path = repository.getMessages(sent.chatId)
        assertEquals(listOf(MessageRole.USER, MessageRole.ASSISTANT), path.map { it.role })
        assertEquals("Hello", path[0].content)
        assertEquals("First answer", path[1].content)
        assertTrue(path[1].isComplete)
        assertEquals(1, path[1].versionIndex)
        assertEquals(1, path[1].versionCount)
        assertEquals(null, path[0].parentId)
        assertEquals(path[0].id, path[1].parentId)

        val firstAssistantId = path[1].id
        val regeneratedId = repository.regenerateAssistant(sent.chatId, firstAssistantId)
        assertNotNull(regeneratedId)
        regeneratedId!!

        path = repository.getMessages(sent.chatId)
        assertEquals(2, path.size)
        assertEquals(regeneratedId, path[1].id)
        assertTrue(path[1].isStreaming)
        assertEquals(2, path[1].versionIndex)
        assertEquals(2, path[1].versionCount)
        assertEquals(sent.chatId, repository.getChat(sent.chatId)?.id)
        assertEquals(regeneratedId, repository.getChat(sent.chatId)?.activeLeafId)

        val previousLeaf = repository.switchMessageVersion(sent.chatId, regeneratedId, -1)
        assertEquals(firstAssistantId, previousLeaf)
        path = repository.getMessages(sent.chatId)
        assertEquals(firstAssistantId, path[1].id)
        assertEquals("First answer", path[1].content)
        assertEquals(1, path[1].versionIndex)
        assertEquals(2, path[1].versionCount)

        repository.switchMessageVersion(sent.chatId, firstAssistantId, 1)
        assertEquals(regeneratedId, repository.getMessages(sent.chatId)[1].id)

        // Неудачная перегенерация (пустая заготовка) возвращает старый ответ,
        // а не оставляет пользователя на вопросе без ответа.
        repository.discardMessage(regeneratedId)
        path = repository.getMessages(sent.chatId)
        assertEquals(2, path.size)
        assertEquals(firstAssistantId, path[1].id)
        assertEquals("First answer", path[1].content)
        assertTrue(path[1].isComplete)
        assertEquals(firstAssistantId, repository.getChat(sent.chatId)?.activeLeafId)

        assertNull(repository.switchMessageVersion(sent.chatId, firstAssistantId, -1))
    }

    @Test
    fun `editing user message creates a new branch with copied attachments`() = runBlocking {
        val repository = repository()
        val attachment = ChatAttachment(
            id = "original-attachment",
            fileName = "note.txt",
            mimeType = "text/plain",
            sizeBytes = 5,
            kind = AttachmentKind.FILE,
            localPath = "/tmp/note.txt",
        )
        val sent = repository.sendMessage(
            chatId = null,
            text = "Hello",
            titleForNewChat = "Hello",
            attachments = listOf(attachment),
        )
        repository.completeMessage(sent.assistantMessageId, "Answer", "")

        val originalPath = repository.getMessages(sent.chatId)
        val originalUser = originalPath[0]
        assertEquals(1, originalUser.attachments.size)
        assertEquals(attachment.id, originalUser.attachments.single().id)

        val followUp = repository.sendMessage(
            chatId = sent.chatId,
            text = "Follow-up",
            titleForNewChat = "ignored",
            attachments = emptyList(),
        )
        repository.completeMessage(followUp.assistantMessageId, "Second answer", "")

        var path = repository.getMessages(sent.chatId)
        assertEquals(4, path.size)
        assertEquals(
            listOf("Hello", "Answer", "Follow-up", "Second answer"),
            path.map { it.content },
        )

        val newAssistantId = repository.editUserMessage(
            chatId = sent.chatId,
            userMessageId = originalUser.id,
            newText = "Edited question",
        )
        assertNotNull(newAssistantId)
        newAssistantId!!

        path = repository.getMessages(sent.chatId)
        assertEquals(2, path.size)
        val editedUser = path[0]
        assertEquals("Edited question", editedUser.content)
        assertEquals(originalUser.parentId, editedUser.parentId)
        assertNotEquals(originalUser.id, editedUser.id)
        assertEquals(2, editedUser.versionIndex)
        assertEquals(2, editedUser.versionCount)
        assertEquals(1, editedUser.attachments.size)
        assertEquals(attachment.fileName, editedUser.attachments.single().fileName)
        assertEquals(attachment.localPath, editedUser.attachments.single().localPath)
        assertNotEquals(attachment.id, editedUser.attachments.single().id)
        assertEquals(newAssistantId, path[1].id)
        assertEquals(editedUser.id, path[1].parentId)
        assertTrue(path[1].isStreaming)

        // Возврат к исходной версии открывает старую ветку целиком.
        repository.switchMessageVersion(sent.chatId, editedUser.id, -1)
        val oldBranch = repository.getMessages(sent.chatId)
        assertEquals(
            listOf("Hello", "Answer", "Follow-up", "Second answer"),
            oldBranch.map { it.content },
        )
        assertEquals(originalUser.id, oldBranch[0].id)
        assertEquals(1, oldBranch[0].versionIndex)
        assertEquals(2, oldBranch[0].versionCount)

        // И снова вперёд — к отредактированной ветке.
        repository.switchMessageVersion(sent.chatId, originalUser.id, 1)
        val newBranch = repository.getMessages(sent.chatId)
        assertEquals("Edited question", newBranch[0].content)
        assertEquals(newAssistantId, newBranch[1].id)
        assertEquals(2, newBranch[0].versionIndex)
    }

    @Test
    fun `discarding a first placeholder removes the chat tail and keeps the user message`() = runBlocking {
        val repository = repository()
        val sent = repository.sendMessage(null, "Only question", "Only question", emptyList())

        repository.discardMessage(sent.assistantMessageId)

        val path = repository.getMessages(sent.chatId)
        assertEquals(1, path.size)
        assertEquals(MessageRole.USER, path[0].role)
        assertEquals("Only question", path[0].content)
        assertEquals(path[0].id, repository.getChat(sent.chatId)?.activeLeafId)
    }

    @Test
    fun `deleting a chat removes its tree`() = runBlocking {
        val repository = repository()
        val sent = repository.sendMessage(null, "Hello", "Hello", emptyList())
        repository.completeMessage(sent.assistantMessageId, "Answer", "")

        repository.deleteChat(sent.chatId)

        assertNull(repository.getChat(sent.chatId))
        assertTrue(repository.getMessages(sent.chatId).isEmpty())
        assertTrue(repository.observeChats().first().none { it.id == sent.chatId })
    }

    @Test
    fun `retry creates a new answer for an unanswered user message without duplicating it`() = runBlocking {
        val repository = repository()
        val sent = repository.sendMessage(null, "Did not reach AI", "Retry test", emptyList())
        repository.discardMessage(sent.assistantMessageId)
        val userMessage = repository.getMessages(sent.chatId).single()

        val retriedAssistantId = repository.retryUserMessage(sent.chatId, userMessage.id)
        assertNotNull(retriedAssistantId)
        retriedAssistantId!!

        var path = repository.getMessages(sent.chatId)
        assertEquals(2, path.size)
        assertEquals(userMessage.id, path[0].id)
        assertEquals(retriedAssistantId, path[1].id)
        assertEquals(userMessage.id, path[1].parentId)
        assertTrue(path[1].isStreaming)
        assertEquals(retriedAssistantId, repository.getChat(sent.chatId)?.activeLeafId)

        repository.completeMessage(retriedAssistantId, "Now it worked", "")
        path = repository.getMessages(sent.chatId)
        assertEquals("Did not reach AI", path[0].content)
        assertEquals("Now it worked", path[1].content)
        assertTrue(path[1].isComplete)

        assertNull(repository.retryUserMessage(sent.chatId, "missing-message"))
        assertNull(repository.retryUserMessage(sent.chatId, retriedAssistantId))
    }

    @Test
    fun `memory messages include active paths of other chats only`() = runBlocking {
        val repository = repository()
        val first = repository.sendMessage(null, "My favorite tea is oolong", "Tea chat", emptyList())
        repository.completeMessage(first.assistantMessageId, "Noted, oolong tea.", "")

        val second = repository.sendMessage(null, "Current chat question", "Current chat", emptyList())
        repository.completeMessage(second.assistantMessageId, "Current answer", "")

        val memory = repository.getMemoryMessages(excludingChatId = second.chatId)
        assertEquals(2, memory.size)
        assertTrue(memory.all { it.chatId == first.chatId })
        assertTrue(memory.all { it.chatTitle == "Tea chat" })
        assertEquals(listOf(MessageRole.USER, MessageRole.ASSISTANT), memory.map { it.role })
        assertEquals("My favorite tea is oolong", memory[0].content)
        assertEquals("Noted, oolong tea.", memory[1].content)

        // В памяти нет сообщений текущего чата.
        assertTrue(repository.getMemoryMessages(excludingChatId = first.chatId).all { it.chatId == second.chatId })
    }

    private fun repository(): ChatRepositoryImpl = ChatRepositoryImpl(
        dao = InMemoryChatDao(),
        api = UnusedApiService(),
        attachmentStorage = UnusedAttachmentStorage(),
    )
}

private class UnusedAttachmentStorage : AttachmentStorage {
    override suspend fun importAttachments(uris: List<String>): List<ChatAttachment> = emptyList()

    override suspend fun readBytes(attachment: ChatAttachment): ByteArray = error("not used")

    override suspend fun deleteFiles(attachments: List<ChatAttachment>) = Unit

    override suspend fun deletePaths(paths: List<String>) = Unit

    override suspend fun cleanupOrphans(usedPaths: Set<String>) = Unit
}

private class UnusedApiService : AiApiService {
    override suspend fun streamChatCompletion(
        url: String,
        authorization: String?,
        accept: String,
        body: RequestBody,
    ): Response<ResponseBody> = error("not used in tree tests")
}

private class InMemoryChatDao : ChatDao {
    private val chats = MutableStateFlow<Map<String, ChatEntity>>(emptyMap())
    private val messages = MutableStateFlow<Map<String, MessageEntity>>(emptyMap())
    private val attachments = MutableStateFlow<Map<String, AttachmentEntity>>(emptyMap())
    private val rowIds = mutableMapOf<String, Long>()
    private var nextRowId = 0L

    override fun observeChats(): Flow<List<ChatEntity>> = chats.map { map ->
        map.values.sortedWith(
            compareByDescending<ChatEntity> { it.updatedAt }.thenByDescending { it.createdAt },
        )
    }

    override fun observeChat(chatId: String): Flow<ChatEntity?> = chats.map { it[chatId] }

    override fun observeMessagesWithAttachments(chatId: String): Flow<List<MessageWithAttachments>> =
        combine(messages, attachments) { messageMap, attachmentMap ->
            buildMessages(messageMap, attachmentMap, chatId)
        }

    override suspend fun getMessagesWithAttachments(chatId: String): List<MessageWithAttachments> =
        buildMessages(messages.value, attachments.value, chatId)

    override suspend fun getChat(chatId: String): ChatEntity? = chats.value[chatId]

    override suspend fun getAllChats(): List<ChatEntity> = observeChats().first()

    override suspend fun getChatIdForMessage(messageId: String): String? =
        messages.value[messageId]?.chatId

    override suspend fun insertChat(chat: ChatEntity) {
        chats.value = chats.value + (chat.id to chat)
    }

    override suspend fun touchChat(chatId: String, updatedAt: Long) {
        updateChat(chatId) { it.copy(updatedAt = updatedAt) }
    }

    override suspend fun updateActiveLeaf(chatId: String, activeLeafId: String?, updatedAt: Long) {
        updateChat(chatId) { it.copy(activeLeafId = activeLeafId, updatedAt = updatedAt) }
    }

    override suspend fun insertMessage(message: MessageEntity) {
        if (message.id !in rowIds) rowIds[message.id] = nextRowId++
        messages.value = messages.value + (message.id to message)
    }

    override suspend fun getAllMessagesWithAttachments(): List<MessageWithAttachments> =
        messages.value.values
            .sortedWith(
                compareBy<MessageEntity> { it.createdAt }
                    .thenBy { rowIds[it.id] ?: Long.MAX_VALUE },
            )
            .map { message ->
                MessageWithAttachments(
                    message = message,
                    attachments = attachments.value.values
                        .filter { it.messageId == message.id }
                        .sortedBy { it.position },
                )
            }

    override suspend fun insertAttachments(attachments: List<AttachmentEntity>) {
        this.attachments.value = this.attachments.value + attachments.associateBy { it.id }
    }

    override suspend fun updateMessageContent(messageId: String, content: String, reasoning: String) {
        updateMessage(messageId) { it.copy(content = content, reasoning = reasoning) }
    }

    override suspend fun completeMessage(messageId: String, content: String, reasoning: String) {
        updateMessage(messageId) {
            it.copy(content = content, reasoning = reasoning, isComplete = true)
        }
    }

    override suspend fun deleteMessage(messageId: String) {
        messages.value = messages.value - messageId
        attachments.value = attachments.value.filterValues { it.messageId != messageId }
    }

    override suspend fun deleteChat(chatId: String) {
        val messageIds = messages.value.values.filter { it.chatId == chatId }.map { it.id }.toSet()
        chats.value = chats.value - chatId
        messages.value = messages.value.filterKeys { it !in messageIds }
        attachments.value = attachments.value.filterValues { it.messageId !in messageIds }
    }

    override suspend fun deleteEmptyIncompleteMessages(cutoff: Long) {
        val doomed = messages.value.values.filter {
            !it.isComplete && it.content.isEmpty() && it.reasoning.isEmpty() && it.createdAt < cutoff
        }.map { it.id }.toSet()
        messages.value = messages.value.filterKeys { it !in doomed }
        attachments.value = attachments.value.filterValues { it.messageId !in doomed }
    }

    override suspend fun completeIncompleteMessages(cutoff: Long) {
        messages.value = messages.value.mapValues { (_, message) ->
            if (!message.isComplete && message.createdAt < cutoff) {
                message.copy(isComplete = true)
            } else {
                message
            }
        }
    }

    override suspend fun repairMissingActiveLeaves() {
        val allIds = messages.value.keys
        chats.value = chats.value.mapValues { (chatId, chat) ->
            if (chat.activeLeafId == null || chat.activeLeafId !in allIds) {
                val last = sortedMessages(messages.value.values, chatId).lastOrNull()
                chat.copy(activeLeafId = last?.id)
            } else {
                chat
            }
        }
    }

    override suspend fun getAllAttachmentPaths(): List<String> =
        attachments.value.values.map { it.localPath }.distinct()

    override suspend fun getAttachmentPathsForChat(chatId: String): List<String> {
        val messageIds = messages.value.values.filter { it.chatId == chatId }.map { it.id }.toSet()
        return attachments.value.values
            .filter { it.messageId in messageIds }
            .map { it.localPath }
            .distinct()
    }

    private fun buildMessages(
        messageMap: Map<String, MessageEntity>,
        attachmentMap: Map<String, AttachmentEntity>,
        chatId: String,
    ): List<MessageWithAttachments> =
        sortedMessages(messageMap.values, chatId).map { message ->
            MessageWithAttachments(
                message = message,
                attachments = attachmentMap.values
                    .filter { it.messageId == message.id }
                    .sortedBy { it.position },
            )
        }

    private fun sortedMessages(
        source: Collection<MessageEntity>,
        chatId: String,
    ): List<MessageEntity> = source
        .filter { it.chatId == chatId }
        .sortedWith(
            compareBy<MessageEntity> { it.createdAt }
                .thenBy { rowIds[it.id] ?: Long.MAX_VALUE },
        )

    private fun updateMessage(messageId: String, transform: (MessageEntity) -> MessageEntity) {
        val current = messages.value[messageId] ?: return
        messages.value = messages.value + (messageId to transform(current))
    }

    private fun updateChat(chatId: String, transform: (ChatEntity) -> ChatEntity) {
        val current = chats.value[chatId] ?: return
        chats.value = chats.value + (chatId to transform(current))
    }
}
