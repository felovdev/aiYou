package dev.felov.aiyou.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EndpointUrlTest {
    @Test
    fun `origin normalizes default ports and lowercases host`() {
        assertEquals("https://api.openai.com:443", EndpointUrl.originOf("https://api.openai.com/v1"))
        assertEquals(
            "https://api.openai.com:443",
            EndpointUrl.originOf("https://API.OPENAI.COM/other/path"),
        )
        assertEquals(
            "http://localhost:11434",
            EndpointUrl.originOf("http://localhost:11434/v1"),
        )
        assertEquals(
            "https://api.openai.com:8443",
            EndpointUrl.originOf("https://api.openai.com:8443/v1"),
        )
    }

    @Test
    fun `invalid URLs have no origin`() {
        assertNull(EndpointUrl.originOf("not a url"))
        assertNull(EndpointUrl.originOf(""))
        assertNull(EndpointUrl.originOf("ftp://example.com"))
        assertNull(EndpointUrl.originOf("https:///v1"))
    }

    @Test
    fun `private and loopback hosts are detected as local`() {
        assertTrue(EndpointUrl.isLocal("http://localhost:11434/v1"))
        assertTrue(EndpointUrl.isLocal("http://127.0.0.1:1234/v1"))
        assertTrue(EndpointUrl.isLocal("http://10.0.2.2:8080/v1"))
        assertTrue(EndpointUrl.isLocal("http://192.168.1.50:8080/v1"))
        assertTrue(EndpointUrl.isLocal("http://172.16.0.1:8080/v1"))
        assertTrue(EndpointUrl.isLocal("http://my-pc.local:8080/v1"))
    }

    @Test
    fun `public hosts are not local`() {
        assertFalse(EndpointUrl.isLocal("https://api.openai.com/v1"))
        assertFalse(EndpointUrl.isLocal("https://api.deepseek.com/v1"))
        assertFalse(EndpointUrl.isLocal("http://172.32.0.1:8080/v1"))
        assertFalse(EndpointUrl.isLocal("http://8.8.8.8/v1"))
        assertFalse(EndpointUrl.isLocal("not a url"))
    }

    @Test
    fun `http URL validation accepts only http and https hosts`() {
        assertTrue(EndpointUrl.isValidHttpUrl("https://api.openai.com/v1"))
        assertTrue(EndpointUrl.isValidHttpUrl("http://10.0.2.2:11434/v1"))
        assertFalse(EndpointUrl.isValidHttpUrl("api.openai.com/v1"))
        assertFalse(EndpointUrl.isValidHttpUrl("ftp://example.com"))
        assertFalse(EndpointUrl.isValidHttpUrl(""))
    }
}

