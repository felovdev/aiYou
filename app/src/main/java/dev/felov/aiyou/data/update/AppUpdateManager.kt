package dev.felov.aiyou.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import dev.felov.aiyou.BuildConfig
import dev.felov.aiyou.domain.model.AppUpdateState
import dev.felov.aiyou.domain.model.UpdateFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Встроенное обновление через GitHub Releases.
 *
 * Последний релиз содержит скрытую метку версии в описании
 * (`<!-- aiYou:versionCode=…;versionName=… -->`) и SHA-256 APK.
 * Приложение сравнивает versionCode, скачивает aiYou.apk, проверяет хеш
 * и открывает системный установщик. Обновление устанавливается поверх
 * старой версии с сохранением данных, если APK подписан тем же ключом.
 */
class AppUpdateManager(context: Context) {
    private val appContext = context.applicationContext
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Unknown)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var downloadedFile: File? = null

    fun checkForUpdates(force: Boolean = false) {
        if (BuildConfig.DEBUG) {
            _state.value = AppUpdateState.Disabled
            return
        }
        val current = _state.value
        if (current is AppUpdateState.Downloading || current is AppUpdateState.ReadyToInstall) return
        if (checkJob?.isActive == true) return
        if (!force && current is AppUpdateState.Available) return

        _state.value = AppUpdateState.Checking
        checkJob = scope.launch {
            try {
                fetchLatestRelease()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.value = AppUpdateState.Failed(UpdateFailure.CHECK_FAILED)
            }
        }
    }

    fun downloadUpdate() {
        val available = _state.value as? AppUpdateState.Available ?: return
        if (downloadJob?.isActive == true) return

        downloadJob = scope.launch {
            _state.value = AppUpdateState.Downloading(available.versionName, 0)
            val directory = File(appContext.cacheDir, UPDATES_DIRECTORY).apply { mkdirs() }
            directory.listFiles()?.forEach { file -> runCatching { file.delete() } }
            val target = File(directory, "aiYou-${available.versionCode}.apk")
            try {
                val request = Request.Builder()
                    .url(available.downloadUrl)
                    .header("User-Agent", USER_AGENT)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IOException("Empty update body")
                    val totalBytes = body.contentLength()
                    body.byteStream().use { input ->
                        target.outputStream().use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            var downloaded = 0L
                            var lastPercent = -1
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                                downloaded += count
                                if (totalBytes > 0) {
                                    val percent = ((downloaded * 100L) / totalBytes)
                                        .toInt()
                                        .coerceIn(0, 100)
                                    if (percent != lastPercent) {
                                        lastPercent = percent
                                        _state.value = AppUpdateState.Downloading(
                                            versionName = available.versionName,
                                            progress = percent,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (target.length() <= 0L) throw IOException("Empty APK")
                if (!available.sha256.isNullOrBlank()) {
                    val actual = sha256Of(target)
                    if (!actual.equals(available.sha256, ignoreCase = true)) {
                        target.delete()
                        _state.value = AppUpdateState.Failed(UpdateFailure.HASH_MISMATCH)
                        return@launch
                    }
                }
                downloadedFile = target
                _state.value = AppUpdateState.ReadyToInstall(available.versionName)
            } catch (cancelled: CancellationException) {
                runCatching { target.delete() }
                throw cancelled
            } catch (error: Exception) {
                runCatching { target.delete() }
                _state.value = AppUpdateState.Failed(UpdateFailure.DOWNLOAD_FAILED)
            }
        }
    }

    /**
     * Открывает системный установщик. Если Android ещё не разрешил установку
     * из этого приложения, сначала открывается экран соответствующей настройки.
     */
    fun installUpdate() {
        val apk = downloadedFile?.takeIf { it.isFile } ?: return
        val ready = _state.value as? AppUpdateState.ReadyToInstall ?: return
        try {
            if (!appContext.packageManager.canRequestPackageInstalls()) {
                _state.value = ready.copy(needsPermission = true)
                val permissionIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(permissionIntent)
                return
            }
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apk,
            )
            val installIntent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_MIME_TYPE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(installIntent)
        } catch (error: Exception) {
            _state.value = AppUpdateState.Failed(UpdateFailure.DOWNLOAD_FAILED)
        }
    }

    private fun fetchLatestRelease() {
        val request = Request.Builder()
            .url(RELEASES_API_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("GitHub API HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val root = json.parseToJsonElement(body) as? JsonObject
                ?: throw IOException("Unexpected release payload")
            val notes = root.string("body").orEmpty()
            val metadata = ReleaseMetadataParser.parse(notes)
            if (metadata == null) {
                _state.value = AppUpdateState.UpToDate
                return
            }
            if (metadata.versionCode <= BuildConfig.VERSION_CODE.toLong()) {
                _state.value = AppUpdateState.UpToDate
                return
            }

            val assets = root["assets"] as? JsonArray
            val apkAsset = assets
                ?.mapNotNull { it as? JsonObject }
                ?.firstOrNull { it.string("name") == APK_ASSET_NAME }
            val downloadUrl = apkAsset?.string("browser_download_url")
            if (downloadUrl.isNullOrBlank()) {
                _state.value = AppUpdateState.Failed(UpdateFailure.NO_APK_ASSET)
                return
            }
            _state.value = AppUpdateState.Available(
                versionName = metadata.versionName,
                versionCode = metadata.versionCode,
                downloadUrl = downloadUrl,
                sha256 = metadata.sha256,
            )
        }
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

    private companion object {
        const val RELEASES_API_URL =
            "https://api.github.com/repos/felovdev/aiYou/releases/latest"
        const val APK_ASSET_NAME = "aiYou.apk"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        const val UPDATES_DIRECTORY = "updates"
        const val USER_AGENT = "aiYou-Android-Updater"
    }
}
