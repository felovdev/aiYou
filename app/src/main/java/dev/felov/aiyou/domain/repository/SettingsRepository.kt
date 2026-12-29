package dev.felov.aiyou.domain.repository

import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ProviderPreset
import dev.felov.aiyou.domain.model.ThemeMode
import kotlinx.coroutines.flow.StateFlow

interface SettingsRepository {
    val settings: StateFlow<AiSettings>

    fun selectPreset(preset: ProviderPreset)

    fun setApiKey(key: String)

    fun setBaseUrl(baseUrl: String)

    fun setModel(model: String)

    fun setSystemPrompt(prompt: String)

    fun setTemperature(value: Float)

    fun setThemeMode(mode: ThemeMode)

    fun setDynamicColor(enabled: Boolean)
}

