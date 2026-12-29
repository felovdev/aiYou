package dev.felov.aiyou.ui.components.markdown

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownParserTest {
    @Test
    fun `parses heading and multi-line paragraph`() {
        val blocks = MarkdownParser.parse("## Заголовок\n\nПервый абзац\nвторая строка")
        assertEquals(
            listOf(
                MarkdownBlock.Heading(level = 2, text = "Заголовок"),
                MarkdownBlock.Paragraph("Первый абзац\nвторая строка"),
            ),
            blocks,
        )
    }

    @Test
    fun `paragraph stops before the next block`() {
        val blocks = MarkdownParser.parse("Вступление\n## Раздел")
        assertEquals(
            listOf(
                MarkdownBlock.Paragraph("Вступление"),
                MarkdownBlock.Heading(level = 2, text = "Раздел"),
            ),
            blocks,
        )
    }

    @Test
    fun `parses fenced code preserving indentation and language`() {
        val blocks = MarkdownParser.parse(
            "```kotlin\nfun main() {\n    println(\"Hi\")\n}\n```",
        )
        assertEquals(
            listOf(
                MarkdownBlock.Code(
                    language = "kotlin",
                    code = "fun main() {\n    println(\"Hi\")\n}",
                ),
            ),
            blocks,
        )
    }

    @Test
    fun `unclosed code fence is rendered while streaming`() {
        val blocks = MarkdownParser.parse("```python\nprint(1)\nprint(2)")
        assertEquals(
            listOf(MarkdownBlock.Code(language = "python", code = "print(1)\nprint(2)")),
            blocks,
        )
    }

    @Test
    fun `parses table with alignments and padding of short rows`() {
        val markdown = """
            | Модель | Цена | Комментарий |
            |:---|---:|:---:|
            | A | 10 | дёшево |
            | B | 20 |
        """.trimIndent()

        val blocks = MarkdownParser.parse(markdown)
        assertEquals(
            listOf(
                MarkdownBlock.Table(
                    headers = listOf("Модель", "Цена", "Комментарий"),
                    rows = listOf(
                        listOf("A", "10", "дёшево"),
                        listOf("B", "20", ""),
                    ),
                    alignments = listOf(
                        TableAlignment.LEFT,
                        TableAlignment.RIGHT,
                        TableAlignment.CENTER,
                    ),
                ),
            ),
            blocks,
        )
    }

    @Test
    fun `splits table cells respecting escaped pipes and inline code`() {
        assertEquals(
            listOf("a | b", "`c|d`", "e"),
            MarkdownParser.splitTableRow("| a \\| b | `c|d` | e |"),
        )
    }

    @Test
    fun `pipes without a separator row stay a paragraph`() {
        val blocks = MarkdownParser.parse("a | b\nпросто текст")
        assertEquals(
            listOf(MarkdownBlock.Paragraph("a | b\nпросто текст")),
            blocks,
        )
    }

    @Test
    fun `parses nested bullets and ordered list items`() {
        val bullets = MarkdownParser.parse("- один\n  - вложенный\n- два")
        assertEquals(
            listOf(
                MarkdownBlock.BulletList(
                    listOf(
                        ListEntry(text = "один", level = 0),
                        ListEntry(text = "вложенный", level = 1),
                        ListEntry(text = "два", level = 0),
                    ),
                ),
            ),
            bullets,
        )

        val ordered = MarkdownParser.parse("1. Первый\n2. Второй")
        assertEquals(
            listOf(
                MarkdownBlock.OrderedList(
                    listOf(
                        ListEntry(text = "Первый", level = 0, number = 1),
                        ListEntry(text = "Второй", level = 0, number = 2),
                    ),
                ),
            ),
            ordered,
        )
    }

    @Test
    fun `parses quotes and dividers`() {
        val blocks = MarkdownParser.parse("> Цитата\n> Продолжение\n\n---")
        assertEquals(
            listOf(
                MarkdownBlock.Quote("Цитата\nПродолжение"),
                MarkdownBlock.Divider,
            ),
            blocks,
        )
    }

    @Test
    fun `empty and blank markdown produce no blocks`() {
        assertEquals(emptyList<MarkdownBlock>(), MarkdownParser.parse(""))
        assertEquals(emptyList<MarkdownBlock>(), MarkdownParser.parse("  \n\n\t "))
    }
}

