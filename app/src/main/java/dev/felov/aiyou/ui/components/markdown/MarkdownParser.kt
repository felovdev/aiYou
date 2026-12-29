package dev.felov.aiyou.ui.components.markdown

enum class TableAlignment {
    LEFT,
    CENTER,
    RIGHT,
}

data class ListEntry(
    val text: String,
    val level: Int,
    val number: Int? = null,
)

sealed interface MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class BulletList(val items: List<ListEntry>) : MarkdownBlock
    data class OrderedList(val items: List<ListEntry>) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Code(val language: String, val code: String) : MarkdownBlock
    data class Table(
        val headers: List<String>,
        val rows: List<List<String>>,
        val alignments: List<TableAlignment>,
    ) : MarkdownBlock

    data object Divider : MarkdownBlock
}

/**
 * Небольшой, но покрывающий типичные ответы LLM Markdown-парсер.
 * Умеет работать с незакрытым блоком кода — это важно во время стриминга.
 */
object MarkdownParser {
    private val FENCE = Regex("^(`{3,}|~{3,})\\s*(.*)$")
    private val HEADING = Regex("^(#{1,6})\\s+(.+)$")
    private val DIVIDER = Regex("^([-*_])(?:\\s*\\1){2,}$")
    private val QUOTE = Regex("^>\\s?(.*)$")
    private val BULLET = Regex("^([ \\t]*)([-*+])\\s+(.*)$")
    private val ORDERED = Regex("^([ \\t]*)(\\d{1,4})[.)]\\s+(.*)$")
    private val TABLE_SEPARATOR_CELL = Regex("^:?-{3,}:?$")

    fun parse(markdown: String): List<MarkdownBlock> {
        val lines = markdown
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
        val blocks = mutableListOf<MarkdownBlock>()
        var index = 0

        while (index < lines.size) {
            val trimmed = lines[index].trim()
            if (trimmed.isEmpty()) {
                index++
                continue
            }

            val fenceOpener = FENCE.find(trimmed)
            if (fenceOpener != null) {
                val marker = fenceOpener.groupValues[1]
                val language = fenceOpener.groupValues[2]
                    .trim()
                    .substringBefore(' ')
                    .lowercase()
                val codeLines = mutableListOf<String>()
                index++
                while (index < lines.size) {
                    if (isClosingFence(lines[index].trim(), marker)) {
                        index++
                        break
                    }
                    codeLines.add(lines[index])
                    index++
                }
                blocks += MarkdownBlock.Code(
                    language = language,
                    code = codeLines.joinToString("\n"),
                )
                continue
            }

            val heading = HEADING.matchEntire(trimmed)
            if (heading != null) {
                val text = heading.groupValues[2]
                    .replace(Regex("\\s+#+\\s*$"), "")
                    .trim()
                if (text.isNotEmpty()) {
                    blocks += MarkdownBlock.Heading(
                        level = heading.groupValues[1].length,
                        text = text,
                    )
                }
                index++
                continue
            }

            if (DIVIDER.matches(trimmed)) {
                blocks += MarkdownBlock.Divider
                index++
                continue
            }

            if (isTableStart(lines, index)) {
                val headers = splitTableRow(lines[index])
                val separatorCells = splitTableRow(lines[index + 1])
                val alignments = headers.indices.map { column ->
                    parseAlignment(separatorCells.getOrElse(column) { "---" })
                }
                val rows = mutableListOf<List<String>>()
                index += 2
                while (index < lines.size) {
                    val rowLine = lines[index]
                    if (rowLine.isBlank() || !rowLine.contains('|')) break
                    val cells = splitTableRow(rowLine)
                    rows += headers.indices.map { column -> cells.getOrElse(column) { "" } }
                    index++
                }
                blocks += MarkdownBlock.Table(
                    headers = headers,
                    rows = rows,
                    alignments = alignments,
                )
                continue
            }

            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (index < lines.size) {
                    val current = lines[index].trim()
                    if (current.startsWith(">")) {
                        quoteLines += QUOTE.matchEntire(current)?.groupValues?.get(1).orEmpty()
                        index++
                    } else if (
                        current.isEmpty() &&
                        index + 1 < lines.size &&
                        lines[index + 1].trim().startsWith(">")
                    ) {
                        quoteLines += ""
                        index++
                    } else {
                        break
                    }
                }
                blocks += MarkdownBlock.Quote(quoteLines.joinToString("\n").trimEnd())
                continue
            }

            if (BULLET.matches(lines[index])) {
                val items = mutableListOf<ListEntry>()
                while (index < lines.size) {
                    val match = BULLET.matchEntire(lines[index]) ?: break
                    items += ListEntry(
                        text = match.groupValues[3].trim(),
                        level = indentLevel(match.groupValues[1]),
                    )
                    index++
                }
                blocks += MarkdownBlock.BulletList(items)
                continue
            }

            val orderedMatch = ORDERED.matchEntire(lines[index])
            if (orderedMatch != null) {
                val items = mutableListOf<ListEntry>()
                while (index < lines.size) {
                    val match = ORDERED.matchEntire(lines[index]) ?: break
                    items += ListEntry(
                        text = match.groupValues[3].trim(),
                        level = indentLevel(match.groupValues[1]),
                        number = match.groupValues[2].toIntOrNull() ?: (items.size + 1),
                    )
                    index++
                }
                blocks += MarkdownBlock.OrderedList(items)
                continue
            }

            val paragraphLines = mutableListOf<String>()
            while (index < lines.size && !isBlockStart(lines, index)) {
                paragraphLines += lines[index].trim()
                index++
            }
            if (paragraphLines.isNotEmpty()) {
                blocks += MarkdownBlock.Paragraph(paragraphLines.joinToString("\n"))
            } else {
                // Страховка от бесконечного цикла на неожиданной конструкции.
                index++
            }
        }

