package dev.felov.aiyou.data.repository

import dev.felov.aiyou.data.prefs.SettingsStore
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.model.AppLanguage
import dev.felov.aiyou.domain.model.AssistantMessageStyle
import dev.felov.aiyou.domain.model.ThemeMode
import dev.felov.aiyou.domain.model.ThemePalette
import dev.felov.aiyou.domain.repository.SettingsRepository
import dev.felov.aiyou.domain.util.EndpointUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.UUID

@Serializable
private data class ApiProfileDto(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String,
    val apiKey: String = "",
)

class SettingsRepositoryImpl(
    private val store: SettingsStore,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    },
) : SettingsRepository {
    private val _settings = MutableStateFlow(readSettings())
    override val settings: StateFlow<AiSettings> = _settings.asStateFlow()

    override fun saveProfile(profile: ApiProfile) {
        val current = _settings.value
        val existingIndex = current.profiles.indexOfFirst { it.id == profile.id }
        val newProfiles = if (existingIndex >= 0) {
            current.profiles.toMutableList().also { it[existingIndex] = profile }
        } else {
            current.profiles + profile
        }
        val activeId = current.activeProfileId
            ?.takeIf { id -> newProfiles.any { it.id == id } }
            ?: profile.id
        persistProfiles(newProfiles, activeId)
        _settings.value = current.copy(profiles = newProfiles, activeProfileId = activeId)
    }

    override fun removeProfile(profileId: String) {
        val current = _settings.value
        val newProfiles = current.profiles.filterNot { it.id == profileId }
        val activeId = when {
            current.activeProfileId == profileId -> newProfiles.firstOrNull()?.id
            current.activeProfileId != null &&
                newProfiles.any { it.id == current.activeProfileId } -> current.activeProfileId
            else -> newProfiles.firstOrNull()?.id
        }
        persistProfiles(newProfiles, activeId)
        _settings.value = current.copy(profiles = newProfiles, activeProfileId = activeId)
    }

    override fun setActiveProfile(profileId: String) {
        val current = _settings.value
        if (current.profiles.none { it.id == profileId }) return
        store.putString(KEY_ACTIVE_PROFILE_ID, profileId)
        _settings.value = current.copy(activeProfileId = profileId)
    }

    override fun setAutoSwitchOnLimit(enabled: Boolean) {
        store.putBoolean(KEY_AUTO_SWITCH_ON_LIMIT, enabled)
        _settings.value = _settings.value.copy(autoSwitchOnLimit = enabled)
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

    override fun selectPalette(paletteId: String) {
        val palette = ThemePalette.fromId(paletteId)
        store.putString(KEY_PALETTE_ID, palette.id)
        store.putBoolean(KEY_DYNAMIC_COLOR, false)
        _settings.value = _settings.value.copy(
            paletteId = palette.id,
            dynamicColor = false,
        )
    }

    override fun setDynamicColor(enabled: Boolean) {
        store.putBoolean(KEY_DYNAMIC_COLOR, enabled)
        _settings.value = _settings.value.copy(dynamicColor = enabled)
    }

    override fun setLanguage(language: AppLanguage) {
        store.putString(KEY_LANGUAGE, language.name)
        _settings.value = _settings.value.copy(language = language)
    }

    override fun setMemoryEnabled(enabled: Boolean) {
        store.putBoolean(KEY_MEMORY_ENABLED, enabled)
        _settings.value = _settings.value.copy(memoryEnabled = enabled)
    }

    override fun setAssistantStyle(style: AssistantMessageStyle) {
        store.putString(KEY_ASSISTANT_STYLE, style.name)
        _settings.value = _settings.value.copy(assistantStyle = style)
    }

    override fun setShowAssistantAvatar(show: Boolean) {
        store.putBoolean(KEY_SHOW_ASSISTANT_AVATAR, show)
        _settings.value = _settings.value.copy(showAssistantAvatar = show)
    }

    private fun readSettings(): AiSettings {
        var profiles = decodeProfiles(store.getString(KEY_PROFILES, ""))
        var storedActiveId = store.getString(KEY_ACTIVE_PROFILE_ID, "")
        // Мягкая миграция с 1.0.0: одиночную конфигурацию превращаем в первый
        // API-профиль. На чистой установке старых ключей нет — профилей не будет.
        if (profiles.isEmpty() && store.getString(KEY_PROFILES, "").isBlank()) {
            val legacyProfile = readLegacyProfile()
            if (legacyProfile != null) {
                profiles = listOf(legacyProfile)
                storedActiveId = legacyProfile.id
                persistProfiles(profiles, legacyProfile.id)
            }
        }
        val activeId = storedActiveId
            .takeIf { id -> profiles.any { it.id == id } }
            ?: profiles.firstOrNull()?.id

        val storedTheme = store.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val themeMode = runCatching { ThemeMode.valueOf(storedTheme) }
            .getOrDefault(ThemeMode.SYSTEM)
        val storedLanguage = store.getString(KEY_LANGUAGE, AppLanguage.SYSTEM.name)
        val language = runCatching { AppLanguage.valueOf(storedLanguage) }
            .getOrDefault(AppLanguage.SYSTEM)
        val palette = ThemePalette.fromId(
            store.getString(KEY_PALETTE_ID, ThemePalette.DEFAULT.id),
        )
        val storedAssistantStyle = store.getString(
            KEY_ASSISTANT_STYLE,
            AssistantMessageStyle.BUBBLE.name,
        )
        val assistantStyle = runCatching { AssistantMessageStyle.valueOf(storedAssistantStyle) }
            .getOrDefault(AssistantMessageStyle.BUBBLE)

        return AiSettings(
            profiles = profiles,
            activeProfileId = activeId,
            systemPrompt = store.getString(KEY_SYSTEM_PROMPT, ""),
            temperature = store.getFloat(
                KEY_TEMPERATURE,
                AiSettings.DEFAULT_TEMPERATURE,
            ).coerceIn(AiSettings.MIN_TEMPERATURE, AiSettings.MAX_TEMPERATURE),
            themeMode = themeMode,
            dynamicColor = store.getBoolean(KEY_DYNAMIC_COLOR, true),
            paletteId = palette.id,
            language = language,
            autoSwitchOnLimit = store.getBoolean(KEY_AUTO_SWITCH_ON_LIMIT, false),
            memoryEnabled = store.getBoolean(KEY_MEMORY_ENABLED, false),
            assistantStyle = assistantStyle,
            showAssistantAvatar = store.getBoolean(KEY_SHOW_ASSISTANT_AVATAR, true),
        )
    }

    private fun decodeProfiles(raw: String): List<ApiProfile> {
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<ApiProfileDto>>(raw) }
            .getOrElse { emptyList() }
            .map { dto ->
                ApiProfile(
                    id = dto.id,
                    name = dto.name,
                    baseUrl = dto.baseUrl,
                    model = dto.model,
                    apiKey = dto.apiKey,
                )
            }
    }

    private fun readLegacyProfile(): ApiProfile? {
        val legacyBaseUrl = store.getString(LEGACY_KEY_BASE_URL, "")
        val legacyModel = store.getString(LEGACY_KEY_MODEL, "")
        val candidateBaseUrl = legacyBaseUrl.ifBlank { LEGACY_DEFAULT_BASE_URL }
        val legacyKey = EndpointUrl.originOf(candidateBaseUrl)
            ?.let { origin -> store.getString(legacyApiKeyKey(origin), "") }
            .orEmpty()
        if (legacyBaseUrl.isBlank() && legacyModel.isBlank() && legacyKey.isBlank()) {
            return null
        }
        return ApiProfile(
            id = UUID.randomUUID().toString(),
            name = EndpointUrl.hostOf(candidateBaseUrl) ?: "API",
            baseUrl = candidateBaseUrl.trim(),
            model = legacyModel.ifBlank { LEGACY_DEFAULT_MODEL }.trim(),
            apiKey = legacyKey,
        )
    }

    private fun legacyApiKeyKey(origin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(origin.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
        return "api_key_$hex"
    }

    private fun persistProfiles(profiles: List<ApiProfile>, activeId: String?) {
        val dtos = profiles.map {
            ApiProfileDto(
                id = it.id,
                name = it.name,
                baseUrl = it.baseUrl,
                model = it.model,
                apiKey = it.apiKey,
            )
        }
        store.putString(KEY_PROFILES, json.encodeToString(dtos))
        store.putString(KEY_ACTIVE_PROFILE_ID, activeId.orEmpty())
    }

    private companion object {
        const val KEY_PROFILES = "api_profiles"
        const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        const val KEY_SYSTEM_PROMPT = "system_prompt"
        const val KEY_TEMPERATURE = "temperature"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_PALETTE_ID = "palette_id"
        const val KEY_LANGUAGE = "language"
        const val KEY_AUTO_SWITCH_ON_LIMIT = "auto_switch_on_limit"
        const val KEY_MEMORY_ENABLED = "memory_enabled"
        const val KEY_ASSISTANT_STYLE = "assistant_style"
        const val KEY_SHOW_ASSISTANT_AVATAR = "show_assistant_avatar"
        const val LEGACY_KEY_BASE_URL = "base_url"
        const val LEGACY_KEY_MODEL = "model"
        const val LEGACY_DEFAULT_BASE_URL = "https://api.deepseek.com/v1"
        const val LEGACY_DEFAULT_MODEL = "deepseek-chat"
    }
}
