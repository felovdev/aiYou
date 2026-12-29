package dev.felov.aiyou.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Ограничение ширины читаемой области на больших экранах.
 * На телефонах (до 600 dp) оно не влияет на полноширинную компоновку.
 */
internal val ChatContentMaxWidth = 840.dp
internal val SettingsContentMaxWidth = 760.dp

internal data class AdaptiveChatSpec(
    val useTwoPane: Boolean,
    val paneWidthDp: Int,
)

/**
 * Выбирает двухпанельную компоновку для планшетов, складных устройств и
 * широких окон, но не для телефонов в альбомной ориентации с малой высотой.
 */
internal fun adaptiveChatSpec(widthDp: Int, heightDp: Int): AdaptiveChatSpec {
    val useTwoPane =
        (widthDp >= 840 && heightDp >= 480) ||
            (widthDp >= 720 && heightDp >= 600)
    val paneWidthDp = when {
        widthDp >= 1280 -> 340
        widthDp >= 960 -> 320
        else -> 288
    }
    return AdaptiveChatSpec(useTwoPane = useTwoPane, paneWidthDp = paneWidthDp)
}

internal data class AdaptiveChatLayout(
    val useTwoPane: Boolean,
    val paneWidth: Dp,
)

@Composable
internal fun rememberAdaptiveChatLayout(): AdaptiveChatLayout {
    val configuration = LocalConfiguration.current
    val widthDp = configuration.screenWidthDp
    val heightDp = configuration.screenHeightDp
    return remember(widthDp, heightDp) {
        val spec = adaptiveChatSpec(widthDp = widthDp, heightDp = heightDp)
        AdaptiveChatLayout(
            useTwoPane = spec.useTwoPane,
            paneWidth = spec.paneWidthDp.dp,
        )
    }
}

