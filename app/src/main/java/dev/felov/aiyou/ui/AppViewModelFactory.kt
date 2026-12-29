package dev.felov.aiyou.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.felov.aiyou.core.di.AppContainer
import dev.felov.aiyou.domain.usecase.DeleteChatUseCase
import dev.felov.aiyou.domain.usecase.ObserveChatsUseCase
import dev.felov.aiyou.domain.usecase.ObserveMessagesUseCase
import dev.felov.aiyou.domain.usecase.RegenerateResponseUseCase
import dev.felov.aiyou.domain.usecase.SendMessageUseCase
import dev.felov.aiyou.domain.usecase.StreamAssistantReplyUseCase
import dev.felov.aiyou.ui.chat.ChatViewModel
import dev.felov.aiyou.ui.settings.SettingsViewModel

object AppViewModelFactory {
    fun chat(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            ChatViewModel(
                observeChats = ObserveChatsUseCase(container.chatRepository),
                observeMessages = ObserveMessagesUseCase(container.chatRepository),
                sendMessage = SendMessageUseCase(container.chatRepository),
                regenerateResponse = RegenerateResponseUseCase(container.chatRepository),
                streamAssistantReply = StreamAssistantReplyUseCase(
                    chatRepository = container.chatRepository,
                    settingsRepository = container.settingsRepository,
                ),
                deleteChatUseCase = DeleteChatUseCase(container.chatRepository),
            )
        }
    }

    fun settings(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            SettingsViewModel(container.settingsRepository)
        }
    }
}

