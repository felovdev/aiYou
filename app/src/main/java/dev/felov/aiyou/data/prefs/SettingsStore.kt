package dev.felov.aiyou.data.prefs

/**
 * Абстракция над зашифрованным хранилищем: позволяет тестировать
 * политику хранения ключей на JVM без Android Keystore.
 */
interface SettingsStore {
    fun getString(key: String, defaultValue: String): String

    fun getFloat(key: String, defaultValue: Float): Float

    fun getBoolean(key: String, defaultValue: Boolean): Boolean

    fun putString(key: String, value: String)

    fun putFloat(key: String, value: Float)

    fun putBoolean(key: String, value: Boolean)

    fun getApiKey(origin: String): String

    fun putApiKey(origin: String, apiKey: String)
}

