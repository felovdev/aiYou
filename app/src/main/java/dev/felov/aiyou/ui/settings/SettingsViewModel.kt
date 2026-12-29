package dev.felov.aiyou.ui.settings

import androidx.lifecycle.ViewModel
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ProviderPreset
import dev.felov.aiyou.domain.model.ThemeMode
import dev.felov.aiyou.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel(
    private val repository: SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<AiSettings> = repository.settings

    fun selectPreset(preset: ProviderPreset) = repository.selectPreset(preset)

    fun setApiKey(key: String) = repository.setApiKey(key)

    fun setBaseUrl(url: String) = repository.setBaseUrl(url)

    fun setModel(model: String) = repository.setModel(model)

    fun setSystemPrompt(prompt: String) = repository.setSystemPrompt(prompt)

    fun setTemperature(value: Float) = repository.setTemperature(value)

    fun setThemeMode(mode: ThemeMode) = repository.setThemeMode(mode)

    fun setDynamicColor(enabled: Boolean) = repository.setDynamicColor(enabled)
}

