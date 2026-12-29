package dev.felov.aiyou.data.repository

import dev.felov.aiyou.data.prefs.SettingsStore
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ProviderPreset
import dev.felov.aiyou.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRepositoryImplTest {
    private val store = FakeSettingsStore()
    private val repository = SettingsRepositoryImpl(store)

    @Test
    fun `defaults point to DeepSeek and are secure by default`() {
        val settings = repository.settings.value
        assertEquals(ProviderPreset.DeepSeek.baseUrl, settings.baseUrl)
        assertEquals("deepseek-chat", settings.model)
        assertEquals(ProviderPreset.DeepSeek, settings.preset)
        assertEquals("", settings.apiKey)
        assertEquals(AiSettings.DEFAULT_TEMPERATURE, settings.temperature, 0.0001f)
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertTrue(settings.dynamicColor)
    }

    @Test
    fun `api keys are isolated per provider and restored on return`() {
        repository.setApiKey("deepseek-secret")

        repository.selectPreset(ProviderPreset.OpenAI)
        assertEquals(ProviderPreset.OpenAI.baseUrl, repository.settings.value.baseUrl)
        assertEquals("gpt-4o", repository.settings.value.model)
        assertEquals("", repository.settings.value.apiKey)

        repository.setApiKey("openai-secret")
        repository.selectPreset(ProviderPreset.DeepSeek)
        assertEquals("deepseek-secret", repository.settings.value.apiKey)
        assertEquals("deepseek-chat", repository.settings.value.model)

        repository.selectPreset(ProviderPreset.OpenAI)
        assertEquals("openai-secret", repository.settings.value.apiKey)
    }

    @Test
    fun `editing only the URL path keeps the key while a new host hides it`() {
        repository.setApiKey("secret")

        repository.setBaseUrl("https://api.deepseek.com/v1/")
        assertEquals("secret", repository.settings.value.apiKey)
        repository.setBaseUrl("https://api.deepseek.com/other/path")
        assertEquals("secret", repository.settings.value.apiKey)

        repository.setBaseUrl("https://api.openai.com/v1")
        assertEquals("", repository.settings.value.apiKey)
        assertEquals(ProviderPreset.OpenAI, repository.settings.value.preset)

        repository.setBaseUrl("https://api.deepseek.com/v1")
        assertEquals("secret", repository.settings.value.apiKey)
    }

    @Test
    fun `clearing the key removes it from the vault`() {
        repository.setApiKey("secret")
        repository.setApiKey("")

        repository.selectPreset(ProviderPreset.OpenAI)
        repository.selectPreset(ProviderPreset.DeepSeek)

        assertEquals("", repository.settings.value.apiKey)
        assertTrue(store.apiKeys.isEmpty())
    }

    @Test
    fun `custom preset clears endpoint and model and remembers the old key`() {
        repository.setApiKey("secret")

        repository.selectPreset(ProviderPreset.Custom)
        assertEquals("", repository.settings.value.baseUrl)
        assertEquals("", repository.settings.value.model)
        assertEquals("", repository.settings.value.apiKey)
        assertEquals(ProviderPreset.Custom, repository.settings.value.preset)

        // Повторный выбор «Свой сервер» не должен стирать уже введённые вручную поля.
        repository.setBaseUrl("http://10.0.2.2:11434/v1")
        repository.setModel("llama3.1")
        repository.selectPreset(ProviderPreset.Custom)
        assertEquals("http://10.0.2.2:11434/v1", repository.settings.value.baseUrl)
        assertEquals("llama3.1", repository.settings.value.model)

        repository.selectPreset(ProviderPreset.DeepSeek)
        assertEquals("secret", repository.settings.value.apiKey)
    }

    @Test
    fun `api key is ignored while there is no valid origin`() {
        repository.selectPreset(ProviderPreset.Custom)
        repository.setApiKey("should-not-be-stored")

        assertEquals("", repository.settings.value.apiKey)
        assertTrue(store.apiKeys.isEmpty())
    }

    @Test
    fun `cleared endpoint and custom fields survive recreation`() {
        repository.selectPreset(ProviderPreset.Custom)
        repository.setBaseUrl("https://my-gateway.example.com/openai/v1")
        repository.setModel("my-model")
        repository.setApiKey("gateway-secret")

        val restored = SettingsRepositoryImpl(store).settings.value
        assertEquals("https://my-gateway.example.com/openai/v1", restored.baseUrl)
        assertEquals("my-model", restored.model)
        assertEquals("gateway-secret", restored.apiKey)
        assertEquals(ProviderPreset.Custom, restored.preset)
    }

    @Test
    fun `temperature is clamped and persisted`() {
        repository.setTemperature(5f)
        assertEquals(2f, repository.settings.value.temperature, 0.0001f)
        repository.setTemperature(-3f)
        assertEquals(0f, repository.settings.value.temperature, 0.0001f)
        repository.setTemperature(0.65f)
        assertEquals(0.65f, repository.settings.value.temperature, 0.0001f)

        val restored = SettingsRepositoryImpl(store).settings.value
        assertEquals(0.65f, restored.temperature, 0.0001f)
    }

    @Test
    fun `prompt model theme and dynamic color persist`() {
        repository.setModel("deepseek-reasoner")
        repository.setSystemPrompt("Отвечай кратко.")
        repository.setThemeMode(ThemeMode.DARK)
        repository.setDynamicColor(false)

        val restored = SettingsRepositoryImpl(store).settings.value
        assertEquals("deepseek-reasoner", restored.model)
        assertEquals("Отвечай кратко.", restored.systemPrompt)
        assertEquals(ThemeMode.DARK, restored.themeMode)
        assertFalse(restored.dynamicColor)
    }
}

private class FakeSettingsStore : SettingsStore {
    private val strings = mutableMapOf<String, String>()
    private val floats = mutableMapOf<String, Float>()
    private val booleans = mutableMapOf<String, Boolean>()
    val apiKeys = mutableMapOf<String, String>()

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

    override fun getApiKey(origin: String): String = apiKeys[origin].orEmpty()

    override fun putApiKey(origin: String, apiKey: String) {
        if (apiKey.isBlank()) apiKeys.remove(origin) else apiKeys[origin] = apiKey
    }
}
