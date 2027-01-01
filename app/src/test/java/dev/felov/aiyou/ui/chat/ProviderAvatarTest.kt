package dev.felov.aiyou.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderAvatarTest {
    @Test
    fun `provider avatar initials reflect the user-defined profile name`() {
        assertEquals("MP", providerInitials("My Provider"))
        assertEquals("HS", providerInitials("Home server"))
        assertEquals("DE", providerInitials("deepseek"))
        assertEquals("AB", providerInitials("  alpha-beta  "))
        assertEquals("", providerInitials("   "))
    }
}

