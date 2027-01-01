package dev.felov.aiyou.domain.model

enum class UpdateFailure {
    CHECK_FAILED,
    NO_APK_ASSET,
    DOWNLOAD_FAILED,
    HASH_MISMATCH,
}

/**
 * Состояние встроенного обновления приложения через GitHub Releases.
 */
sealed interface AppUpdateState {
    data object Unknown : AppUpdateState
    data object Checking : AppUpdateState
    data object UpToDate : AppUpdateState
    data object Disabled : AppUpdateState

    data class Available(
        val versionName: String,
        val versionCode: Long,
        val downloadUrl: String,
        val sha256: String?,
    ) : AppUpdateState

    data class Downloading(
        val versionName: String,
        val progress: Int,
    ) : AppUpdateState

    data class ReadyToInstall(
        val versionName: String,
        val needsPermission: Boolean = false,
    ) : AppUpdateState

    data class Failed(
        val reason: UpdateFailure,
    ) : AppUpdateState
}

