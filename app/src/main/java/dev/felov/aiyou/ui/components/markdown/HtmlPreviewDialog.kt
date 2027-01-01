package dev.felov.aiyou.ui.components.markdown

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.felov.aiyou.R
import kotlin.math.abs

private const val SWIPE_EXIT_DP = 96f
private val AllowedNavigationSchemes = setOf("http", "https", "about", "data")

/**
 * Полноэкранный предпросмотр HTML. Выйти можно системной кнопкой «Назад»,
 * свайпом вправо по странице или кнопкой закрытия. JavaScript разрешён,
 * но доступ к локальным файлам и content:// закрыт; переходы по file://,
 * content:// и intent:// блокируются.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlPreviewDialog(
    html: String,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true,
        ),
    ) {
        val webViewHolder = remember { mutableStateOf<WebView?>(null) }
        DisposableEffect(Unit) {
            onDispose {
                webViewHolder.value?.let { view ->
                    runCatching {
                        view.stopLoading()
                        view.destroy()
                    }
                }
                webViewHolder.value = null
            }
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                    factory = { context ->
                        WebView(context).apply {
                            setBackgroundColor(android.graphics.Color.WHITE)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val scheme = request?.url?.scheme?.lowercase()
                                    return scheme != null && scheme !in AllowedNavigationSchemes
                                }
                            }

                            val threshold = SWIPE_EXIT_DP * resources.displayMetrics.density
                            var downX = 0f
                            var downY = 0f
                            var horizontalSwipe = false
                            setOnTouchListener { _, event ->
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        downX = event.x
                                        downY = event.y
                                        horizontalSwipe = false
                                        false
                                    }

                                    MotionEvent.ACTION_MOVE -> {
                                        val dx = event.x - downX
                                        val dy = event.y - downY
                                        if (dx > threshold && abs(dx) > abs(dy) * 1.6f) {
                                            horizontalSwipe = true
                                            true
                                        } else {
                                            false
                                        }
                                    }

                                    MotionEvent.ACTION_UP -> {
                                        val dx = event.x - downX
                                        val dy = event.y - downY
                                        val dismiss = horizontalSwipe ||
                                            (dx > threshold && abs(dx) > abs(dy) * 1.6f)
                                        horizontalSwipe = false
                                        if (dismiss) {
                                            onDismiss()
                                            true
                                        } else {
                                            false
                                        }
                                    }

                                    MotionEvent.ACTION_CANCEL -> {
                                        horizontalSwipe = false
                                        false
                                    }

                                    else -> false
                                }
                            }

                            loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                            webViewHolder.value = this
                        }
                    },
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                    tonalElevation = 3.dp,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Top + WindowInsetsSides.End,
                            ),
                        )
                        .padding(12.dp)
                        .size(48.dp),
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close_preview),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
