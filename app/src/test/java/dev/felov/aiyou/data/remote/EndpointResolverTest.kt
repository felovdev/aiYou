package dev.felov.aiyou.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EndpointResolverTest {
    @Test
    fun `appends chat completions endpoint to versioned base URL`() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            resolve("https://api.openai.com/v1"),
        )
    }

    @Test
    fun `ignores trailing slash and surrounding whitespace`() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            resolve("  https://api.deepseek.com/v1/  "),
        )
    }

    @Test
    fun `adds v1 for a bare host`() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            resolve("https://api.openai.com"),
        )
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            resolve("https://api.openai.com/"),
        )
    }

    @Test
    fun `keeps a full chat completions URL unchanged`() {
        assertEquals(
            "https://gateway.example.com/v1/chat/completions",
            resolve("https://gateway.example.com/v1/chat/completions"),
        )
        assertEquals(
            "https://gateway.example.com/v1/chat/completions",
            resolve("https://gateway.example.com/v1/chat/completions/"),
        )
    }

    @Test
    fun `appends endpoint to a custom path and preserves query`() {
        assertEquals(
            "https://gateway.example.com/openai/v1/chat/completions",
            resolve("https://gateway.example.com/openai/v1"),
        )
        assertEquals(
            "https://gateway.example.com/v1/chat/completions?api-version=2024",
            resolve("https://gateway.example.com/v1/chat/completions?api-version=2024"),
        )
    }

    @Test
    fun `supports local HTTP servers`() {
        assertEquals(
            "http://10.0.2.2:11434/v1/chat/completions",
            resolve("http://10.0.2.2:11434/v1"),
        )
        assertEquals(
            "http://localhost:1234/v1/chat/completions",
            resolve("http://localhost:1234"),
        )
    }

    @Test
    fun `rejects empty and scheme-less base URLs`() {
        assertThrows(IllegalArgumentException::class.java) { resolve("   ") }
        assertThrows(IllegalArgumentException::class.java) { resolve("api.openai.com/v1") }
        assertThrows(IllegalArgumentException::class.java) { resolve("ftp://example.com/v1") }
    }

    private fun resolve(raw: String): String =
        EndpointResolver.resolveChatCompletionsUrl(raw)
}

