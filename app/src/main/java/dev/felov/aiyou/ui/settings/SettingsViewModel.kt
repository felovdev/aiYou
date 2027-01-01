package dev.felov.aiyou.ui.settings

import androidx.lifecycle.ViewModel
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.AppUpdateState
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.model.AppLanguage
import dev.felov.aiyou.domain.model.AssistantMessageStyle
import dev.felov.aiyou.domain.model.ThemeMode
import dev.felov.aiyou.domain.repository.SettingsRepository
import dev.felov.aiyou.data.update.AppUpdateManager
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val updateManager: AppUpdateManager,
) : ViewModel() {
    val settings: StateFlow<AiSettings> = repository.settings
    val updateState: StateFlow<AppUpdateState> = updateManager.state

    fun saveProfile(profile: ApiProfile) = repository.saveProfile(profile)

    fun removeProfile(profileId: String) = repository.removeProfile(profileId)

    fun setActiveProfile(profileId: String) = repository.setActiveProfile(profileId)

    fun setAutoSwitchOnLimit(enabled: Boolean) = repository.setAutoSwitchOnLimit(enabled)

    fun setSystemPrompt(prompt: String) = repository.setSystemPrompt(prompt)

    fun setTemperature(value: Float) = repository.setTemperature(value)

    fun setThemeMode(mode: ThemeMode) = repository.setThemeMode(mode)

    fun selectPalette(paletteId: String) = repository.selectPalette(paletteId)

    fun setDynamicColor(enabled: Boolean) = repository.setDynamicColor(enabled)

    fun setLanguage(language: AppLanguage) = repository.setLanguage(language)

    fun setMemoryEnabled(enabled: Boolean) = repository.setMemoryEnabled(enabled)

    fun setShowAssistantAvatar(show: Boolean) = repository.setShowAssistantAvatar(show)

    fun setAssistantStyle(style: AssistantMessageStyle) = repository.setAssistantStyle(style)

    fun checkForUpdates() = updateManager.checkForUpdates(force = true)

    fun downloadUpdate() = updateManager.downloadUpdate()

    fun installUpdate() = updateManager.installUpdate()
}
