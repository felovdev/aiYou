package dev.felov.aiyou.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration

@Composable
fun formatFileSize(bytes: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(bytes, locale) {
        when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(locale, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L ->
                String.format(locale, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(locale, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }
}
