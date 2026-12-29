package com.apps.kinety_mobile.ui.screens.issues

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.AuthMode
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssueComment
import com.apps.kinety_mobile.data.model.IssueLabel
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueVersion
import com.apps.kinety_mobile.data.model.User
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IssueDetailUiState(
    val issue: Issue? = null,
    val subtasks: List<Issue> = emptyList(),
    val projectIssues: List<Issue> = emptyList(),
    val projectMembers: List<User> = emptyList(),
    val projectLabels: List<IssueLabel> = emptyList(),
    val comments: List<IssueComment> = emptyList(),
    val versions: List<IssueVersion> = emptyList(),
    val currentUserId: String = "",
    val isRemoteMode: Boolean = true,
    val isLoading: Boolean = true,
    val isSubmittingComment: Boolean = false,
    val isUploadingAttachment: Boolean = false,
    val isLoadingVersions: Boolean = false,
    val commentInput: String = "",
    val newSubtaskInput: String = ""
)

sealed interface IssueDetailUiEvent {
    data class ShowMessage(val message: String) : IssueDetailUiEvent
    data object IssueDeleted : IssueDetailUiEvent

    /** Estado cambiado: la pantalla ofrece «Deshacer». */
    data class StatusChanged(val previous: IssueStatus, val current: IssueStatus) : IssueDetailUiEvent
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
            val userId = repository.userIdFlow.first()
            val remote = repository.authModeFlow.first() != AuthMode.LOCAL
            // Primero lo guardado en el dispositivo: la pantalla se abre al instante y luego se actualiza.
            if (_uiState.value.issue == null && issueId.isNotBlank()) {
                repository.getIssueById(issueId, forceRemote = false)?.let { cached ->
                    _uiState.update {
                        it.copy(issue = cached, currentUserId = userId, isRemoteMode = remote, isLoading = false)
                    }
                }
            }
            val loaded = if (issueId.isNotBlank()) {
                repository.getIssueById(issueId, forceRemote = true) ?: _uiState.value.issue
            } else {
                null
            }
            if (loaded == null) {
                _uiState.update {
                    it.copy(
                        issue = null,
                        currentUserId = userId,
                        isRemoteMode = remote,
                        isLoading = false
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    issue = loaded,
                    currentUserId = userId,
                    isRemoteMode = remote,
                    isLoading = false
                )
            }

            coroutineScope {
                val commentsDef = async { repository.getIssueComments(loaded.id) }
                val labelsDef = async { repository.getLabelsForProject(loaded.projectId) }
                val membersDef = async { repository.getMembersForProject(loaded.projectId) }
                val projectIssuesDef = async { repository.getIssuesForProject(loaded.projectId) }

                val comments = commentsDef.await()
                val labels = labelsDef.await()
                val members = membersDef.await()
                val projectIssues = projectIssuesDef.await()
                val subtasks = projectIssues.filter { it.parentId == loaded.id }

                _uiState.update {
                    it.copy(
                        comments = comments,
                        projectLabels = labels,
                        projectMembers = members,
                        projectIssues = projectIssues,
                        subtasks = subtasks
                    )
                }
            }
        }
    }

    /** Cambio optimista: se ve al instante y se revierte si el servidor lo rechaza. */
    fun updateStatus(newStatus: IssueStatus) = changeStatus(newStatus, isUndo = false)

    fun undoStatus(previous: IssueStatus) = changeStatus(previous, isUndo = true)

    private fun changeStatus(newStatus: IssueStatus, isUndo: Boolean) {
        val currentIssue = _uiState.value.issue ?: return
        val previous = currentIssue.status
        if (previous == newStatus) return
        _uiState.update { it.copy(issue = currentIssue.copy(status = newStatus)) }
        viewModelScope.launch {
            val ok = repository.updateIssueStatus(currentIssue.id, newStatus)
            if (!ok) {
                _uiState.update { state -> state.copy(issue = state.issue?.copy(status = previous)) }
                _events.emit(IssueDetailUiEvent.ShowMessage("No se pudo cambiar el estado. Volvió a ${previous.displayName}."))
                return@launch
            }
            if (!isUndo) _events.emit(IssueDetailUiEvent.StatusChanged(previous, newStatus))
            reload()
        }
    }

    fun retry() {
        _uiState.update { it.copy(isLoading = true) }
        reload()
    }

    fun updatePriority(newPriority: IssuePriority) {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.updateIssuePriority(currentIssue.id, newPriority).fold(
                onSuccess = {
                    reload()
                    _events.emit(IssueDetailUiEvent.ShowMessage("Prioridad cambiada a ${newPriority.displayName}"))
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al actualizar prioridad")) }
            )
        }
    }

    fun updateAssignee(user: User?) {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.updateIssueAssignee(currentIssue.id, user).fold(
                onSuccess = {
                    reload()
                    _events.emit(
                        IssueDetailUiEvent.ShowMessage(
                            if (user != null) "Asignado a ${user.name}" else "Issue desasignada"
                        )
                    )
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al asignar issue")) }
            )
        }
    }

    fun assignToMe() {
        val state = _uiState.value
        val me = state.projectMembers.firstOrNull { it.id == state.currentUserId }
        if (me != null) {
            updateAssignee(me)
        } else if (state.currentUserId.isNotBlank()) {
            viewModelScope.launch {
                val name = repository.userNameFlow.first().ifBlank { "Yo" }
                val email = repository.userEmailFlow.first()
                updateAssignee(
                    User(
                        id = state.currentUserId,
                        name = name,
                        email = email,
                        initials = name.take(2).uppercase(),
                        color = "#A33C59"
                    )
                )
            }
        }
    }

    fun updateDueDate(dueDate: String?) {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.updateIssueDueDate(currentIssue.id, dueDate).fold(
                onSuccess = {
                    reload()
                    _events.emit(
                        IssueDetailUiEvent.ShowMessage(
                            if (dueDate != null) "Fecha límite actualizada: $dueDate" else "Fecha límite eliminada"
                        )
                    )
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al actualizar fecha")) }
            )
        }
    }

    fun updateReview(reviewed: Boolean, reviewNotes: String) {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.updateIssueReview(currentIssue.id, reviewed, reviewNotes).fold(
                onSuccess = {
                    reload()
                    _events.emit(
                        IssueDetailUiEvent.ShowMessage(
                            if (reviewed) "Issue marcada como revisada" else "Revisión actualizada"
                        )
                    )
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al guardar revisión")) }
            )
        }
    }

    fun toggleLabel(labelId: String) {
        val currentIssue = _uiState.value.issue ?: return
        val currentIds = currentIssue.labels.map { it.id }.toMutableSet()
        if (!currentIds.add(labelId)) currentIds.remove(labelId)
        viewModelScope.launch {
            repository.setIssueLabels(currentIssue.id, currentIds.toList()).fold(
                onSuccess = { reload() },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al actualizar etiquetas")) }
            )
        }
    }

    fun createAndAttachLabel(name: String, color: String) {
        val currentIssue = _uiState.value.issue ?: return
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.createProjectLabel(currentIssue.projectId, clean, color).fold(
                onSuccess = { created ->
                    val nextIds = (currentIssue.labels.map { it.id } + created.id).distinct()
                    repository.setIssueLabels(currentIssue.id, nextIds)
                    reload()
                    _events.emit(IssueDetailUiEvent.ShowMessage("Etiqueta '${created.name}' agregada"))
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al crear etiqueta")) }
            )
        }
    }

    fun onNewSubtaskInputChange(value: String) {
        _uiState.update { it.copy(newSubtaskInput = value) }
    }

    fun addSubtask() {
        val currentIssue = _uiState.value.issue ?: return
        val title = _uiState.value.newSubtaskInput.trim()
        if (title.isBlank()) return
        _uiState.update { it.copy(newSubtaskInput = "") }
        viewModelScope.launch {
            repository.createSubtask(currentIssue.id, title).fold(
                onSuccess = {
                    reload()
                    _events.emit(IssueDetailUiEvent.ShowMessage("Subtarea creada"))
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "No se pudo crear la subtarea")) }
            )
        }
    }

    fun toggleSubtaskDone(subtask: Issue) {
        val nextStatus = if (subtask.status == IssueStatus.DONE) IssueStatus.TODO else IssueStatus.DONE
        viewModelScope.launch {
            repository.updateIssueStatus(subtask.id, nextStatus)
            reload()
        }
    }

    fun unlinkParent() {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.setIssueParent(currentIssue.id, null).fold(
                onSuccess = {
                    reload()
                    _events.emit(IssueDetailUiEvent.ShowMessage("Issue desvinculada del padre"))
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "No se pudo desvincular")) }
            )
        }
    }

    fun addDependency(otherIssueId: String, relation: String) {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.addIssueDependency(currentIssue.id, otherIssueId, relation).fold(
                onSuccess = {
                    reload()
                    _events.emit(IssueDetailUiEvent.ShowMessage("Dependencia agregada"))
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al agregar dependencia")) }
            )
        }
    }

    fun removeDependency(otherIssueId: String) {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.removeIssueDependency(currentIssue.id, otherIssueId).fold(
                onSuccess = {
                    reload()
                    _events.emit(IssueDetailUiEvent.ShowMessage("Dependencia eliminada"))
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al eliminar dependencia")) }
            )
        }
    }

    fun uploadAttachment(filename: String, contentType: String, bytes: ByteArray) {
        val currentIssue = _uiState.value.issue ?: return
        _uiState.update { it.copy(isUploadingAttachment = true) }
        viewModelScope.launch {
            repository.uploadIssueAttachment(currentIssue.id, filename, contentType, bytes).fold(
                onSuccess = {
                    _uiState.update { it.copy(isUploadingAttachment = false) }
                    reload()
                    _events.emit(IssueDetailUiEvent.ShowMessage("Adjunto subido"))
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isUploadingAttachment = false) }
                    _events.emit(IssueDetailUiEvent.ShowMessage(err.message ?: "No se pudo subir el adjunto"))
                }
            )
        }
    }

    fun deleteAttachment(attachmentId: String) {
        viewModelScope.launch {
            repository.deleteAttachment(attachmentId).fold(
                onSuccess = {
                    reload()
                    _events.emit(IssueDetailUiEvent.ShowMessage("Adjunto eliminado"))
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al eliminar adjunto")) }
            )
        }
    }

    fun onCommentInputChange(value: String) {
        _uiState.update { it.copy(commentInput = value) }
    }

    fun submitComment() {
        val currentIssue = _uiState.value.issue ?: return
        val body = _uiState.value.commentInput.trim()
        if (body.isBlank() || _uiState.value.isSubmittingComment) return
        _uiState.update { it.copy(isSubmittingComment = true) }
        viewModelScope.launch {
            repository.createIssueComment(currentIssue.id, body).fold(
                onSuccess = {
                    _uiState.update { it.copy(commentInput = "", isSubmittingComment = false) }
                    reload()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmittingComment = false) }
                    _events.emit(IssueDetailUiEvent.ShowMessage(err.message ?: "Error al publicar comentario"))
                }
            )
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            repository.deleteIssueComment(commentId).fold(
                onSuccess = {
                    reload()
                    _events.emit(IssueDetailUiEvent.ShowMessage("Comentario eliminado"))
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al eliminar comentario")) }
            )
        }
    }

    fun toggleCommentReaction(commentId: String, emoji: String) {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.toggleIssueCommentReaction(currentIssue.id, commentId, emoji)
            reload()
        }
    }

    fun loadVersions() {
        val currentIssue = _uiState.value.issue ?: return
        _uiState.update { it.copy(isLoadingVersions = true) }
        viewModelScope.launch {
            val versions = repository.getIssueVersions(currentIssue.id)
            _uiState.update { it.copy(versions = versions, isLoadingVersions = false) }
        }
    }

    fun restoreVersion(versionId: String) {
        val currentIssue = _uiState.value.issue ?: return
        viewModelScope.launch {
            repository.restoreIssueVersion(currentIssue.id, versionId).fold(
                onSuccess = {
                    reload()
                    _events.emit(IssueDetailUiEvent.ShowMessage("Versión restaurada"))
                },
                onFailure = { _events.emit(IssueDetailUiEvent.ShowMessage(it.message ?: "Error al restaurar versión")) }
            )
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
