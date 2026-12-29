package dev.felov.aiyou.data.repository

import dev.felov.aiyou.data.prefs.EncryptedSettingsStore
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ProviderPreset
import dev.felov.aiyou.domain.model.ThemeMode
import dev.felov.aiyou.domain.repository.SettingsRepository
import dev.felov.aiyou.domain.util.EndpointUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepositoryImpl(
    private val store: EncryptedSettingsStore,
) : SettingsRepository {
    private val _settings = MutableStateFlow(readSettings())
    override val settings: StateFlow<AiSettings> = _settings.asStateFlow()

    override fun selectPreset(preset: ProviderPreset) {
        val current = _settings.value
        if (preset.isCustom && current.preset.isCustom) return

        val newBaseUrl = if (preset.isCustom) "" else preset.baseUrl
        val newModel = if (preset.isCustom) "" else preset.defaultModel
        store.putString(KEY_BASE_URL, newBaseUrl)
        store.putString(KEY_MODEL, newModel)
        _settings.value = current.copy(
            baseUrl = newBaseUrl,
            model = newModel,
            apiKey = apiKeyFor(newBaseUrl),
        )
    }

    override fun setApiKey(key: String) {
        val origin = EndpointUrl.originOf(_settings.value.baseUrl) ?: return
        store.putApiKey(origin, key)
        _settings.value = _settings.value.copy(apiKey = key)
    }

    override fun setBaseUrl(baseUrl: String) {
        store.putString(KEY_BASE_URL, baseUrl)
        _settings.value = _settings.value.copy(
            baseUrl = baseUrl,
            apiKey = apiKeyFor(baseUrl),
        )
    }

    override fun setModel(model: String) {
        store.putString(KEY_MODEL, model)
        _settings.value = _settings.value.copy(model = model)
    }

    override fun setSystemPrompt(prompt: String) {
        store.putString(KEY_SYSTEM_PROMPT, prompt)
        _settings.value = _settings.value.copy(systemPrompt = prompt)
    }

    override fun setTemperature(value: Float) {
        val temperature = value.coerceIn(
            AiSettings.MIN_TEMPERATURE,
            AiSettings.MAX_TEMPERATURE,
        )
        store.putFloat(KEY_TEMPERATURE, temperature)
        _settings.value = _settings.value.copy(temperature = temperature)
    }

    override fun setThemeMode(mode: ThemeMode) {
        store.putString(KEY_THEME_MODE, mode.name)
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    override fun setDynamicColor(enabled: Boolean) {
        store.putBoolean(KEY_DYNAMIC_COLOR, enabled)
        _settings.value = _settings.value.copy(dynamicColor = enabled)
    }

    private fun readSettings(): AiSettings {
        val baseUrl = store.getString(KEY_BASE_URL, AiSettings.DEFAULT_BASE_URL)
        val storedTheme = store.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val themeMode = runCatching { ThemeMode.valueOf(storedTheme) }
            .getOrDefault(ThemeMode.SYSTEM)

        return AiSettings(
            apiKey = apiKeyFor(baseUrl),
            baseUrl = baseUrl,
            model = store.getString(KEY_MODEL, AiSettings.DEFAULT_MODEL),
            systemPrompt = store.getString(KEY_SYSTEM_PROMPT, AiSettings.DEFAULT_SYSTEM_PROMPT),
            temperature = store.getFloat(
                KEY_TEMPERATURE,
                AiSettings.DEFAULT_TEMPERATURE,
            ).coerceIn(AiSettings.MIN_TEMPERATURE, AiSettings.MAX_TEMPERATURE),
            themeMode = themeMode,
            dynamicColor = store.getBoolean(KEY_DYNAMIC_COLOR, true),
        )
    }

    private fun apiKeyFor(baseUrl: String): String =
        EndpointUrl.originOf(baseUrl)?.let(store::getApiKey).orEmpty()

    private companion object {
        const val KEY_BASE_URL = "base_url"
        const val KEY_MODEL = "model"
        const val KEY_SYSTEM_PROMPT = "system_prompt"
        const val KEY_TEMPERATURE = "temperature"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
    }
}

