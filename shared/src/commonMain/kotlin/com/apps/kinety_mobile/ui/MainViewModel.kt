package com.apps.kinety_mobile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.AIAction
import com.apps.kinety_mobile.data.model.AgentChat
import com.apps.kinety_mobile.data.model.AgentUIContext
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.data.model.WorkspaceInvitation
import com.apps.kinety_mobile.data.repository.KinetyRepository
import com.apps.kinety_mobile.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val themeMode: AppThemeMode = AppThemeMode.MERLOT_NOIR,
    val hapticsEnabled: Boolean = true,
    val isLoggedIn: Boolean = false,
    val workspaces: List<Workspace> = emptyList(),
    val activeWorkspace: Workspace? = null,
    val pendingInvitations: List<WorkspaceInvitation> = emptyList(),
    val initialWorkspaceSyncDone: Boolean = false,
    val unreadCount: Int = 0,
    val myActiveIssuesCount: Int = 0,
    val agentBusy: Boolean = false,
    val agentAutoMode: Boolean = false,
    val agentChats: List<AgentChat> = emptyList(),
    val activeChatId: String? = null,
    val aiActions: List<AIAction> = emptyList(),
    val hasPendingAgentAction: Boolean = false,
    val isSectionsOpen: Boolean = false,
    val isCarionOpen: Boolean = false,
    val isCreateWorkspaceOpen: Boolean = false,
    val isCreatingWorkspace: Boolean = false,
    val createWorkspaceError: String? = null,
    val processingInvitationId: String? = null,
    val carionPromptInput: String = "",
    val carionAttachedImages: List<String> = emptyList(),
    val carionErrorMessage: String? = null
)

sealed interface MainUiEvent {
    data object NavigateToAuth : MainUiEvent
    data class ShowMessage(val message: String) : MainUiEvent
}

private data class MainChromeState(
    val isSectionsOpen: Boolean = false,
    val isCarionOpen: Boolean = false,
    val isCreateWorkspaceOpen: Boolean = false,
    val isCreatingWorkspace: Boolean = false,
    val createWorkspaceError: String? = null,
    val processingInvitationId: String? = null,
    val carionPromptInput: String = "",
    val carionAttachedImages: List<String> = emptyList(),
    val carionErrorMessage: String? = null
)

private data class MainWorkspaceSnapshot(
    val workspaces: List<Workspace>,
    val activeWorkspace: Workspace?,
    val pendingInvitations: List<WorkspaceInvitation>,
    val initialWorkspaceSyncDone: Boolean
)

private data class MainSessionSnapshot(
    val themeMode: AppThemeMode,
    val isLoggedIn: Boolean,
    val workspaces: List<Workspace>,
    val activeWorkspace: Workspace?,
    val pendingInvitations: List<WorkspaceInvitation>,
    val initialWorkspaceSyncDone: Boolean,
    val unreadCount: Int
)

private data class MainAgentSnapshot(
    val myActiveIssuesCount: Int,
    val agentBusy: Boolean,
    val agentAutoMode: Boolean,
    val agentChats: List<AgentChat>,
    val activeChatId: String?,
    val aiActions: List<AIAction>
)

class MainViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val chromeState = MutableStateFlow(MainChromeState())
    private var currentUIContext: AgentUIContext = AgentUIContext(view = "feed")

    private val _events = MutableSharedFlow<MainUiEvent>()
    val events: SharedFlow<MainUiEvent> = _events.asSharedFlow()

    private val workspaceSnapshot = combine(
        repository.workspacesFlow,
        repository.activeWorkspaceFlow,
        repository.pendingInvitationsFlow,
        repository.initialWorkspaceSyncDoneFlow
    ) { workspaces, activeWorkspace, pendingInvitations, initialSyncDone ->
        MainWorkspaceSnapshot(
            workspaces = workspaces,
            activeWorkspace = activeWorkspace,
            pendingInvitations = pendingInvitations,
            initialWorkspaceSyncDone = initialSyncDone
        )
    }

    private val sessionSnapshot = combine(
        repository.themeModeFlow,
        repository.isLoggedInFlow,
        workspaceSnapshot,
        repository.unreadCountFlow
    ) { themeMode, isLoggedIn, ws, unreadCount ->
        MainSessionSnapshot(
            themeMode = themeMode,
            isLoggedIn = isLoggedIn,
            workspaces = ws.workspaces,
            activeWorkspace = ws.activeWorkspace,
            pendingInvitations = ws.pendingInvitations,
            initialWorkspaceSyncDone = ws.initialWorkspaceSyncDone,
            unreadCount = unreadCount
        )
    }

    private val agentMetaSnapshot = combine(
        repository.agentBusyFlow,
        repository.agentAutoModeFlow,
        repository.agentChatsFlow,
        repository.activeChatIdFlow
    ) { busy, autoMode, chats, activeChatId ->
        Quad(busy, autoMode, chats, activeChatId)
    }

    private val activitySnapshot = combine(
        repository.issuesFlow,
        agentMetaSnapshot,
        repository.aiActionsFlow
    ) { issues, meta, aiActions ->
        MainAgentSnapshot(
            myActiveIssuesCount = issues.count {
                it.status != IssueStatus.DONE && it.status != IssueStatus.CANCELLED
            },
            agentBusy = meta.first,
            agentAutoMode = meta.second,
            agentChats = meta.third,
            activeChatId = meta.fourth,
            aiActions = aiActions
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        sessionSnapshot,
        activitySnapshot,
        chromeState,
        repository.hapticsEnabledFlow
    ) { session, activity, chrome, hapticsEnabled ->
        MainUiState(
            themeMode = session.themeMode,
            hapticsEnabled = hapticsEnabled,
            isLoggedIn = session.isLoggedIn,
            workspaces = session.workspaces,
            activeWorkspace = session.activeWorkspace,
            pendingInvitations = session.pendingInvitations,
            initialWorkspaceSyncDone = session.initialWorkspaceSyncDone,
            unreadCount = session.unreadCount,
            myActiveIssuesCount = activity.myActiveIssuesCount,
            agentBusy = activity.agentBusy,
            agentAutoMode = activity.agentAutoMode,
            agentChats = activity.agentChats,
            activeChatId = activity.activeChatId,
            aiActions = activity.aiActions,
            hasPendingAgentAction = activity.aiActions.any { it.status == "preview" },
            isSectionsOpen = chrome.isSectionsOpen,
            isCarionOpen = chrome.isCarionOpen,
            isCreateWorkspaceOpen = chrome.isCreateWorkspaceOpen,
            isCreatingWorkspace = chrome.isCreatingWorkspace,
            createWorkspaceError = chrome.createWorkspaceError,
            processingInvitationId = chrome.processingInvitationId,
            carionPromptInput = chrome.carionPromptInput,
            carionAttachedImages = chrome.carionAttachedImages,
            carionErrorMessage = chrome.carionErrorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            repository.isLoggedInFlow
                .distinctUntilChanged()
                .collect { loggedIn ->
                    if (loggedIn) {
                        repository.refreshAll()
                        repository.startRealtimeSync()
                    } else {
                        repository.stopRealtimeSync()
                    }
                }
        }
        viewModelScope.launch {
            repository.sessionExpiredFlow.collect {
                chromeState.update { it.copy(isSectionsOpen = false, isCarionOpen = false) }
                _events.emit(MainUiEvent.NavigateToAuth)
            }
        }
    }

    fun onAppResumed() {
        viewModelScope.launch {
            if (uiState.value.isLoggedIn) {
                repository.startRealtimeSync()
                repository.flushPendingOps()
                repository.refreshAll()
            }
        }
    }

    fun onAppPaused() {
        repository.stopRealtimeSync()
    }

    fun updateUIContext(view: String, projectId: String? = null, issueId: String? = null) {
        currentUIContext = AgentUIContext(view = view, projectId = projectId, issueId = issueId)
    }

    fun toggleSections() {
        chromeState.update { it.copy(isSectionsOpen = !it.isSectionsOpen) }
    }

    fun closeSections() {
        chromeState.update { it.copy(isSectionsOpen = false) }
    }

    fun openCarion() {
        chromeState.update { it.copy(isSectionsOpen = false, isCarionOpen = true) }
        viewModelScope.launch {
            repository.refreshAgentPreferences()
        }
    }

    /** Un enlace web trae la clave del proyecto (`KIN`); la app navega por id. */
    suspend fun resolveProjectId(idOrKey: String): String? {
        val projects = repository.projectsFlow.value
        projects.firstOrNull { it.id == idOrKey }?.let { return it.id }
        projects.firstOrNull { it.key.equals(idOrKey, ignoreCase = true) }?.let { return it.id }
        return repository.getProjectById(idOrKey)?.id
    }

    fun closeCarion() {
        chromeState.update { it.copy(isCarionOpen = false) }
    }

    fun switchWorkspace(workspaceId: String) {
        viewModelScope.launch {
            repository.switchWorkspace(workspaceId)
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun openCreateWorkspace() {
        chromeState.update {
            it.copy(
                isSectionsOpen = false,
                isCreateWorkspaceOpen = true,
                createWorkspaceError = null
            )
        }
    }

    fun closeCreateWorkspace() {
        chromeState.update {
            it.copy(
                isCreateWorkspaceOpen = false,
                createWorkspaceError = null
            )
        }
    }

    fun createWorkspace(name: String, slug: String?) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            chromeState.update { it.copy(createWorkspaceError = "Ingresa un nombre para el workspace") }
            return
        }
        viewModelScope.launch {
            chromeState.update { it.copy(isCreatingWorkspace = true, createWorkspaceError = null) }
            val result = repository.createWorkspace(cleanName, slug?.trim()?.takeIf { it.isNotBlank() })
            result.onSuccess { ws ->
                chromeState.update {
                    it.copy(
                        isCreatingWorkspace = false,
                        isCreateWorkspaceOpen = false,
                        createWorkspaceError = null
                    )
                }
                _events.emit(MainUiEvent.ShowMessage("Workspace \"${ws.name}\" creado"))
            }.onFailure { err ->
                chromeState.update {
                    it.copy(
                        isCreatingWorkspace = false,
                        createWorkspaceError = err.message ?: "No se pudo crear el workspace"
                    )
                }
            }
        }
    }

    fun acceptInvitation(invitationId: String) {
        if (chromeState.value.processingInvitationId != null) return
        val inv = uiState.value.pendingInvitations.firstOrNull { it.id == invitationId }
        viewModelScope.launch {
            chromeState.update { it.copy(processingInvitationId = invitationId) }
            val result = repository.acceptInvitation(invitationId)
            chromeState.update { it.copy(processingInvitationId = null) }
            result.onSuccess {
                val wsLabel = inv?.workspaceName?.takeIf { it.isNotBlank() } ?: "el workspace"
                _events.emit(MainUiEvent.ShowMessage("Te uniste a $wsLabel"))
            }.onFailure { err ->
                _events.emit(MainUiEvent.ShowMessage(err.message ?: "No se pudo aceptar la invitación"))
            }
        }
    }

    fun rejectInvitation(invitationId: String) {
        if (chromeState.value.processingInvitationId != null) return
        viewModelScope.launch {
            chromeState.update { it.copy(processingInvitationId = invitationId) }
            val result = repository.rejectInvitation(invitationId)
            chromeState.update { it.copy(processingInvitationId = null) }
            result.onSuccess {
                _events.emit(MainUiEvent.ShowMessage("Invitación rechazada"))
            }.onFailure { err ->
                _events.emit(MainUiEvent.ShowMessage(err.message ?: "No se pudo rechazar la invitación"))
            }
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
        chromeState.update { it.copy(carionPromptInput = value, carionErrorMessage = null) }
    }

    fun attachCarionImage(dataUrl: String) {
        chromeState.update { current ->
            if (current.carionAttachedImages.size >= 3) current
            else current.copy(carionAttachedImages = current.carionAttachedImages + dataUrl)
        }
    }

    fun removeCarionImage(index: Int) {
        chromeState.update { current ->
            if (index !in current.carionAttachedImages.indices) current
            else current.copy(
                carionAttachedImages = current.carionAttachedImages.toMutableList().apply { removeAt(index) }
            )
        }
    }

    fun toggleCarionAutoMode() {
        val next = !repository.agentAutoModeFlow.value
        viewModelScope.launch {
            repository.setAgentAutoMode(next).onFailure { err ->
                chromeState.update { it.copy(carionErrorMessage = err.message) }
            }
        }
    }

    fun selectCarionChat(chatId: String) {
        chromeState.update { it.copy(carionErrorMessage = null) }
        viewModelScope.launch {
            repository.selectAgentChat(chatId)
        }
    }

    fun deleteCarionChat(chatId: String) {
        viewModelScope.launch {
            repository.deleteAgentChat(chatId).onFailure { err ->
                chromeState.update { it.copy(carionErrorMessage = err.message) }
            }
        }
    }

    fun startNewCarionChat() {
        chromeState.update { it.copy(carionErrorMessage = null, carionAttachedImages = emptyList()) }
        viewModelScope.launch {
            repository.startNewAgentChat()
        }
    }

    fun sendCarionPrompt(overridePrompt: String? = null) {
        val text = (overridePrompt ?: chromeState.value.carionPromptInput).trim()
        val images = if (overridePrompt == null) chromeState.value.carionAttachedImages else emptyList()
        if (text.isBlank() && images.isEmpty()) return
        chromeState.update {
            it.copy(
                carionPromptInput = if (overridePrompt == null) "" else it.carionPromptInput,
                carionAttachedImages = if (overridePrompt == null) emptyList() else it.carionAttachedImages,
                carionErrorMessage = null
            )
        }
        viewModelScope.launch {
            val result = repository.sendCarionPrompt(
                prompt = text,
                imagesData = images,
                uiContext = currentUIContext
            )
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

    fun restoreCarionAction(actionId: String) {
        viewModelScope.launch {
            val result = repository.restoreCarionAction(actionId)
            result.onFailure { err ->
                chromeState.update { it.copy(carionErrorMessage = err.message) }
            }
        }
    }

    fun rateCarionAction(actionId: String, rating: Int) {
        viewModelScope.launch {
            repository.rateCarionAction(actionId, rating)
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
