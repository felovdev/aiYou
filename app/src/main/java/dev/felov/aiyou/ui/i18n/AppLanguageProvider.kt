package dev.felov.aiyou.ui.i18n

import android.content.res.Configuration
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import dev.felov.aiyou.core.i18n.localeOrNull
import dev.felov.aiyou.domain.model.AppLanguage

/**
 * Меняет язык Compose-интерфейса без пересоздания Activity: подменяет
 * LocalContext/LocalConfiguration на контекст с выбранной локалью.
 * AppLanguage.SYSTEM оставляет системную локаль.
 */
@Composable
fun ProvideAppLanguage(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val baseConfiguration = LocalConfiguration.current
    val locale = language.localeOrNull()

    val configuration = remember(language, baseConfiguration) {
        if (locale == null) {
            baseConfiguration
        } else {
            Configuration(baseConfiguration).apply {
                setLocale(locale)
                setLayoutDirection(locale)
            }
        }
    }
    val localizedContext = remember(language, baseContext, configuration) {
        if (locale == null) {
            baseContext
        } else {
            baseContext.createConfigurationContext(configuration)
        }
    }
    val layoutDirection = if (configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides layoutDirection,
    ) {
        content()
    }
}
