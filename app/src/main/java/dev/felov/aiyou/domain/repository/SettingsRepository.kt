package dev.felov.aiyou.domain.repository

import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.model.AppLanguage
import dev.felov.aiyou.domain.model.AssistantMessageStyle
import dev.felov.aiyou.domain.model.ThemeMode
import kotlinx.coroutines.flow.StateFlow

interface SettingsRepository {
    val settings: StateFlow<AiSettings>

    /** Добавляет новый профиль или обновляет существующий с тем же id. */
    fun saveProfile(profile: ApiProfile)

    fun removeProfile(profileId: String)

    fun setActiveProfile(profileId: String)

    fun setAutoSwitchOnLimit(enabled: Boolean)

    fun setSystemPrompt(prompt: String)

    fun setTemperature(value: Float)

    fun setThemeMode(mode: ThemeMode)

    /**
     * Выбирает пользовательскую палитру Material You и отключает режим обоев.
     */
    fun selectPalette(paletteId: String)

    /** true — цвета обоев (Material You) на Android 12+, false — выбранная палитра. */
    fun setDynamicColor(enabled: Boolean)

    fun setLanguage(language: AppLanguage)

    fun setMemoryEnabled(enabled: Boolean)

    fun setAssistantStyle(style: AssistantMessageStyle)

    fun setShowAssistantAvatar(show: Boolean)
}
