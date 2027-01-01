package dev.felov.aiyou.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.felov.aiyou.core.di.AppContainer
import dev.felov.aiyou.domain.usecase.DeleteChatUseCase
import dev.felov.aiyou.domain.usecase.DeletePendingAttachmentsUseCase
import dev.felov.aiyou.domain.usecase.EditMessageUseCase
import dev.felov.aiyou.domain.usecase.ImportAttachmentsUseCase
import dev.felov.aiyou.domain.usecase.ObserveChatsUseCase
import dev.felov.aiyou.domain.usecase.ObserveMessagesUseCase
import dev.felov.aiyou.domain.usecase.RegenerateResponseUseCase
import dev.felov.aiyou.domain.usecase.RetryUserMessageUseCase
import dev.felov.aiyou.domain.usecase.SendMessageUseCase
import dev.felov.aiyou.domain.usecase.StreamAssistantReplyUseCase
import dev.felov.aiyou.domain.usecase.SwitchMessageVersionUseCase
import dev.felov.aiyou.ui.chat.ChatViewModel
import dev.felov.aiyou.ui.i18n.UiMessageResolver
import dev.felov.aiyou.ui.settings.SettingsViewModel

object AppViewModelFactory {
    fun chat(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            ChatViewModel(
                observeChats = ObserveChatsUseCase(container.chatRepository),
                observeMessages = ObserveMessagesUseCase(container.chatRepository),
                sendMessageUseCase = SendMessageUseCase(container.chatRepository),
                regenerateResponse = RegenerateResponseUseCase(container.chatRepository),
                retryUserMessage = RetryUserMessageUseCase(container.chatRepository),
                editMessage = EditMessageUseCase(container.chatRepository),
                switchMessageVersion = SwitchMessageVersionUseCase(container.chatRepository),
                streamAssistantReply = StreamAssistantReplyUseCase(container.chatRepository),
                deleteChatUseCase = DeleteChatUseCase(container.chatRepository),
                importAttachments = ImportAttachmentsUseCase(container.chatRepository),
                deletePendingAttachments = DeletePendingAttachmentsUseCase(container.chatRepository),
                settingsRepository = container.settingsRepository,
                messageResolver = UiMessageResolver(
                    baseContext = container.appContext,
                    settingsRepository = container.settingsRepository,
                ),
            )
        }
    }

    fun settings(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            SettingsViewModel(
                repository = container.settingsRepository,
                updateManager = container.appUpdateManager,
            )
        }
    }
}
