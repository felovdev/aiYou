package dev.felov.aiyou.domain.util

import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ApiProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiProfileFallbackTest {
    private val first = profile("first")
    private val second = profile("second")
    private val invalid = profile("invalid", model = "")
    private val fourth = profile("fourth")

    @Test
    fun `no profiles means no candidates`() {
        assertTrue(ApiProfileFallback.candidates(AiSettings()).isEmpty())
        assertTrue(ApiProfileFallback.candidates(AiSettings(autoSwitchOnLimit = true)).isEmpty())
    }

    @Test
    fun `fallback disabled uses only the active profile`() {
        val settings = settings(
            activeId = "first",
            autoSwitch = false,
            profiles = listOf(first, second, fourth),
        )
        assertEquals(listOf("first"), ApiProfileFallback.candidates(settings).map { it.id })
    }

    @Test
    fun `fallback enabled tries configured profiles in cyclic order`() {
        val settings = settings(
            activeId = "first",
            autoSwitch = true,
            profiles = listOf(first, second, invalid, fourth),
        )
        assertEquals(
            listOf("first", "second", "fourth"),
            ApiProfileFallback.candidates(settings).map { it.id },
        )
    }

    @Test
    fun `fallback wraps around the end of the list`() {
        val settings = settings(
            activeId = "fourth",
            autoSwitch = true,
            profiles = listOf(first, second, invalid, fourth),
        )
        assertEquals(
            listOf("fourth", "first", "second"),
            ApiProfileFallback.candidates(settings).map { it.id },
        )

        val fromMiddle = settings.copy(activeProfileId = "second")
        assertEquals(
            listOf("second", "fourth", "first"),
            ApiProfileFallback.candidates(fromMiddle).map { it.id },
        )
    }

    @Test
    fun `single profile stays the only candidate`() {
        val settings = settings(
            activeId = "first",
            autoSwitch = true,
            profiles = listOf(first),
        )
        assertEquals(listOf("first"), ApiProfileFallback.candidates(settings).map { it.id })
    }

    @Test
    fun `active profile without auto switch stays first even when others are configured`() {
        val settings = settings(
            activeId = null,
            autoSwitch = false,
            profiles = listOf(invalid, second),
        )
        assertEquals(listOf("invalid"), ApiProfileFallback.candidates(settings).map { it.id })
    }

    private fun settings(
        activeId: String?,
        autoSwitch: Boolean,
        profiles: List<ApiProfile>,
    ): AiSettings = AiSettings(
        profiles = profiles,
        activeProfileId = activeId,
        autoSwitchOnLimit = autoSwitch,
    )

    private fun profile(
        id: String,
        model: String = "model-$id",
    ): ApiProfile = ApiProfile(
        id = id,
        name = "Profile $id",
        baseUrl = "https://$id.example.com/v1",
        model = model,
    )
}

