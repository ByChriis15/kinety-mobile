package com.apps.kinety_mobile.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.AuthMode
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.data.repository.KinetyRepository
import com.apps.kinety_mobile.platform.AppConfig
import com.apps.kinety_mobile.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val userName: String = "Usuario Kinety",
    val userEmail: String = "",
    val userAvatarUrl: String? = null,
    val authMode: AuthMode = AuthMode.LOCAL,
    val themeMode: AppThemeMode = AppThemeMode.MERLOT_NOIR,
    val hapticsEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val appVersion: String = AppConfig.appVersion,
    val activeWorkspace: Workspace? = null,
    val isSyncing: Boolean = false
)

sealed interface SettingsUiEvent {
    data class ShowMessage(val message: String) : SettingsUiEvent
    data object LoggedOut : SettingsUiEvent
}

private data class SettingsUserSnapshot(
    val userName: String,
    val userEmail: String,
    val authMode: AuthMode,
    val themeMode: AppThemeMode,
    val hapticsEnabled: Boolean
)

class SettingsViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val isSyncingFlow = MutableStateFlow(false)

    private val _events = MutableSharedFlow<SettingsUiEvent>()
    val events: SharedFlow<SettingsUiEvent> = _events.asSharedFlow()

    private val userSnapshot = combine(
        repository.userNameFlow,
        repository.userEmailFlow,
        repository.authModeFlow,
        repository.themeModeFlow,
        repository.hapticsEnabledFlow
    ) { userName, userEmail, authMode, themeMode, haptics ->
        SettingsUserSnapshot(
            userName = userName,
            userEmail = userEmail,
            authMode = authMode,
            themeMode = themeMode,
            hapticsEnabled = haptics
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        userSnapshot,
        repository.userAvatarUrlFlow,
        repository.activeWorkspaceFlow,
        repository.notificationsEnabledFlow,
        isSyncingFlow
    ) { user, avatarUrl, activeWorkspace, notificationsEnabled, isSyncing ->
        SettingsUiState(
            userName = user.userName,
            userEmail = user.userEmail,
            userAvatarUrl = avatarUrl,
            authMode = user.authMode,
            themeMode = user.themeMode,
            hapticsEnabled = user.hapticsEnabled,
            notificationsEnabled = notificationsEnabled,
            activeWorkspace = activeWorkspace,
            isSyncing = isSyncing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    init {
        viewModelScope.launch {
            runCatching { repository.validateSessionOnStartup() }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHapticsEnabled(enabled)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNotificationsEnabled(enabled)
            _events.emit(
                SettingsUiEvent.ShowMessage(
                    if (enabled) "Notificaciones activadas" else "Notificaciones pausadas"
                )
            )
        }
    }

    fun sendTestNotification() {
        viewModelScope.launch {
            val sent = repository.sendTestNotification()
            _events.emit(
                SettingsUiEvent.ShowMessage(
                    if (sent) "Notificación de prueba enviada"
                    else "Habilita el permiso de notificaciones en tu dispositivo primero"
                )
            )
        }
    }

    fun syncWithCloud() {
        if (isSyncingFlow.value) return
        viewModelScope.launch {
            isSyncingFlow.value = true
            try {
                val health = repository.checkServerHealth()
                if (health.isSuccess) {
                    repository.refreshAll()
                    _events.emit(SettingsUiEvent.ShowMessage("Workspace sincronizado con Kinety"))
                } else {
                    _events.emit(
                        SettingsUiEvent.ShowMessage(health.exceptionOrNull()?.message ?: "Sin conexión")
                    )
                }
            } finally {
                isSyncingFlow.value = false
            }
        }
    }

    fun resetSeedData() {
        viewModelScope.launch {
            repository.resetSeedData()
            _events.emit(SettingsUiEvent.ShowMessage("Catálogo local restaurado"))
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            _events.emit(SettingsUiEvent.LoggedOut)
        }
    }
}
