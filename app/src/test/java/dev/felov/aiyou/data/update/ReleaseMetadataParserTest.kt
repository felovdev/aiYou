package dev.felov.aiyou.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseMetadataParserTest {
    private val hash = "b32c5fe2a7121c73ea7fc7eb6a36d0617259be9f42963da1c94e67e9faba81cf"

    @Test
    fun `parses workflow release notes marker and checksum`() {
        val notes = """
            Автоматическая сборка aiYou из коммита `0693bcf`.

            - Версия: **1.0.3** (versionCode 4)
            - Тип сборки: **Release (подписан)**
            - SHA-256: `$hash`
            - Файл: `aiYou.apk`

            Исходный код распространяется по лицензии GPL-3.0.

            <!-- aiYou:versionCode=4;versionName=1.0.3 -->
        """.trimIndent()

        val metadata = ReleaseMetadataParser.parse(notes)
        assertEquals(4L, metadata?.versionCode)
        assertEquals("1.0.3", metadata?.versionName)
        assertEquals(hash, metadata?.sha256)
    }

    @Test
    fun `checksum is optional`() {
        val metadata = ReleaseMetadataParser.parse(
            "Build notes\n<!-- aiYou:versionCode=7;versionName=1.0.6 -->\n",
        )
        assertEquals(7L, metadata?.versionCode)
        assertEquals("1.0.6", metadata?.versionName)
        assertNull(metadata?.sha256)
    }

    @Test
    fun `release without marker is ignored`() {
        assertNull(ReleaseMetadataParser.parse("Initial release without updater metadata"))
        assertNull(ReleaseMetadataParser.parse("<!-- aiYou:versionCode=abc;versionName=1.0 -->"))
    }
}

