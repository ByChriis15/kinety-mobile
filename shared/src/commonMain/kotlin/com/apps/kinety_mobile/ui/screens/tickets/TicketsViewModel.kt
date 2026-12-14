package com.apps.kinety_mobile.ui.screens.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Ticket
import com.apps.kinety_mobile.data.model.TicketInbox
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TicketsUiState(
    val inbox: TicketInbox = TicketInbox.INBOX,
    val search: String = "",
    val tickets: List<Ticket> = emptyList(),
    val total: Int = 0,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val workspaceName: String = ""
) {
    val hasFilters: Boolean get() = search.isNotBlank()
}

class TicketsViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TicketsUiState())
    val uiState: StateFlow<TicketsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            repository.activeWorkspaceFlow.collect { ws ->
                _uiState.update { it.copy(workspaceName = ws?.name.orEmpty()) }
                load(showSkeleton = true)
            }
        }
    }

    fun selectInbox(inbox: TicketInbox) {
        if (inbox == _uiState.value.inbox) return
        _uiState.update { it.copy(inbox = inbox, tickets = emptyList(), total = 0) }
        load(showSkeleton = true)
    }

    fun onSearchChange(value: String) {
        _uiState.update { it.copy(search = value) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400)
            load(showSkeleton = true)
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _uiState.update { it.copy(search = "") }
        load(showSkeleton = true)
    }

    /** Pull to refresh: conserva la lista mientras se vuelve a pedir. */
    fun refresh() = load(showSkeleton = false)

    fun retry() = load(showSkeleton = true)

    private fun load(showSkeleton: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = showSkeleton || it.tickets.isEmpty(), isRefreshing = !showSkeleton, error = null)
            }
            val state = _uiState.value
            val result = repository.listTickets(state.inbox, state.search.takeIf { it.isNotBlank() })
            result.onSuccess { page ->
                _uiState.update {
                    it.copy(tickets = page.tickets, total = page.total, isLoading = false, isRefreshing = false, error = null)
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, error = e.message ?: "No se pudieron cargar los tickets")
                }
            }
        }
    }
}
