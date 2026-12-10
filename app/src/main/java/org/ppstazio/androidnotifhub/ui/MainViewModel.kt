package org.ppstazio.androidnotifhub.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.ppstazio.androidnotifhub.auto.CarState
import org.ppstazio.androidnotifhub.container
import org.ppstazio.androidnotifhub.data.ExcludedChat
import org.ppstazio.androidnotifhub.data.HubSettings
import org.ppstazio.androidnotifhub.data.MessageEntity
import org.ppstazio.androidnotifhub.data.PhoneVisibility
import org.ppstazio.androidnotifhub.data.ReplyMode
import org.ppstazio.androidnotifhub.listener.DiagEntry
import org.ppstazio.androidnotifhub.model.SourceApp

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = application.container

    val settings: StateFlow<HubSettings> = container.settings.state
    val carState: StateFlow<CarState> = container.connection.state
    val projectionConnected: StateFlow<Boolean> = container.connection.projectionConnected
    val diagnostics: StateFlow<List<DiagEntry>> = container.diagnostics.entries
    val messages: StateFlow<List<MessageEntity>> = container.messages.all
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { container.messages.purgeOld() }
    }

    fun setAppEnabled(app: SourceApp, enabled: Boolean) {
        viewModelScope.launch { container.settings.setAppEnabled(app, enabled) }
    }

    fun setSimulateCar(enabled: Boolean) {
        viewModelScope.launch { container.settings.setSimulateCar(enabled) }
    }

    fun setReplyMode(mode: ReplyMode) {
        viewModelScope.launch { container.settings.setReplyMode(mode) }
    }

    fun setPhoneVisibility(visibility: PhoneVisibility) {
        viewModelScope.launch { container.settings.setPhoneVisibility(visibility) }
    }

    fun exclude(chat: ExcludedChat) {
        viewModelScope.launch {
            container.settings.exclude(chat)
            container.notifier.cancel(chat.packageName, chat.chatKey)
        }
    }

    fun include(chat: ExcludedChat) {
        viewModelScope.launch { container.settings.include(chat) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            container.messages.clear()
            container.notifier.cancelAll()
        }
    }

    fun clearDiagnostics() = container.diagnostics.clear()

    fun sendTestNotification() = container.notifier.showTest()
}
