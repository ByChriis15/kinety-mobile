package com.apps.kinety_mobile.ui.screens.issues

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IssueDetailUiState(
    val issue: Issue? = null,
    val isLoading: Boolean = true
)

sealed interface IssueDetailUiEvent {
    data class ShowMessage(val message: String) : IssueDetailUiEvent
    data object IssueDeleted : IssueDetailUiEvent
}

class IssueDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: KinetyRepository
) : ViewModel() {

    private val issueId: String = savedStateHandle["issueId"] ?: ""

    private val _uiState = MutableStateFlow(IssueDetailUiState())
    val uiState: StateFlow<IssueDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<IssueDetailUiEvent>()
    val events: SharedFlow<IssueDetailUiEvent> = _events.asSharedFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            val loaded = if (issueId.isNotBlank()) repository.getIssueById(issueId) else null
            _uiState.update { it.copy(issue = loaded, isLoading = false) }
        }
    }

    fun updateStatus(newStatus: IssueStatus) {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.updateIssueStatus(currentIssue.id, newStatus)
            reload()
            _events.emit(IssueDetailUiEvent.ShowMessage("Estado cambiado a ${newStatus.displayName}"))
        }
    }

    fun deleteIssue() {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.deleteIssue(currentIssue.id)
            _events.emit(IssueDetailUiEvent.IssueDeleted)
        }
    }
}
