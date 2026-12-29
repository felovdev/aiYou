package dev.felov.aiyou.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatTitleGeneratorTest {
    private val generator = ChatTitleGenerator()

    @Test
    fun `blank input falls back to the localized-title marker`() {
        assertEquals(ChatTitleGenerator.DEFAULT_TITLE, generator.generate("   \n\t  "))
        assertEquals("", generator.generate("   \n\t  "))
    }

    @Test
    fun `uses the first non-empty line`() {
        assertEquals(
            "Привет! Как дела?",
            generator.generate("Привет! Как дела?\nРасскажи подробнее"),
        )
    }

    @Test
    fun `strips heading and emphasis markers`() {
        assertEquals(
            "План запуска",
            generator.generate("## План запуска\n\n1. **Исследовать** рынок"),
        )
    }

    @Test
    fun `keeps snake_case identifiers intact`() {
        assertEquals("snake_case_name", generator.generate("snake_case_name"))
    }

    @Test
    fun `replaces markdown links with their labels`() {
        assertEquals(
            "Документация",
            generator.generate("[Документация](https://example.com/docs)"),
        )
    }

    @Test
    fun `ignores a leading fenced code block`() {
        val message = "```kotlin\nval answer = 42\n```\nВот решение"
        assertEquals("Вот решение", generator.generate(message))
    }

    @Test
    fun `falls back when the message consists only of code`() {
        assertEquals("", generator.generate("```kotlin\nfun main() {}\n```"))
    }

    @Test
    fun `collapses repeated whitespace`() {
        assertEquals("Привет мир", generator.generate("  Привет   мир  "))
    }

    @Test
    fun `long messages are shortened at a word boundary with an ellipsis`() {
        val message =
            "Объясни, пожалуйста, как устроен принцип работы трансформеров " +
                "в современных языковых моделях"
        val title = generator.generate(message)

        assertTrue(title.length <= ChatTitleGenerator.MAX_LENGTH + 1)
        assertTrue(title.endsWith("…"))
        assertFalse(title.contains("  "))
        assertFalse(title.trimEnd('…').endsWith(" "))
    }
}
