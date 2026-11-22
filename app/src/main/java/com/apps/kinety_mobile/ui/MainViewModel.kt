package com.apps.kinety_mobile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.AIAction
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.data.repository.KinetyRepository
import com.apps.kinety_mobile.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val themeMode: AppThemeMode = AppThemeMode.MERLOT_NOIR,
    val isLoggedIn: Boolean = false,
    val workspaces: List<Workspace> = emptyList(),
    val activeWorkspace: Workspace? = null,
    val unreadCount: Int = 0,
    val myActiveIssuesCount: Int = 0,
    val agentBusy: Boolean = false,
    val aiActions: List<AIAction> = emptyList(),
    val hasPendingAgentAction: Boolean = false,
    val isSectionsOpen: Boolean = false,
    val isCarionOpen: Boolean = false,
    val carionPromptInput: String = "",
    val carionErrorMessage: String? = null
)

sealed interface MainUiEvent {
    data object NavigateToAuth : MainUiEvent
}

private data class MainChromeState(
    val isSectionsOpen: Boolean = false,
    val isCarionOpen: Boolean = false,
    val carionPromptInput: String = "",
    val carionErrorMessage: String? = null
)

private data class MainSessionSnapshot(
    val themeMode: AppThemeMode,
    val isLoggedIn: Boolean,
    val workspaces: List<Workspace>,
    val activeWorkspace: Workspace?,
    val unreadCount: Int
)

private data class MainActivitySnapshot(
    val myActiveIssuesCount: Int,
    val agentBusy: Boolean,
    val aiActions: List<AIAction>
)

class MainViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val chromeState = MutableStateFlow(MainChromeState())

    private val _events = MutableSharedFlow<MainUiEvent>()
    val events: SharedFlow<MainUiEvent> = _events.asSharedFlow()

    private val sessionSnapshot = combine(
        repository.themeModeFlow,
        repository.isLoggedInFlow,
        repository.workspacesFlow,
        repository.activeWorkspaceFlow,
        repository.unreadCountFlow
    ) { themeMode, isLoggedIn, workspaces, activeWorkspace, unreadCount ->
        MainSessionSnapshot(
            themeMode = themeMode,
            isLoggedIn = isLoggedIn,
            workspaces = workspaces,
            activeWorkspace = activeWorkspace,
            unreadCount = unreadCount
        )
    }

    private val activitySnapshot = combine(
        repository.issuesFlow,
        repository.agentBusyFlow,
        repository.aiActionsFlow
    ) { issues, agentBusy, aiActions ->
        MainActivitySnapshot(
            myActiveIssuesCount = issues.count {
                it.status != IssueStatus.DONE && it.status != IssueStatus.CANCELLED
            },
            agentBusy = agentBusy,
            aiActions = aiActions
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        sessionSnapshot,
        activitySnapshot,
        chromeState
    ) { session, activity, chrome ->
        MainUiState(
            themeMode = session.themeMode,
            isLoggedIn = session.isLoggedIn,
            workspaces = session.workspaces,
            activeWorkspace = session.activeWorkspace,
            unreadCount = session.unreadCount,
            myActiveIssuesCount = activity.myActiveIssuesCount,
            agentBusy = activity.agentBusy,
            aiActions = activity.aiActions,
            hasPendingAgentAction = activity.aiActions.any { it.status == "preview" },
            isSectionsOpen = chrome.isSectionsOpen,
            isCarionOpen = chrome.isCarionOpen,
            carionPromptInput = chrome.carionPromptInput,
            carionErrorMessage = chrome.carionErrorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            repository.isLoggedInFlow.collect { loggedIn ->
                if (loggedIn) {
                    repository.refreshAll()
                }
            }
        }
    }

    fun toggleSections() {
        chromeState.update { it.copy(isSectionsOpen = !it.isSectionsOpen) }
    }

    fun closeSections() {
        chromeState.update { it.copy(isSectionsOpen = false) }
    }

    fun openCarion() {
        chromeState.update { it.copy(isSectionsOpen = false, isCarionOpen = true) }
    }

    fun closeCarion() {
        chromeState.update { it.copy(isCarionOpen = false) }
    }

    fun switchWorkspace(workspaceId: String) {
        viewModelScope.launch {
            repository.switchWorkspace(workspaceId)
        }
    }

    fun logout() {
        viewModelScope.launch {
            chromeState.update { it.copy(isSectionsOpen = false, isCarionOpen = false) }
            repository.logout()
            _events.emit(MainUiEvent.NavigateToAuth)
        }
    }

    // Carion AI Drawer actions
    fun onCarionPromptChange(value: String) {
        chromeState.update { it.copy(carionPromptInput = value) }
    }

    fun startNewCarionChat() {
        chromeState.update { it.copy(carionErrorMessage = null) }
        viewModelScope.launch {
            repository.startNewAgentChat()
        }
    }

    fun sendCarionPrompt(overridePrompt: String? = null) {
        val text = (overridePrompt ?: chromeState.value.carionPromptInput).trim()
        if (text.isBlank()) return
        chromeState.update {
            it.copy(
                carionPromptInput = if (overridePrompt == null) "" else it.carionPromptInput,
                carionErrorMessage = null
            )
        }
        viewModelScope.launch {
            val result = repository.sendCarionPrompt(text)
            result.onFailure { err ->
                chromeState.update { it.copy(carionErrorMessage = err.message) }
            }
        }
    }

    fun confirmCarionAction(actionId: String) {
        viewModelScope.launch {
            val result = repository.confirmCarionAction(actionId)
            result.onFailure { err ->
                chromeState.update { it.copy(carionErrorMessage = err.message) }
            }
        }
    }

    fun cancelCarionAction(actionId: String) {
        viewModelScope.launch {
            val result = repository.cancelCarionAction(actionId)
            result.onFailure { err ->
                chromeState.update { it.copy(carionErrorMessage = err.message) }
            }
        }
    }
}
