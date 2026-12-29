package dev.felov.aiyou.domain.util

import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.model.ApiProfile

/**
 * Порядок API-профилей для одного запроса: сначала активный, затем при
 * включённом автопереключении — остальные настроенные профили по кругу
 * в порядке списка.
 */
object ApiProfileFallback {
    fun candidates(settings: AiSettings): List<ApiProfile> {
        val active = settings.activeProfile ?: return emptyList()
        if (!settings.autoSwitchOnLimit) return listOf(active)
        val profiles = settings.profiles
        if (profiles.size <= 1) return listOf(active)
        val activeIndex = profiles.indexOfFirst { it.id == active.id }.let { if (it >= 0) it else 0 }
        val fallback = buildList {
            for (offset in 1 until profiles.size) {
                val candidate = profiles[(activeIndex + offset) % profiles.size]
                if (candidate.id != active.id && candidate.isConfigured) add(candidate)
            }
        }
        return listOf(active) + fallback
    }
}

