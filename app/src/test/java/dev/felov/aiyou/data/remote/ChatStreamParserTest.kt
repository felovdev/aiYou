package dev.felov.aiyou.data.remote

import dev.felov.aiyou.domain.model.AiYouException
import dev.felov.aiyou.domain.model.AiErrorType
import dev.felov.aiyou.domain.model.CompletionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatStreamParserTest {
    private val parser = ChatStreamParser()

    @Test
    fun `parses content delta`() {
        val events = parser.parseLine(
            """data: {"id":"1","choices":[{"index":0,"delta":{"content":"Привет"},"finish_reason":null}]}""",
        )
        assertEquals(listOf(CompletionEvent.Delta(content = "Привет")), events)
    }

    @Test
    fun `parses DeepSeek reasoning content`() {
        val events = parser.parseLine(
            """data: {"choices":[{"delta":{"reasoning_content":"Размышляю","content":null},"finish_reason":null}]}""",
        )
        assertEquals(
            listOf(CompletionEvent.Delta(content = "", reasoning = "Размышляю")),
            events,
        )
    }

    @Test
    fun `parses both content and reasoning and alternative reasoning field`() {
        val events = parser.parseLine(
            """data: {"choices":[{"delta":{"reasoning":"Мысль","content":"Ответ"},"finish_reason":null}]}""",
        )
        assertEquals(
            listOf(CompletionEvent.Delta(content = "Ответ", reasoning = "Мысль")),
            events,
        )
    }

    @Test
    fun `emits delta and done from the final chunk`() {
        val events = parser.parseLine(
            """data: {"choices":[{"delta":{"content":"!"},"finish_reason":"stop"}]}""",
        )
        assertEquals(
            listOf(
                CompletionEvent.Delta(content = "!"),
                CompletionEvent.Done(finishReason = "stop"),
            ),
            events,
        )
    }

    @Test
    fun `handles DONE markers with and without data prefix`() {
        assertEquals(listOf(CompletionEvent.Done()), parser.parseLine("[DONE]"))
        assertEquals(listOf(CompletionEvent.Done()), parser.parseLine("data: [DONE]"))
    }

    @Test
    fun `ignores role-only chunks usage chunks and SSE metadata`() {
        assertTrue(
            parser.parseLine(
                """data: {"choices":[{"delta":{"role":"assistant"},"finish_reason":null}]}""",
            ).isEmpty(),
        )
        assertTrue(
            parser.parseLine(
                """data: {"choices":[],"usage":{"prompt_tokens":10,"completion_tokens":5}}""",
            ).isEmpty(),
        )
        assertTrue(parser.parseLine(": keep-alive").isEmpty())
        assertTrue(parser.parseLine("event: message").isEmpty())
        assertTrue(parser.parseLine("").isEmpty())
        assertTrue(parser.parseLine("data: ping").isEmpty())
    }

    @Test
    fun `supports a complete non-streaming JSON response`() {
        val line =
            """{"id":"1","choices":[{"index":0,"message":{"role":"assistant","content":"Ответ"},"finish_reason":"stop"}]}"""
        assertEquals(
            listOf(
                CompletionEvent.Delta(content = "Ответ"),
                CompletionEvent.Done(finishReason = "stop"),
            ),
            parser.parseLine(line),
        )
    }

    @Test
    fun `skips null content but emits finish reason`() {
        val events = parser.parseLine(
            """data: {"choices":[{"delta":{"content":null,"reasoning_content":null},"finish_reason":"length"}]}""",
        )
        assertEquals(listOf(CompletionEvent.Done(finishReason = "length")), events)
    }

    @Test
    fun `throws a friendly error for an SSE error payload`() {
        val error = assertThrows(AiYouException::class.java) {
            parser.parseLine("""data: {"error":{"message":"Invalid API key","type":"auth_error"}}""")
        }
        assertEquals(AiErrorType.PROVIDER_ERROR, error.type)
        assertEquals("Invalid API key", error.detail)
        assertFalse(error.isLimit)
    }

    @Test
    fun `marks quota provider errors as limit errors for fallback`() {
        val error = assertThrows(AiYouException::class.java) {
            parser.parseLine(
                """data: {"error":{"message":"You exceeded your current quota","type":"insufficient_quota"}}""",
            )
        }
        assertEquals(AiErrorType.PROVIDER_ERROR, error.type)
        assertTrue(error.isLimit)
    }

    @Test
    fun `throws on malformed JSON stream data`() {
        val error = assertThrows(AiYouException::class.java) {
            parser.parseLine("""data: {"choices":[{"delta":""")
        }
        assertEquals(AiErrorType.STREAM_CORRUPTED, error.type)
    }
}
