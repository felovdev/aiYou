package dev.felov.aiyou.data.repository

import dev.felov.aiyou.domain.model.ChatMessage
import dev.felov.aiyou.domain.model.MessageRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationTreeTest {
    private val all = listOf(
        message("u1", parentId = null, role = MessageRole.USER, createdAt = 1),
        message("a1", parentId = "u1", role = MessageRole.ASSISTANT, createdAt = 2),
        message("u2", parentId = null, role = MessageRole.USER, createdAt = 3),
        message("a2", parentId = "u2", role = MessageRole.ASSISTANT, createdAt = 4),
        message("a3", parentId = "u2", role = MessageRole.ASSISTANT, createdAt = 5),
        message("f1", parentId = "a3", role = MessageRole.USER, createdAt = 6),
    )

    @Test
    fun `active path follows parents from the selected leaf to the root`() {
        assertEquals(listOf("u1", "a1"), ConversationTree.activePath(all, "a1").map { it.id })
        assertEquals(listOf("u2", "a2"), ConversationTree.activePath(all, "a2").map { it.id })
        assertEquals(listOf("u2", "a3", "f1"), ConversationTree.activePath(all, "f1").map { it.id })
        assertEquals(emptyList<String>(), ConversationTree.activePath(all, null).map { it.id })
        assertEquals(emptyList<String>(), ConversationTree.activePath(all, "missing").map { it.id })
    }

    @Test
    fun `version info counts edited user and regenerated assistant siblings`() {
        val path = ConversationTree.withVersionInfo(
            ConversationTree.activePath(all, "f1"),
            all,
        )
        assertEquals(listOf("u2", "a3", "f1"), path.map { it.id })
        assertEquals(2, path[0].versionIndex)
        assertEquals(2, path[0].versionCount)
        assertEquals(2, path[1].versionIndex)
        assertEquals(2, path[1].versionCount)
        assertEquals(1, path[2].versionIndex)
        assertEquals(1, path[2].versionCount)

        val oldAssistantBranch = ConversationTree.withVersionInfo(
            ConversationTree.activePath(all, "a2"),
            all,
        )
        assertEquals(1, oldAssistantBranch[1].versionIndex)
        assertEquals(2, oldAssistantBranch[1].versionCount)
    }

    @Test
    fun `siblings share parent and role`() {
        val userVersions = ConversationTree.siblingsOf(all.first { it.id == "u1" }, all)
        assertEquals(listOf("u1", "u2"), userVersions.map { it.id })

        val assistantVersions = ConversationTree.siblingsOf(all.first { it.id == "a3" }, all)
        assertEquals(listOf("a2", "a3"), assistantVersions.map { it.id })
    }

    @Test
    fun `latest leaf descends through the newest child`() {
        assertEquals("f1", ConversationTree.latestLeaf("u2", all))
        assertEquals("a2", ConversationTree.latestLeaf("a2", all))
        assertEquals("a1", ConversationTree.latestLeaf("u1", all))
        assertEquals("f1", ConversationTree.latestLeaf("f1", all))
        assertNull(ConversationTree.latestLeaf("missing", all))
    }

    private fun message(
        id: String,
        parentId: String?,
        role: MessageRole,
        createdAt: Long,
    ): ChatMessage = ChatMessage(
        id = id,
        chatId = "chat",
        role = role,
        content = id,
        createdAt = createdAt,
        parentId = parentId,
    )
}

