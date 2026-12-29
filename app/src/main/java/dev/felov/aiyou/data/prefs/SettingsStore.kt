package dev.felov.aiyou.data.prefs

/**
 * Абстракция над зашифрованным хранилищем настроек.
 */
interface SettingsStore {
    fun getString(key: String, defaultValue: String): String

    fun getFloat(key: String, defaultValue: Float): Float

    fun getBoolean(key: String, defaultValue: Boolean): Boolean

    fun putString(key: String, value: String)

    fun putFloat(key: String, value: Float)

    fun putBoolean(key: String, value: Boolean)
}

