package dev.felov.aiyou.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest

/**
 * Настройки и API-ключи в EncryptedSharedPreferences.
 *
 * Ключи шифруются Android Keystore (AES-256-GCM для значений,
 * AES-256-SIV для имён). Каждый API-ключ дополнительно привязан
 * к origin Base URL и хранится под SHA-256-хешем этого origin.
 */
class EncryptedSettingsStore(context: Context) : SettingsStore {
    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    override fun getString(key: String, defaultValue: String): String =
        prefs.getString(key, defaultValue) ?: defaultValue

    override fun getFloat(key: String, defaultValue: Float): Float =
        prefs.getFloat(key, defaultValue)

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        prefs.getBoolean(key, defaultValue)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun putFloat(key: String, value: Float) {
        prefs.edit().putFloat(key, value).apply()
    }

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    override fun getApiKey(origin: String): String =
        prefs.getString(vaultKey(origin), "") ?: ""

    override fun putApiKey(origin: String, apiKey: String) {
        val key = vaultKey(origin)
        val editor = prefs.edit()
        if (apiKey.isBlank()) editor.remove(key) else editor.putString(key, apiKey)
        editor.apply()
    }

    private fun vaultKey(origin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(origin.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
        return API_KEY_PREFIX + hex
    }

    private companion object {
        const val PREFS_NAME = "aiyou_secure_settings"
        const val API_KEY_PREFIX = "api_key_"
    }
}
