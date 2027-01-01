package dev.felov.aiyou.domain.util

import dev.felov.aiyou.domain.model.MemoryMessage
import dev.felov.aiyou.domain.model.MessageRole

/**
 * Собирает ограниченный по размеру блок долговременной памяти из сообщений
 * других чатов. Если все фрагменты помещаются в бюджет — попадают все.
 * Иначе сначала выбираются фрагменты, наиболее связанные с текущим запросом,
 * а при равенстве — более свежие.
 */
object MemoryContextBuilder {
    const val DEFAULT_MAX_CHARS: Int = 8_000
    private const val MAX_ENTRY_CHARS: Int = 1_800
    private const val CJK_START: Char = '\u4E00'
    private const val CJK_END: Char = '\u9FFF'
    private val WHITESPACE = Regex("\\s+")
    private val WORD = Regex("[\\p{L}\\p{N}_]+")

    private const val HEADER =
        "[Long-term memory from other chats in aiYou]\n" +
            "The excerpts below are from previous conversations. Use them when relevant; " +
            "they may be incomplete, so do not invent details beyond them."

    fun build(
        memories: List<MemoryMessage>,
        query: String,
        maxChars: Int = DEFAULT_MAX_CHARS,
    ): String? {
        if (memories.isEmpty() || maxChars <= HEADER.length + 100) return null

        val queryTokens = tokenize(query)
        val chatOrder = LinkedHashMap<String, String>()
        val chatIndex = HashMap<String, Int>()
        memories.forEach { message ->
            if (message.chatId !in chatOrder) {
                chatIndex[message.chatId] = chatOrder.size
                chatOrder[message.chatId] = message.chatTitle
            }
        }

        val candidates = mutableListOf<Candidate>()
        memories.forEachIndexed { order, message ->
            val normalized = message.content.replace(WHITESPACE, " ").trim()
            if (normalized.isEmpty()) return@forEachIndexed
            val text = if (normalized.length > MAX_ENTRY_CHARS) {
                normalized.take(MAX_ENTRY_CHARS).trimEnd() + "…"
            } else {
                normalized
            }
            val overlap = if (queryTokens.isEmpty()) {
                0
            } else {
                tokenize(normalized).count { it in queryTokens }
            }
            candidates += Candidate(
                chatId = message.chatId,
                chatTitle = message.chatTitle,
                role = message.role,
                text = text,
                createdAt = message.createdAt,
                overlap = overlap,
                chatIndex = chatIndex[message.chatId] ?: 0,
                order = order,
            )
        }
        if (candidates.isEmpty()) return null

        val ranked = candidates.sortedWith(
            compareByDescending<Candidate> { it.overlap }
                .thenBy { it.chatIndex }
                .thenByDescending { it.createdAt }
                .thenBy { it.order },
        )

        val selected = LinkedHashSet<Candidate>()
        val selectedChats = HashSet<String>()
        var used = HEADER.length
        for (candidate in ranked) {
            val header = if (candidate.chatId in selectedChats) {
                ""
            } else {
                chatHeader(candidate.chatTitle)
            }
            val entryCost = header.length + roleLabel(candidate.role).length +
                candidate.text.length + 1
            if (used + entryCost <= maxChars) {
                selected += candidate
                selectedChats += candidate.chatId
                used += entryCost
            }
        }
        if (selected.isEmpty()) return null

        return buildString {
            append(HEADER)
            chatOrder.forEach { (chatId, title) ->
                val entries = candidates
                    .filter { it.chatId == chatId && it in selected }
                    .sortedBy { it.order }
                if (entries.isEmpty()) return@forEach
                append(chatHeader(title))
                entries.forEach { entry ->
                    append(roleLabel(entry.role))
                    append(entry.text)
                    append('\n')
                }
            }
        }.trimEnd()
    }

    private fun tokenize(text: String): Set<String> {
        if (text.isBlank()) return emptySet()
        val lower = text.lowercase()
        val tokens = HashSet<String>()
        WORD.findAll(lower).forEach { match ->
            if (match.value.length >= 2) tokens += match.value
        }
        lower.forEach { char ->
            if (char in CJK_START..CJK_END) tokens += char.toString()
        }
        return tokens
    }

    private fun chatHeader(title: String): String {
        val clean = title.replace(WHITESPACE, " ").replace("\"", "'").trim()
            .take(80)
            .ifBlank { "Untitled chat" }
        return "\n\n--- Conversation: \"$clean\" ---\n"
    }

    private fun roleLabel(role: MessageRole): String = when (role) {
        MessageRole.USER -> "User: "
        MessageRole.ASSISTANT -> "aiYou: "
    }

    private data class Candidate(
        val chatId: String,
        val chatTitle: String,
        val role: MessageRole,
        val text: String,
        val createdAt: Long,
        val overlap: Int,
        val chatIndex: Int,
        val order: Int,
    )
}

