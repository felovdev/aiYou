package dev.felov.aiyou.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats ORDER BY updatedAt DESC, createdAt DESC")
    fun observeChats(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats WHERE id = :chatId LIMIT 1")
    fun observeChat(chatId: String): Flow<ChatEntity?>

    @Transaction
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC, rowid ASC")
    fun observeMessagesWithAttachments(chatId: String): Flow<List<MessageWithAttachments>>

    @Transaction
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC, rowid ASC")
    suspend fun getMessagesWithAttachments(chatId: String): List<MessageWithAttachments>

    @Query("SELECT * FROM chats WHERE id = :chatId LIMIT 1")
    suspend fun getChat(chatId: String): ChatEntity?

    @Query("SELECT * FROM chats ORDER BY updatedAt DESC, createdAt DESC")
    suspend fun getAllChats(): List<ChatEntity>

    @Query("SELECT chatId FROM messages WHERE id = :messageId LIMIT 1")
    suspend fun getChatIdForMessage(messageId: String): String?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertChat(chat: ChatEntity)

    @Query("UPDATE chats SET updatedAt = :updatedAt WHERE id = :chatId")
    suspend fun touchChat(chatId: String, updatedAt: Long)

    @Query(
        "UPDATE chats SET activeLeafId = :activeLeafId, updatedAt = :updatedAt " +
            "WHERE id = :chatId",
    )
    suspend fun updateActiveLeaf(chatId: String, activeLeafId: String?, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Transaction
    @Query("SELECT * FROM messages ORDER BY createdAt ASC, rowid ASC")
    suspend fun getAllMessagesWithAttachments(): List<MessageWithAttachments>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAttachments(attachments: List<AttachmentEntity>)

    @Query("UPDATE messages SET content = :content, reasoning = :reasoning WHERE id = :messageId")
    suspend fun updateMessageContent(messageId: String, content: String, reasoning: String)

    @Query(
        "UPDATE messages SET content = :content, reasoning = :reasoning, isComplete = 1 " +
            "WHERE id = :messageId",
    )
    suspend fun completeMessage(messageId: String, content: String, reasoning: String)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)

    @Query("DELETE FROM chats WHERE id = :chatId")
    suspend fun deleteChat(chatId: String)

    @Query("DELETE FROM messages WHERE isComplete = 0 AND content = '' AND reasoning = '' AND createdAt < :cutoff")
    suspend fun deleteEmptyIncompleteMessages(cutoff: Long)

    @Query("UPDATE messages SET isComplete = 1 WHERE isComplete = 0 AND createdAt < :cutoff")
    suspend fun completeIncompleteMessages(cutoff: Long)

    @Query(
        "UPDATE chats SET activeLeafId = (" +
            "SELECT m.id FROM messages m WHERE m.chatId = chats.id " +
            "ORDER BY m.createdAt DESC, m.rowid DESC LIMIT 1" +
            ") WHERE activeLeafId IS NULL OR activeLeafId NOT IN (SELECT id FROM messages)",
    )
    suspend fun repairMissingActiveLeaves()

    @Query("SELECT localPath FROM attachments")
    suspend fun getAllAttachmentPaths(): List<String>

    @Query(
        "SELECT DISTINCT localPath FROM attachments " +
            "WHERE messageId IN (SELECT id FROM messages WHERE chatId = :chatId)",
    )
    suspend fun getAttachmentPathsForChat(chatId: String): List<String>
}
