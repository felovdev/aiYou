package dev.felov.aiyou.core.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import dev.felov.aiyou.domain.model.AppLanguage
import java.util.Locale

fun AppLanguage.localeOrNull(): Locale? = when (this) {
    AppLanguage.SYSTEM -> null
    AppLanguage.RUSSIAN -> Locale.forLanguageTag("ru")
    AppLanguage.ENGLISH -> Locale.forLanguageTag("en")
    AppLanguage.CHINESE -> Locale.forLanguageTag("zh-CN")
}

fun localizedContext(baseContext: Context, language: AppLanguage): Context {
    val locale = language.localeOrNull() ?: return baseContext
    val configuration = Configuration(baseContext.resources.configuration).apply {
        setLocale(locale)
    }
    return baseContext.createConfigurationContext(configuration)
}

fun localizedResources(baseContext: Context, language: AppLanguage): Resources =
    localizedContext(baseContext, language).resources

