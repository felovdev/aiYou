package dev.felov.aiyou.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemePaletteTest {
    @Test
    fun `palette ids are unique and unknown ids fall back to default`() {
        val ids = ThemePalette.entries.map { it.id }
        assertEquals(8, ids.size)
        assertEquals(ids.size, ids.distinct().size)
        assertEquals(ThemePalette.TEAL, ThemePalette.fromId("teal"))
        assertEquals(ThemePalette.DEFAULT, ThemePalette.fromId(null))
        assertEquals(ThemePalette.DEFAULT, ThemePalette.fromId("missing"))
    }
}

