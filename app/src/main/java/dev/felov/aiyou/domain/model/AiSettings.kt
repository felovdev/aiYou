package dev.felov.aiyou.domain.model

data class AiSettings(
    val profiles: List<ApiProfile> = emptyList(),
    val activeProfileId: String? = null,
    val systemPrompt: String = "",
    val temperature: Float = DEFAULT_TEMPERATURE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val paletteId: String = ThemePalette.DEFAULT.id,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val autoSwitchOnLimit: Boolean = false,
    val memoryEnabled: Boolean = false,
    val assistantStyle: AssistantMessageStyle = AssistantMessageStyle.BUBBLE,
    val showAssistantAvatar: Boolean = true,
) {
    /** Активный профиль; если id не найден, используется первый сохранённый. */
    val activeProfile: ApiProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()

    val palette: ThemePalette
        get() = ThemePalette.fromId(paletteId)

    companion object {
        const val DEFAULT_TEMPERATURE = 0.7f
        const val MIN_TEMPERATURE = 0f
        const val MAX_TEMPERATURE = 2f
    }
}
