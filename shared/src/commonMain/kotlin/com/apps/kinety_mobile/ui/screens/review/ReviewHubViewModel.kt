package com.apps.kinety_mobile.ui.screens.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ReviewSession
import com.apps.kinety_mobile.data.repository.KinetyRepository
import com.apps.kinety_mobile.platform.nowMillis
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReviewHubUiState(
    val isLoading: Boolean = true,
    val isJoiningCode: Boolean = false,
    val isPromoting: Boolean = false,
    val codeInput: String = "",
    val sessions: List<ReviewSession> = emptyList(),
    val projects: List<Project> = emptyList(),
    val workspaceName: String = "",
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val lastUpdatedMillis: Long? = null,
    val error: String? = null
) {
    val activeSessions: List<ReviewSession>
        get() = sessions.filter { it.isActive }
    val finalizedSessions: List<ReviewSession>
        get() = sessions.filter { !it.isActive }
}

sealed interface ReviewHubEvent {
    data class OpenSession(val sessionId: String) : ReviewHubEvent
    data class OpenIssue(val issueId: String) : ReviewHubEvent
    data class ShowMessage(val message: String) : ReviewHubEvent
}

class ReviewHubViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewHubUiState())
    val uiState: StateFlow<ReviewHubUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ReviewHubEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ReviewHubEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.projectsFlow.collect { projs ->
                _uiState.update { it.copy(projects = projs) }
            }
        }
        viewModelScope.launch {
            repository.isOnlineFlow.collect { online ->
                _uiState.update { it.copy(isOffline = !online) }
            }
        }
        viewModelScope.launch {
            repository.activeWorkspaceFlow.collect { ws ->
                _uiState.update { it.copy(workspaceName = ws?.name ?: "") }
                refresh()
            }
        }
    }

    fun onCodeChange(value: String) {
        _uiState.update { it.copy(codeInput = value.uppercase(), error = null) }
    }

    fun refresh() {
        viewModelScope.launch {
            // Las sesiones que ya se ven se quedan mientras se actualiza; el esqueleto solo sale la primera vez.
            _uiState.update { it.copy(isLoading = it.sessions.isEmpty(), isRefreshing = true, error = null) }
            val result = repository.listReviewSessions()
            result.onSuccess { list ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        sessions = list,
                        error = null,
                        lastUpdatedMillis = nowMillis()
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = err.message ?: "No se pudieron cargar las sesiones de revisión"
                    )
                }
            }
        }
    }

    fun joinByCode() {
        val raw = _uiState.value.codeInput.trim()
        if (raw.isBlank()) {
            _events.tryEmit(ReviewHubEvent.ShowMessage("Ingresa un código de sesión (ej. REV-A1B2C3)"))
            return
        }
        val normalized = if (raw.startsWith("REV-", ignoreCase = true)) raw.uppercase() else "REV-${raw.uppercase()}"
        viewModelScope.launch {
            _uiState.update { it.copy(isJoiningCode = true, error = null) }
            val res = repository.getReviewSession(normalized)
            _uiState.update { it.copy(isJoiningCode = false) }
            res.onSuccess { session ->
                _uiState.update { it.copy(codeInput = "") }
                _events.tryEmit(ReviewHubEvent.OpenSession(session.id))
            }.onFailure { err ->
                _events.tryEmit(
                    ReviewHubEvent.ShowMessage(err.message ?: "No se encontró la sesión $normalized")
                )
            }
        }
    }

    fun promoteSessionTicket(session: ReviewSession, projectId: String, priority: String) {
        val ticketId = session.consolidatedTicketId
        if (ticketId.isNullOrBlank()) {
            _events.tryEmit(ReviewHubEvent.ShowMessage("Esta sesión aún no tiene un ticket consolidado"))
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isPromoting = true) }
            val res = repository.promoteReviewTicketToIssue(
                appId = session.appId,
                ticketId = ticketId,
                projectId = projectId,
                priority = priority
            )
            _uiState.update { it.copy(isPromoting = false) }
            res.onSuccess { (issueId, issueCode) ->
                val label = if (issueCode.isNotBlank()) issueCode else "nueva issue"
                _events.tryEmit(ReviewHubEvent.ShowMessage("Promovido a $label con éxito"))
                if (issueId.isNotBlank()) {
                    _events.tryEmit(ReviewHubEvent.OpenIssue(issueId))
                }
            }.onFailure { err ->
                _events.tryEmit(
                    ReviewHubEvent.ShowMessage(err.message ?: "No se pudo promover el lote a Issue")
                )
            }
        }
    }
}
