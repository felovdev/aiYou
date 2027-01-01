package dev.felov.aiyou.data.repository

import dev.felov.aiyou.data.prefs.SettingsStore
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.model.AppLanguage
import dev.felov.aiyou.domain.model.AssistantMessageStyle
import dev.felov.aiyou.domain.model.ThemeMode
import dev.felov.aiyou.domain.model.ThemePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class SettingsRepositoryImplTest {
    private val store = FakeSettingsStore()
    private val repository = SettingsRepositoryImpl(store)

    @Test
    fun `defaults are empty, secure and have no system prompt`() {
        val settings = repository.settings.value
        assertTrue(settings.profiles.isEmpty())
        assertNull(settings.activeProfile)
        assertNull(settings.activeProfileId)
        assertEquals("", settings.systemPrompt)
        assertEquals(AiSettings.DEFAULT_TEMPERATURE, settings.temperature, 0.0001f)
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(ThemePalette.INDIGO, settings.palette)
        assertEquals(AppLanguage.SYSTEM, settings.language)
        assertTrue(settings.dynamicColor)
        assertFalse(settings.autoSwitchOnLimit)
        assertFalse(settings.memoryEnabled)
        assertEquals(AssistantMessageStyle.BUBBLE, settings.assistantStyle)
        assertTrue(settings.showAssistantAvatar)
    }

    @Test
    fun `profiles are added, activated, updated and removed with persistence`() {
        val first = profile("a", key = "key-a")
        val second = profile("b", key = "key-b")

        repository.saveProfile(first)
        assertEquals(listOf("a"), repository.settings.value.profiles.map { it.id })
        assertEquals("a", repository.settings.value.activeProfileId)
        assertEquals("Profile a", repository.settings.value.activeProfile?.name)

        repository.saveProfile(second)
        assertEquals(listOf("a", "b"), repository.settings.value.profiles.map { it.id })
        assertEquals("a", repository.settings.value.activeProfileId)

        repository.setActiveProfile("b")
        assertEquals("b", repository.settings.value.activeProfileId)

        repository.saveProfile(second.copy(model = "updated-model", apiKey = "key-b2"))
        assertEquals(2, repository.settings.value.profiles.size)
        assertEquals("updated-model", repository.settings.value.profiles[1].model)
        assertEquals("key-b2", repository.settings.value.profiles[1].apiKey)
        assertEquals("b", repository.settings.value.activeProfileId)

        repository.setActiveProfile("missing")
        assertEquals("b", repository.settings.value.activeProfileId)

        repository.removeProfile("b")
        assertEquals(listOf("a"), repository.settings.value.profiles.map { it.id })
        assertEquals("a", repository.settings.value.activeProfileId)

        val restored = SettingsRepositoryImpl(store).settings.value
        assertEquals(listOf("a"), restored.profiles.map { it.id })
        assertEquals("key-a", restored.profiles.single().apiKey)
        assertEquals("a", restored.activeProfileId)

        repository.removeProfile("a")
        assertTrue(repository.settings.value.profiles.isEmpty())
        assertNull(repository.settings.value.activeProfileId)
        assertNull(SettingsRepositoryImpl(store).settings.value.activeProfile)
    }

    @Test
    fun `removing an inactive profile keeps the active one`() {
        val a = profile("a")
        val b = profile("b")
        val c = profile("c")
        repository.saveProfile(a)
        repository.saveProfile(b)
        repository.saveProfile(c)
        repository.setActiveProfile("b")

        repository.removeProfile("c")
        assertEquals("b", repository.settings.value.activeProfileId)
        assertEquals(listOf("a", "b"), repository.settings.value.profiles.map { it.id })
    }

    @Test
    fun `system prompt defaults empty and can be changed or cleared`() {
        repository.setSystemPrompt("Be concise.")
        assertEquals("Be concise.", repository.settings.value.systemPrompt)
        assertEquals("Be concise.", SettingsRepositoryImpl(store).settings.value.systemPrompt)

        repository.setSystemPrompt("")
        assertEquals("", repository.settings.value.systemPrompt)
        assertEquals("", SettingsRepositoryImpl(store).settings.value.systemPrompt)
    }

    @Test
    fun `temperature is clamped and persisted`() {
        repository.setTemperature(5f)
        assertEquals(2f, repository.settings.value.temperature, 0.0001f)
        repository.setTemperature(-3f)
        assertEquals(0f, repository.settings.value.temperature, 0.0001f)
        repository.setTemperature(0.65f)
        assertEquals(0.65f, repository.settings.value.temperature, 0.0001f)
        assertEquals(0.65f, SettingsRepositoryImpl(store).settings.value.temperature, 0.0001f)
    }

    @Test
    fun `theme language auto switch palette and dynamic color persist`() {
        repository.setThemeMode(ThemeMode.DARK)
        repository.setLanguage(AppLanguage.CHINESE)
        repository.setAutoSwitchOnLimit(true)
        repository.selectPalette(ThemePalette.TEAL.id)

        assertEquals(ThemeMode.DARK, repository.settings.value.themeMode)
        assertEquals(AppLanguage.CHINESE, repository.settings.value.language)
        assertTrue(repository.settings.value.autoSwitchOnLimit)
        assertEquals(ThemePalette.TEAL, repository.settings.value.palette)
        assertFalse(repository.settings.value.dynamicColor)

        repository.setDynamicColor(true)
        assertEquals(ThemePalette.TEAL, repository.settings.value.palette)
        assertTrue(repository.settings.value.dynamicColor)

        val restored = SettingsRepositoryImpl(store).settings.value
        assertEquals(ThemeMode.DARK, restored.themeMode)
        assertEquals(AppLanguage.CHINESE, restored.language)
        assertTrue(restored.autoSwitchOnLimit)
        assertEquals(ThemePalette.TEAL, restored.palette)
        assertTrue(restored.dynamicColor)
    }

    @Test
    fun `unknown palette falls back to the default and disables wallpaper mode`() {
        repository.setDynamicColor(true)
        repository.selectPalette("unknown-palette")
        assertEquals(ThemePalette.DEFAULT, repository.settings.value.palette)
        assertFalse(repository.settings.value.dynamicColor)
    }

    @Test
    fun `multiple API keys are stored in their own profiles`() {
        repository.saveProfile(
            ApiProfile(
                id = "p1",
                name = "First",
                baseUrl = "https://first.example.com/v1",
                model = "model-1",
                apiKey = "secret-1",
            ),
        )
        repository.saveProfile(
            ApiProfile(
                id = "p2",
                name = "Second",
                baseUrl = "https://second.example.com/v1",
                model = "model-2",
                apiKey = "secret-2",
            ),
        )

        val restored = SettingsRepositoryImpl(store).settings.value
        assertEquals(listOf("secret-1", "secret-2"), restored.profiles.map { it.apiKey })
    }

    @Test
    fun `legacy single-provider settings migrate into the first API profile`() {
        val origin = "https://api.deepseek.com:443"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(origin.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }

        val legacyStore = FakeSettingsStore()
        legacyStore.putString("base_url", "https://api.deepseek.com/v1")
        legacyStore.putString("model", "deepseek-chat")
        legacyStore.putString("api_key_$digest", "old-secret")

        val migrated = SettingsRepositoryImpl(legacyStore).settings.value
        assertEquals(1, migrated.profiles.size)
        val profile = migrated.profiles.single()
        assertEquals("api.deepseek.com", profile.name)
        assertEquals("https://api.deepseek.com/v1", profile.baseUrl)
        assertEquals("deepseek-chat", profile.model)
        assertEquals("old-secret", profile.apiKey)
        assertEquals(profile.id, migrated.activeProfileId)

        val restored = SettingsRepositoryImpl(legacyStore).settings.value
        assertEquals(profile.id, restored.profiles.single().id)
        assertEquals("old-secret", restored.profiles.single().apiKey)
    }

    @Test
    fun `memory and message appearance persist`() {
        repository.setMemoryEnabled(true)
        repository.setAssistantStyle(AssistantMessageStyle.PLAIN)
        repository.setShowAssistantAvatar(false)

        val restored = SettingsRepositoryImpl(store).settings.value
        assertTrue(restored.memoryEnabled)
        assertEquals(AssistantMessageStyle.PLAIN, restored.assistantStyle)
        assertFalse(restored.showAssistantAvatar)

        repository.setAssistantStyle(AssistantMessageStyle.BUBBLE)
        repository.setShowAssistantAvatar(true)
        val second = SettingsRepositoryImpl(store).settings.value
        assertEquals(AssistantMessageStyle.BUBBLE, second.assistantStyle)
        assertTrue(second.showAssistantAvatar)
        assertTrue(second.memoryEnabled)
    }

    private fun profile(
        id: String,
        key: String = "key-$id",
    ): ApiProfile = ApiProfile(
        id = id,
        name = "Profile $id",
        baseUrl = "https://$id.example.com/v1",
        model = "model-$id",
        apiKey = key,
    )
}

private class FakeSettingsStore : SettingsStore {
    private val strings = mutableMapOf<String, String>()
    private val floats = mutableMapOf<String, Float>()
    private val booleans = mutableMapOf<String, Boolean>()

    override fun getString(key: String, defaultValue: String): String =
        strings[key] ?: defaultValue

    override fun getFloat(key: String, defaultValue: Float): Float =
        floats[key] ?: defaultValue

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        booleans[key] ?: defaultValue

    override fun putString(key: String, value: String) {
        strings[key] = value
    }

    override fun putFloat(key: String, value: Float) {
        floats[key] = value
    }

    override fun putBoolean(key: String, value: Boolean) {
        booleans[key] = value
    }
}
