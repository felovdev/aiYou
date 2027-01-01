package dev.felov.aiyou.core.di

import android.content.Context
import dev.felov.aiyou.data.files.AndroidAttachmentStorage
import dev.felov.aiyou.data.files.AttachmentStorage
import dev.felov.aiyou.data.local.AppDatabase
import dev.felov.aiyou.data.prefs.EncryptedSettingsStore
import dev.felov.aiyou.data.remote.AiApiService
import dev.felov.aiyou.data.remote.AiJson
import dev.felov.aiyou.data.repository.ChatRepositoryImpl
import dev.felov.aiyou.data.repository.SettingsRepositoryImpl
import dev.felov.aiyou.data.update.AppUpdateManager
import dev.felov.aiyou.domain.repository.ChatRepository
import dev.felov.aiyou.domain.repository.SettingsRepository
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

/**
 * Ручной DI-контейнер: один экземпляр на процесс приложения.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(EncryptedSettingsStore(appContext))
    }

    val appUpdateManager: AppUpdateManager by lazy {
        AppUpdateManager(appContext)
    }

    private val database: AppDatabase by lazy {
        AppDatabase.create(appContext)
    }

    private val attachmentStorage: AttachmentStorage by lazy {
        AndroidAttachmentStorage(appContext)
    }

    val chatRepository: ChatRepository by lazy {
        ChatRepositoryImpl(
            dao = database.chatDao(),
            api = createApiService(createHttpClient()),
            attachmentStorage = attachmentStorage,
            json = AiJson.instance,
        )
    }

    private fun createHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        // Долгое ожидание первого токена у reasoning-моделей — норма.
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "aiYou-Android/1.0")
                .build()
            chain.proceed(request)
        }
        .build()

    private fun createApiService(client: OkHttpClient): AiApiService =
        Retrofit.Builder()
            // Реальный адрес всегда передаётся через @Url из настроек.
            .baseUrl("https://api.openai.com/")
            .client(client)
            .build()
            .create(AiApiService::class.java)
}