        return blocks
    }

    internal fun splitTableRow(raw: String): List<String> {
        var line = raw.trim()
        if (line.startsWith("|")) line = line.removePrefix("|")
        if (line.endsWith("|") && !line.endsWith("\\|")) line = line.dropLast(1)

        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var insideCode = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            if (char == '\\' && index + 1 < line.length && line[index + 1] == '|') {
                current.append('|')
                index += 2
                continue
            }
            if (char == '`') insideCode = !insideCode
            if (char == '|' && !insideCode) {
                cells += current.toString().trim()
                current.clear()
            } else {
                current.append(char)
            }
            index++
        }
        cells += current.toString().trim()
        return cells
    }

    private fun isBlockStart(lines: List<String>, index: Int): Boolean {
        val line = lines[index]
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return true
        if (FENCE.containsMatchIn(trimmed)) return true
        if (HEADING.matches(trimmed)) return true
        if (DIVIDER.matches(trimmed)) return true
        if (trimmed.startsWith(">")) return true
        if (BULLET.matches(line)) return true
        if (ORDERED.matches(line)) return true
        if (isTableStart(lines, index)) return true
        return false
    }

    private fun isTableStart(lines: List<String>, index: Int): Boolean {
        if (index + 1 >= lines.size) return false
        val headerLine = lines[index]
        val separatorLine = lines[index + 1]
        if (!headerLine.contains('|') || !separatorLine.contains('|')) return false
        val headers = splitTableRow(headerLine)
        val separators = splitTableRow(separatorLine)
        return headers.isNotEmpty() &&
            separators.isNotEmpty() &&
            separators.all { TABLE_SEPARATOR_CELL.matches(it) }
    }

    private fun parseAlignment(cell: String): TableAlignment = when {
        cell.startsWith(":") && cell.endsWith(":") -> TableAlignment.CENTER
        cell.endsWith(":") -> TableAlignment.RIGHT
        else -> TableAlignment.LEFT
    }

    private fun isClosingFence(candidate: String, opener: String): Boolean {
        val fenceChar = opener.first()
        val count = candidate.takeWhile { it == fenceChar }.length
        return count >= opener.length && candidate.drop(count).isBlank()
    }

    private fun indentLevel(indent: String): Int {
        val width = indent.fold(0) { total, char -> total + if (char == '\t') 4 else 1 }
        return (width / 2).coerceIn(0, 3)
    }
}
