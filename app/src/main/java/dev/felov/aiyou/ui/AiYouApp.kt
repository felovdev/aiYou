package dev.felov.aiyou.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.felov.aiyou.core.di.AppContainer
import dev.felov.aiyou.domain.model.AiSettings
import dev.felov.aiyou.domain.util.EndpointUrl
import dev.felov.aiyou.ui.chat.ChatScreen
import dev.felov.aiyou.ui.chat.ChatViewModel
import dev.felov.aiyou.ui.settings.SettingsScreen
import dev.felov.aiyou.ui.settings.SettingsViewModel

private const val ROUTE_CHAT = "chat"
private const val ROUTE_SETTINGS = "settings"
private const val SOURCE_URL = "https://github.com/felovdev/aiYou"

@Composable
fun AiYouApp(
    container: AppContainer,
    settings: AiSettings,
) {
    val navController = rememberNavController()
    val uriHandler = LocalUriHandler.current
    val needsApiKey = settings.apiKey.isBlank() && !EndpointUrl.isLocal(settings.baseUrl)

    NavHost(
        navController = navController,
        startDestination = ROUTE_CHAT,
        modifier = Modifier,
    ) {
        composable(ROUTE_CHAT) {
            val viewModel: ChatViewModel = viewModel(
                factory = AppViewModelFactory.chat(container),
            )
            ChatScreen(
                viewModel = viewModel,
                modelName = settings.model.trim(),
                needsApiKey = needsApiKey,
                onOpenSettings = {
                    navController.navigate(ROUTE_SETTINGS) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(ROUTE_SETTINGS) {
            val viewModel: SettingsViewModel = viewModel(
                factory = AppViewModelFactory.settings(container),
            )
            SettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenSource = { uriHandler.openUri(SOURCE_URL) },
            )
        }
    }
}

