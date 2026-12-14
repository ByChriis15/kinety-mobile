package com.apps.kinety_mobile.ui.screens.tickets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.Ticket
import com.apps.kinety_mobile.data.model.TicketMessage
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TicketDetailUiState(
    val ticket: Ticket? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val isBusy: Boolean = false,
    val isSending: Boolean = false,
    val reply: String = "",
    val myUserId: String = "",
    val projects: List<Project> = emptyList()
) {
    val assignedToMe: Boolean get() = ticket?.assigneeId != null && ticket.assigneeId == myUserId
}

sealed interface TicketDetailEvent {
    data class Message(val text: String) : TicketDetailEvent
}

class TicketDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: KinetyRepository
) : ViewModel() {

    private val ticketId: String = savedStateHandle.get<String>("ticketId").orEmpty()

    private val _uiState = MutableStateFlow(TicketDetailUiState())
    val uiState: StateFlow<TicketDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<TicketDetailEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<TicketDetailEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.projectsFlow.collect { projects -> _uiState.update { it.copy(projects = projects) } }
        }
        viewModelScope.launch {
            val me = repository.userIdFlow.first()
            _uiState.update { it.copy(myUserId = me) }
        }
        load(showSkeleton = true)
    }

    fun refresh() = load(showSkeleton = false)
    fun retry() = load(showSkeleton = true)

    private fun load(showSkeleton: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = showSkeleton || it.ticket == null, isRefreshing = !showSkeleton, error = null)
            }
            repository.getTicket(ticketId)
                .onSuccess { t -> _uiState.update { it.copy(ticket = t, isLoading = false, isRefreshing = false) } }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isLoading = false, isRefreshing = false, error = e.message ?: "No se pudo cargar el ticket")
                    }
                }
        }
    }

    fun onReplyChange(value: String) = _uiState.update { it.copy(reply = value) }

    fun setStatus(status: String, rejectionReason: String? = null) =
        update(status = status, rejectionReason = rejectionReason, ok = "Estado actualizado")

    fun setSeverity(severity: String) = update(severity = severity, ok = "Severidad actualizada")

    fun assignToMe() {
        val me = _uiState.value.myUserId
        if (me.isBlank()) return emit("No pudimos identificar tu usuario")
        update(assigneeId = me, ok = "Ticket asignado a ti")
    }

    fun unassign() = update(assigneeId = "", ok = "Ticket sin asignar")

    private fun update(
        status: String? = null,
        severity: String? = null,
        assigneeId: String? = null,
        rejectionReason: String? = null,
        ok: String
    ) {
        val current = _uiState.value.ticket ?: return
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repository.updateTicket(current, status, severity, assigneeId, rejectionReason)
                .onSuccess { updated ->
                    _uiState.update { it.copy(ticket = updated, isBusy = false) }
                    emit(ok)
                    // El servidor agrega mensajes del sistema al cambiar el estado: se vuelven a traer.
                    if (status != null) load(showSkeleton = false)
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isBusy = false) }
                    emit(e.message ?: "No se pudo actualizar el ticket")
                }
        }
    }

    fun sendReply() {
        val current = _uiState.value.ticket ?: return
        val text = _uiState.value.reply.trim()
        if (text.isEmpty() || _uiState.value.isSending) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true) }
            repository.replyToTicket(current, text)
                .onSuccess { msg: TicketMessage ->
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            reply = "",
                            ticket = it.ticket?.copy(messages = it.ticket.messages + msg)
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isSending = false) }
                    emit(e.message ?: "No se pudo enviar la respuesta")
                }
        }
    }

    fun promote(projectId: String) {
        val current = _uiState.value.ticket ?: return
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repository.promoteReviewTicketToIssue(current.appId, current.id, projectId)
                .onSuccess { (_, code) ->
                    _uiState.update { it.copy(isBusy = false) }
                    emit(if (code.isNotBlank()) "Nueva issue $code creada" else "Nueva issue creada")
                    load(showSkeleton = false)
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isBusy = false) }
                    emit(e.message ?: "No se pudo crear la issue")
                }
        }
    }

    private fun emit(text: String) {
        _events.tryEmit(TicketDetailEvent.Message(text))
    }
}
