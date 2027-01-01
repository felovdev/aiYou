package dev.felov.aiyou.data.update

data class ReleaseMetadata(
    val versionCode: Long,
    val versionName: String,
    val sha256: String?,
)

/**
 * Разбирает машиночитаемую метку версии и SHA-256 из описания GitHub Release.
 * Метку добавляет workflow сборки в скрытом HTML-комментарии.
 */
object ReleaseMetadataParser {
    private val VERSION_MARKER = Regex(
        "<!--\\s*aiYou:versionCode=(\\d+);versionName=([^;\\s]+)\\s*-->",
    )
    private val SHA256_PATTERN = Regex("SHA-256:\\s*`?([0-9a-fA-F]{64})`?")

    fun parse(notes: String): ReleaseMetadata? {
        val marker = VERSION_MARKER.find(notes) ?: return null
        val versionCode = marker.groupValues[1].toLongOrNull() ?: return null
        val versionName = marker.groupValues[2].trim().takeIf { it.isNotEmpty() } ?: return null
        val sha256 = SHA256_PATTERN.find(notes)?.groupValues?.get(1)?.lowercase()
        return ReleaseMetadata(
            versionCode = versionCode,
            versionName = versionName,
            sha256 = sha256,
        )
    }
}

