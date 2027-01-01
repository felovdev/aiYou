package dev.felov.aiyou

import android.app.Application
import dev.felov.aiyou.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AiYouApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Если процесс был убит во время генерации, при следующем старте
        // удаляем пустые «заготовки» и закрываем частично сохранённые ответы.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { container.chatRepository.finalizeInterruptedStreams() }
        }

        // В release-сборках тихо проверяем наличие новой версии на GitHub Releases.
        container.appUpdateManager.checkForUpdates()
    }
}
