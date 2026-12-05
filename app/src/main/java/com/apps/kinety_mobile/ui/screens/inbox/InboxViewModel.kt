package com.apps.kinety_mobile.ui.screens.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.AuthMode
import com.apps.kinety_mobile.data.model.KinetyNotification
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InboxUiState(
    val filteredNotifications: List<KinetyNotification> = emptyList(),
    val unreadCount: Int = 0,
    val authMode: AuthMode = AuthMode.LOCAL,
    val selectedTab: String = "all",
    val isSyncing: Boolean = false
)

class InboxViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val selectedTabFlow = MutableStateFlow("all")

    private val _snackbarMessages = MutableSharedFlow<String>()
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val uiState: StateFlow<InboxUiState> = combine(
        repository.notificationsFlow,
        repository.unreadCountFlow,
        repository.authModeFlow,
        selectedTabFlow,
        repository.isSyncingFlow
    ) { notifications, unreadCount, authMode, selectedTab, isSyncing ->
        val filtered = when (selectedTab) {
            "unread" -> notifications.filter { !it.read && !it.archived }
            "archived" -> notifications.filter { it.archived }
            else -> notifications.filter { !it.archived }
        }
        InboxUiState(
            filteredNotifications = filtered,
            unreadCount = unreadCount,
            authMode = authMode,
            selectedTab = selectedTab,
            isSyncing = isSyncing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InboxUiState()
    )

    init {
        viewModelScope.launch {
            repository.refreshNotifications()
        }
    }

    fun selectTab(tab: String) {
        selectedTabFlow.value = tab
    }

    fun markAllRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead()
            _snackbarMessages.emit("Todas marcadas como leídas")
        }
    }

    fun refresh() {
        viewModelScope.launch {
            repository.refreshNotifications()
            _snackbarMessages.emit("Inbox actualizado")
        }
    }

    fun markRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun toggleArchive(id: String, currentlyArchived: Boolean) {
        viewModelScope.launch {
            repository.archiveNotification(id, !currentlyArchived)
        }
    }
}
