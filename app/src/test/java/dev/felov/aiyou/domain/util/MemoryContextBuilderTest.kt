package dev.felov.aiyou.domain.util

import dev.felov.aiyou.domain.model.MemoryMessage
import dev.felov.aiyou.domain.model.MessageRole
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryContextBuilderTest {
    @Test
    fun `empty memory produces no context`() {
        assertNull(MemoryContextBuilder.build(emptyList(), query = "hello"))
    }

    @Test
    fun `all messages are included when they fit the budget`() {
        val memories = listOf(
            message("recent", "Recent chat", MessageRole.USER, "I love green tea.", 20),
            message("recent", "Recent chat", MessageRole.ASSISTANT, "Noted.", 21),
            message("older", "Older chat", MessageRole.USER, "My cat is named Murzik.", 10),
        )

        val context = MemoryContextBuilder.build(
            memories = memories,
            query = "What is my cat's name?",
            maxChars = 4_000,
        )
        assertNotNull(context)
        context!!
        assertTrue(context.length <= 4_000)
        assertTrue(context.contains("[Long-term memory from other chats in aiYou]"))
        assertTrue(context.contains("Conversation: \"Recent chat\""))
        assertTrue(context.contains("Conversation: \"Older chat\""))
        assertTrue(context.contains("I love green tea."))
        assertTrue(context.contains("My cat is named Murzik."))
        assertTrue(context.indexOf("Recent chat") < context.indexOf("Older chat"))
    }

    @Test
    fun `relevant older memory is preferred when budget is tight`() {
        val recentNoise = "zzzz unrelated noise ".repeat(100)
        val memories = listOf(
            message("old", "Old chat", MessageRole.USER, "My favorite color is turquoise.", 1),
            message("recent", "Recent chat", MessageRole.USER, recentNoise, 100),
        )

        val context = MemoryContextBuilder.build(
            memories = memories,
            query = "What is my favorite color?",
            maxChars = 600,
        )
        assertNotNull(context)
        context!!
        assertTrue(context.length <= 600)
        assertTrue(context.contains("turquoise"))
        assertFalse(context.contains("zzzz"))
    }

    @Test
    fun `long memory collections never exceed the limit`() {
        val memories = (1..30).map { index ->
            message(
                chatId = "chat-${index % 3}",
                chatTitle = "Chat ${index % 3}",
                role = if (index % 2 == 0) MessageRole.USER else MessageRole.ASSISTANT,
                content = "Message $index " + "content ".repeat(40),
                createdAt = index.toLong(),
            )
        }

        val context = MemoryContextBuilder.build(memories, query = "content", maxChars = 900)
        assertNotNull(context)
        context!!
        assertTrue(context.length <= 900)
    }

    @Test
    fun `chinese characters are matched as tokens`() {
        val memories = listOf(
            message("cn", "中文对话", MessageRole.USER, "我最喜欢的颜色是青色。", 1),
            message("other", "Other", MessageRole.USER, "Unrelated text.", 2),
        )

        val context = MemoryContextBuilder.build(
            memories = memories,
            query = "我最喜欢什么颜色？",
            maxChars = 500,
        )
        assertNotNull(context)
        assertTrue(context!!.contains("青色"))
    }

    @Test
    fun `too small budget returns null`() {
        val memories = listOf(message("c", "Chat", MessageRole.USER, "Hello", 1))
        assertNull(MemoryContextBuilder.build(memories, "Hello", maxChars = 50))
    }

    private fun message(
        chatId: String,
        chatTitle: String,
        role: MessageRole,
        content: String,
        createdAt: Long,
    ): MemoryMessage = MemoryMessage(
        chatId = chatId,
        chatTitle = chatTitle,
        role = role,
        content = content,
        createdAt = createdAt,
    )
}

