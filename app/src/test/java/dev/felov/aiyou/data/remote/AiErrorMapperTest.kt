package dev.felov.aiyou.data.remote

import dev.felov.aiyou.domain.model.AiErrorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class AiErrorMapperTest {
    @Test
    fun `401 maps to unauthorized and keeps provider detail`() {
        val error = AiErrorMapper.mapHttpError(
            401,
            """{"error":{"message":"Incorrect API key"}}""",
        )
        assertEquals(AiErrorType.HTTP_UNAUTHORIZED, error.type)
        assertEquals("Incorrect API key", error.detail)
        assertEquals(401, error.statusCode)
        assertFalse(error.isLimit)
    }

    @Test
    fun `429 and 402 are limit errors`() {
        val rateLimited = AiErrorMapper.mapHttpError(429, """{"error":{"message":"rate limit"}}""")
        assertEquals(AiErrorType.HTTP_RATE_LIMITED, rateLimited.type)
        assertTrue(rateLimited.isLimit)

        val payment = AiErrorMapper.mapHttpError(402, null)
        assertEquals(AiErrorType.HTTP_PAYMENT_REQUIRED, payment.type)
        assertTrue(payment.isLimit)
    }

    @Test
    fun `quota wording marks other statuses as limit errors`() {
        val quota = AiErrorMapper.mapHttpError(
            403,
            """{"error":{"message":"Your account has insufficient quota"}}""",
        )
        assertEquals(AiErrorType.HTTP_FORBIDDEN, quota.type)
        assertTrue(quota.isLimit)

        val permission = AiErrorMapper.mapHttpError(
            403,
            """{"error":{"message":"Forbidden"}}""",
        )
        assertFalse(permission.isLimit)
    }

    @Test
    fun `400 maps bad request and keeps detail`() {
        val error = AiErrorMapper.mapHttpError(
            400,
            """{"error":{"message":"unknown model","type":"invalid_request_error"}}""",
        )
        assertEquals(AiErrorType.HTTP_BAD_REQUEST, error.type)
        assertEquals("unknown model", error.detail)
        assertEquals(400, error.statusCode)
    }

    @Test
    fun `404 sanitizes an HTML body`() {
        val error = AiErrorMapper.mapHttpError(404, "<html><body>Not Found</body></html>")
        assertEquals(AiErrorType.HTTP_NOT_FOUND, error.type)
        assertEquals("Not Found", error.detail)
    }

    @Test
    fun `5xx and unknown statuses keep the numeric code`() {
        val unavailable = AiErrorMapper.mapHttpError(503, "Service Unavailable")
        assertEquals(AiErrorType.HTTP_SERVER_ERROR, unavailable.type)
        assertEquals(503, unavailable.statusCode)

        val teapot = AiErrorMapper.mapHttpError(418, null)
        assertEquals(AiErrorType.HTTP_UNKNOWN, teapot.type)
        assertEquals(418, teapot.statusCode)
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
        assertNull(AiErrorMapper.extractServerMessage(null))
    }

    @Test
    fun `network failures map to distinct error types`() {
        assertEquals(
            AiErrorType.NETWORK_UNKNOWN_HOST,
            AiErrorMapper.mapNetworkError(UnknownHostException("api.example.com")).type,
        )
        assertEquals(
            AiErrorType.NETWORK_TIMEOUT,
            AiErrorMapper.mapNetworkError(SocketTimeoutException()).type,
        )
        assertEquals(
            AiErrorType.NETWORK_CONNECT,
            AiErrorMapper.mapNetworkError(ConnectException()).type,
        )
        assertEquals(
            AiErrorType.NETWORK_SSL,
            AiErrorMapper.mapNetworkError(SSLException("handshake")).type,
        )
        assertEquals(
            AiErrorType.NETWORK_GENERIC,
            AiErrorMapper.mapNetworkError(IOException("other")).type,
        )
    }
}
