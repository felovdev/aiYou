package dev.felov.aiyou.domain.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSystemPromptTest {
    @Test
    fun `app context is always present and default user prompt section is omitted`() {
        val prompt = AiSystemPrompt.build(userPrompt = "", memoryContext = null)
        assertTrue(prompt.startsWith("You are aiYou"))
        assertTrue(prompt.contains("aiYou Android app"))
        assertTrue(prompt.contains("chat screen"))
        assertTrue(prompt.contains("fenced block tagged html"))
        assertFalse(prompt.contains("[User-defined system prompt]"))
        assertFalse(prompt.contains("[Long-term memory"))
    }

    @Test
    fun `user prompt and memory are appended in order`() {
        val prompt = AiSystemPrompt.build(
            userPrompt = "Answer like a pirate.",
            memoryContext = "[Long-term memory test]\nUser: I like tea.",
        )
        val userMarker = prompt.indexOf("[User-defined system prompt]")
        val memoryMarker = prompt.indexOf("[Long-term memory test]")
        assertTrue(userMarker > 0)
        assertTrue(memoryMarker > userMarker)
        assertTrue(prompt.contains("Answer like a pirate."))
        assertTrue(prompt.contains("I like tea."))
    }
}

