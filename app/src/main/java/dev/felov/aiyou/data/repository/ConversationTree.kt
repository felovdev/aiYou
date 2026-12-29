package dev.felov.aiyou.data.repository

import dev.felov.aiyou.domain.model.ChatMessage

/**
 * Чистые операции над деревом сообщений. Список all должен быть упорядочен
 * по createdAt и rowid (в порядке вставки) — так его отдаёт DAO.
 */
internal object ConversationTree {
    fun activePath(all: List<ChatMessage>, activeLeafId: String?): List<ChatMessage> {
        if (activeLeafId == null) return emptyList()
        val byId = all.associateBy { it.id }
        val path = ArrayList<ChatMessage>()
        val visited = HashSet<String>()
        var current = byId[activeLeafId]
        while (current != null && visited.add(current.id)) {
            path += current
            current = current.parentId?.let(byId::get)
        }
        path.reverse()
        return path
    }

    fun withVersionInfo(
        path: List<ChatMessage>,
        all: List<ChatMessage>,
    ): List<ChatMessage> = path.map { message ->
        val siblings = siblingsOf(message, all)
        val index = siblings.indexOfFirst { it.id == message.id }
        message.copy(
            versionIndex = if (index >= 0) index + 1 else 1,
            versionCount = siblings.size.coerceAtLeast(1),
        )
    }

    fun siblingsOf(message: ChatMessage, all: List<ChatMessage>): List<ChatMessage> =
        all.filter {
            it.chatId == message.chatId &&
                it.role == message.role &&
                it.parentId == message.parentId
        }

    /**
     * Возвращает последний (самый новый) лист в поддереве сообщения startId.
     */
    fun latestLeaf(startId: String, all: List<ChatMessage>): String? {
        var current = all.firstOrNull { it.id == startId } ?: return null
        val visited = HashSet<String>()
        while (visited.add(current.id)) {
            val children = all.filter { it.parentId == current.id }
            val next = children.lastOrNull() ?: return current.id
            current = next
        }
        return current.id
    }
}

