package dev.felov.aiyou.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats ORDER BY updatedAt DESC, createdAt DESC")
    fun observeChats(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC, rowid ASC")
    fun observeMessages(chatId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC, rowid ASC")
    suspend fun getMessages(chatId: String): List<MessageEntity>

    @Query("SELECT * FROM chats WHERE id = :chatId LIMIT 1")
    suspend fun getChat(chatId: String): ChatEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertChat(chat: ChatEntity)

    @Query("UPDATE chats SET updatedAt = :updatedAt WHERE id = :chatId")
    suspend fun touchChat(chatId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Query("UPDATE messages SET content = :content, reasoning = :reasoning WHERE id = :messageId")
    suspend fun updateMessageContent(messageId: String, content: String, reasoning: String)

    @Query(
        "UPDATE messages SET content = :content, reasoning = :reasoning, isComplete = 1 " +
            "WHERE id = :messageId",
    )
    suspend fun completeMessage(messageId: String, content: String, reasoning: String)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)

    @Query("DELETE FROM messages WHERE id IN (:messageIds)")
    suspend fun deleteMessages(messageIds: List<String>)

    @Query("DELETE FROM chats WHERE id = :chatId")
    suspend fun deleteChat(chatId: String)

    @Query(
        "DELETE FROM messages WHERE isComplete = 0 AND content = '' AND reasoning = '' " +
            "AND createdAt < :cutoff",
    )
    suspend fun deleteEmptyIncompleteMessages(cutoff: Long)

    @Query("UPDATE messages SET isComplete = 1 WHERE isComplete = 0 AND createdAt < :cutoff")
    suspend fun completeIncompleteMessages(cutoff: Long)
}
