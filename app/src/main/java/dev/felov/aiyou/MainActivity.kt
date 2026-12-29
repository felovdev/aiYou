package dev.felov.aiyou

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.felov.aiyou.domain.model.ThemeMode
import dev.felov.aiyou.ui.AiYouApp
import dev.felov.aiyou.ui.i18n.ProvideAppLanguage
import dev.felov.aiyou.ui.theme.AiYouTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AiYouApplication).container

        setContent {
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            ProvideAppLanguage(settings.language) {
                AiYouTheme(
                    darkTheme = darkTheme,
                    dynamicColor = settings.dynamicColor,
                    palette = settings.palette,
                ) {
                    AiYouApp(
                        container = container,
                        settings = settings,
                    )
                }
            }
        }
    }
}
