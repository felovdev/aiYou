package dev.felov.aiyou.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AiErrorMapperTest {
    @Test
    fun `401 is explained without leaking noisy provider text`() {
        assertEquals(
            "Неверный API-ключ. Проверьте ключ в настройках.",
            AiErrorMapper.mapHttpError(401, """{"error":{"message":"Incorrect API key"}}"""),
        )
    }

    @Test
    fun `429 explains rate limits and quota`() {
        assertEquals(
            "Слишком много запросов или закончилась квота (429). Подождите и повторите.",
            AiErrorMapper.mapHttpError(429, """{"error":{"message":"rate limit"}}"""),
        )
    }

    @Test
    fun `400 appends the provider detail`() {
        assertEquals(
            "Некорректный запрос (400). unknown model",
            AiErrorMapper.mapHttpError(
                400,
                """{"error":{"message":"unknown model","type":"invalid_request_error"}}""",
            ),
        )
    }

    @Test
    fun `404 explains endpoint and model problems`() {
        val message = AiErrorMapper.mapHttpError(404, "<html>Not Found</html>")
        assertTrue(message.startsWith("Эндпоинт или модель не найдены (404)."))
        assertTrue(!message.contains("<html>"))
    }

    @Test
    fun `5xx is reported as a provider-side error`() {
        assertTrue(
            AiErrorMapper.mapHttpError(503, "Service Unavailable")
                .startsWith("Ошибка на стороне провайдера (503)."),
        )
    }

    @Test
    fun `extracts messages from nested and flat error bodies`() {
        assertEquals(
            "The model does not exist",
            AiErrorMapper.extractServerMessage(
                """{"error":{"message":"The model does not exist","code":"model_not_found"}}""",
            ),
        )
        assertEquals(
            "Something went wrong",
            AiErrorMapper.extractServerMessage("""{"error":"Something went wrong"}"""),
        )
        assertEquals(
            "Limit reached",
            AiErrorMapper.extractServerMessage("""{"message":"Limit reached"}"""),
        )
        assertEquals(null, AiErrorMapper.extractServerMessage(null))
    }

    @Test
    fun `network failures get actionable messages`() {
        assertTrue(
            AiErrorMapper.mapNetworkError(UnknownHostException("api.example.com"))
                .startsWith("Не удалось найти сервер."),
        )
        assertEquals(
            "Сервер не ответил вовремя. Проверьте подключение и повторите.",
            AiErrorMapper.mapNetworkError(SocketTimeoutException()),
        )
    }
}

