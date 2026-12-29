package dev.felov.aiyou.domain.util

/**
 * Локально и бесплатно строит короткий заголовок из первого сообщения.
 * Сетевой запрос для этого не нужен, поэтому чат получает имя мгновенно.
 */
class ChatTitleGenerator {
    fun generate(firstMessage: String): String {
        val prepared = stripMarkdown(firstMessage)
        val firstLine = prepared.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: return DEFAULT_TITLE

        val line = firstLine.replace(WHITESPACE, " ").trim()
        if (line.isEmpty()) return DEFAULT_TITLE
        if (line.length <= MAX_LENGTH) return line

        val candidate = line.take(MAX_LENGTH)
        val lastSpace = candidate.lastIndexOf(' ')
        val cut = if (lastSpace >= MAX_LENGTH / 2) {
            candidate.substring(0, lastSpace)
        } else {
            candidate
        }
        val trimmed = cut.trimEnd(' ', ',', ';', ':', '-', '—', '–')
        return if (trimmed.isEmpty()) DEFAULT_TITLE else "$trimmed…"
    }

    private fun stripMarkdown(text: String): String {
        var result = text.replace(CODE_BLOCK, " ")
        result = result.replace(INLINE_CODE, "$1")
        result = result.replace(IMAGE, "$1")
        result = result.replace(LINK, "$1")
        result = result.replace(LINE_PREFIX, "")
        result = result.replace(BOLD_STARS, "$1")
        result = result.replace(BOLD_UNDERSCORES, "$1")
        result = result.replace(STRIKETHROUGH, "$1")
        result = result.replace(ITALIC_STAR, "$1")
        result = result.replace(ITALIC_UNDERSCORE, "$1")
        result = result.replace("`", "")
        return result
    }

    companion object {
        /**
         * Пустой заголовок — сигнал UI показать локализованное «Новый чат».
         * Так fallback-название не зависит от языка, выбранного при создании чата.
         */
        const val DEFAULT_TITLE = ""
        const val MAX_LENGTH = 44

        private val WHITESPACE = Regex("\\s+")
        private val CODE_BLOCK = Regex("```[\\s\\S]*?```")
        private val INLINE_CODE = Regex("`([^`]*)`")
        private val IMAGE = Regex("!\\[([^\\]]*)]\\([^)]*\\)")
        private val LINK = Regex("\\[([^\\]]+)]\\([^)]*\\)")
        private val LINE_PREFIX = Regex(
            "(?m)^\\s{0,3}(?:#{1,6}\\s+|>\\s?|(?:[-*+]|\\d{1,3}[.)])\\s+)",
        )
        private val BOLD_STARS = Regex("\\*\\*(.+?)\\*\\*")
        private val BOLD_UNDERSCORES = Regex("__(.+?)__")
        private val STRIKETHROUGH = Regex("~~(.+?)~~")
        private val ITALIC_STAR = Regex("(?<![\\w*])\\*(?!\\s)([^*\\n]+?)\\*(?!\\w)")
        private val ITALIC_UNDERSCORE = Regex("(?<![\\w_])_(?!\\s)([^_\\n]+?)_(?!\\w)")
    }
}
