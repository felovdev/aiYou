package dev.felov.aiyou.ui.components.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeFilesTest {
    @Test
    fun `download extension follows code fence language`() {
        assertEquals("kt", codeExtensionFor("kotlin"))
        assertEquals("kt", codeExtensionFor("language-kts"))
        assertEquals("py", codeExtensionFor("python"))
        assertEquals("js", codeExtensionFor("JavaScript"))
        assertEquals("html", codeExtensionFor("html"))
        assertEquals("html", codeExtensionFor("", isHtml = true))
        assertEquals("sql", codeExtensionFor("postgresql"))
        assertEquals("txt", codeExtensionFor("unknown-language"))
    }

    @Test
    fun `download filename has aiyou prefix and correct suffix`() {
        val name = codeDownloadFileName("python", nowMillis = 1_700_000_000_000L)
        assertTrue(name.startsWith("aiyou_"))
        assertTrue(name.endsWith(".py"))
    }

    @Test
    fun `html preview is enabled for html svg and html-looking untagged code`() {
        assertTrue(isHtmlPreviewCode("html", "<div>Hello</div>"))
        assertTrue(isHtmlPreviewCode("htm", "<div>Hello</div>"))
        assertTrue(isHtmlPreviewCode("svg", "<svg></svg>"))
        assertTrue(isHtmlPreviewCode("", "<!DOCTYPE html><html></html>"))
        assertTrue(isHtmlPreviewCode("xml", "<html><body>Hi</body></html>"))
        assertFalse(isHtmlPreviewCode("kotlin", "fun main() {}"))
        assertFalse(isHtmlPreviewCode("", "print('hello')"))
    }
}

