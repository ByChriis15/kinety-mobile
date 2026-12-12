package com.apps.kinety_mobile.ui.screens.issues

import com.apps.kinety_mobile.platform.AtomicBoolean
import com.apps.kinety_mobile.platform.nowMillis
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssueGoal
import com.apps.kinety_mobile.data.model.IssueLabel
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueType
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.model.User
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UpsertIssueUiState(
    val isEditMode: Boolean = false,
    val projects: List<Project> = emptyList(),
    val modules: List<ProjectModule> = emptyList(),
    val projectMembers: List<User> = emptyList(),
    val projectGoals: List<IssueGoal> = emptyList(),
    val projectLabels: List<IssueLabel> = emptyList(),
    val currentUserId: String = "",
    val isLoadingMembers: Boolean = false,
    val selectedProject: Project? = null,
    val selectedModuleIds: Set<String> = emptySet(),
    val selectedGoal: IssueGoal? = null,
    val selectedLabelIds: Set<String> = emptySet(),
    val selectedAssignee: User? = null,
    val title: String = "",
    val description: String = "",
    val priority: IssuePriority = IssuePriority.MEDIUM,
    val status: IssueStatus = IssueStatus.TODO,
    val type: IssueType = IssueType.ISSUE,
    val dueDate: String? = null,
    val reviewed: Boolean = false,
    val reviewNotes: String = "",
    val code: String = "",
    val errorMessage: String? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false
)

sealed interface UpsertIssueUiEvent {
    data object Saved : UpsertIssueUiEvent
}

class UpsertIssueViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: KinetyRepository
) : ViewModel() {

    private val issueId: String? = savedStateHandle.get<String>("issueId")?.takeIf { it.isNotBlank() }
    private val initialProjectId: String? = savedStateHandle.get<String>("projectId")?.takeIf { it.isNotBlank() }
    private val isEditMode: Boolean = issueId != null
    private val submitLock = AtomicBoolean(false)

    private val formState = MutableStateFlow(UpsertIssueUiState(isEditMode = isEditMode))

    private val _events = MutableSharedFlow<UpsertIssueUiEvent>()
    val events: SharedFlow<UpsertIssueUiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<UpsertIssueUiState> = combine(
        repository.projectsFlow,
        formState
    ) { projects, form ->
        form.copy(projects = projects)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UpsertIssueUiState(isEditMode = isEditMode)
    )

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val myUserId = repository.userIdFlow.first()
            formState.update { it.copy(currentUserId = myUserId) }
            repository.refreshProjects()
            val availableProjects = repository.projectsFlow.value

            if (isEditMode && issueId != null) {
                val existing = repository.getIssueById(issueId, forceRemote = true)
                if (existing != null) {
                    val project = availableProjects.firstOrNull { it.id == existing.projectId }
                        ?: repository.getProjectById(existing.projectId)
                    val initialModIds = existing.modules.map { it.id }.toSet().ifEmpty {
                        setOfNotNull(existing.moduleId)
                    }
                    formState.update {
                        it.copy(
                            title = existing.title,
                            description = existing.description,
                            priority = existing.priority,
                            status = existing.status,
                            type = existing.type,
                            dueDate = existing.dueDate,
                            reviewed = existing.reviewed,
                            reviewNotes = existing.reviewNotes,
                            code = existing.code,
                            selectedProject = project,
                            selectedModuleIds = initialModIds,
                            selectedLabelIds = existing.labels.map { l -> l.id }.toSet()
                        )
                    }
                    if (project != null) {
                        loadProjectMetadata(
                            projectId = project.id,
                            existingAssigneeId = existing.assigneeId,
                            existingAssigneeName = existing.assigneeName,
                            existingGoalId = existing.goalId
                        )
                    }
                }
            } else {
                val project = if (initialProjectId != null) {
                    availableProjects.firstOrNull { it.id == initialProjectId }
                } else {
                    availableProjects.firstOrNull()
                }
                formState.update { it.copy(selectedProject = project) }
                if (project != null) {
                    loadProjectMetadata(projectId = project.id)
                }
            }
            formState.update { it.copy(isLoading = false) }
        }
    }

    private suspend fun loadProjectMetadata(
        projectId: String,
        existingAssigneeId: String? = null,
        existingAssigneeName: String? = null,
        existingGoalId: String? = null
    ) = coroutineScope {
        formState.update { it.copy(isLoadingMembers = true) }
        val modulesDef = async { repository.getModulesForProject(projectId) }
        val membersDef = async { repository.getMembersForProject(projectId) }
        val goalsDef = async { repository.getGoalsForProject(projectId) }
        val labelsDef = async { repository.getLabelsForProject(projectId) }

        val modules = modulesDef.await()
        val members = membersDef.await()
        val goals = goalsDef.await()
        val labels = labelsDef.await()

        val validModIds = modules.map { it.id }.toSet()
        val validLabelIds = labels.map { it.id }.toSet()

        formState.update { current ->
            val assignee = if (existingAssigneeId != null || existingAssigneeName != null) {
                members.firstOrNull {
                    (!existingAssigneeId.isNullOrBlank() && it.id == existingAssigneeId) ||
                        (!existingAssigneeName.isNullOrBlank() && it.name.equals(existingAssigneeName, ignoreCase = true))
                }
            } else {
                current.selectedAssignee?.takeIf { a -> members.any { it.id == a.id } }
            }
            val goal = if (existingGoalId != null) {
                goals.firstOrNull { it.id == existingGoalId }
            } else {
                current.selectedGoal?.takeIf { g -> goals.any { it.id == g.id } }
            }
            current.copy(
                modules = modules,
                projectMembers = members,
                projectGoals = goals,
                projectLabels = labels,
                isLoadingMembers = false,
                selectedAssignee = assignee,
                selectedGoal = goal,
                selectedModuleIds = current.selectedModuleIds.filter { it in validModIds }.toSet(),
                selectedLabelIds = current.selectedLabelIds.filter { it in validLabelIds }.toSet()
            )
        }
    }

    fun selectProject(project: Project) {
        formState.update {
            it.copy(
                selectedProject = project,
                selectedModuleIds = emptySet(),
                selectedGoal = null,
                selectedLabelIds = emptySet(),
                errorMessage = null
            )
        }
        viewModelScope.launch {
            loadProjectMetadata(projectId = project.id)
        }
    }

    fun toggleModule(module: ProjectModule) {
        formState.update { current ->
            val next = current.selectedModuleIds.toMutableSet()
            if (!next.add(module.id)) next.remove(module.id)
            current.copy(selectedModuleIds = next)
        }
    }

    fun selectGoal(goal: IssueGoal?) {
        formState.update { it.copy(selectedGoal = goal) }
    }

    fun toggleLabel(label: IssueLabel) {
        formState.update { current ->
            val next = current.selectedLabelIds.toMutableSet()
            if (!next.add(label.id)) next.remove(label.id)
            current.copy(selectedLabelIds = next)
        }
    }

    fun selectAssignee(user: User?) {
        formState.update { it.copy(selectedAssignee = user) }
    }

    fun assignToMe() {
        val current = formState.value
        val me = current.projectMembers.firstOrNull { it.id == current.currentUserId }
        if (me != null) {
            formState.update { it.copy(selectedAssignee = me) }
        } else if (current.currentUserId.isNotBlank()) {
            viewModelScope.launch {
                val name = repository.userNameFlow.first().ifBlank { "Yo" }
                val email = repository.userEmailFlow.first()
                formState.update {
                    it.copy(
                        selectedAssignee = User(
                            id = current.currentUserId,
                            name = name,
                            email = email,
                            initials = name.take(2).uppercase(),
                            color = "#A33C59"
                        )
                    )
                }
            }
        }
    }

    fun onTitleChange(value: String) {
        formState.update { it.copy(title = value, errorMessage = null) }
    }

    fun onDescriptionChange(value: String) {
        formState.update { it.copy(description = value) }
    }

    fun selectPriority(priority: IssuePriority) {
        formState.update { it.copy(priority = priority) }
    }

    fun selectStatus(status: IssueStatus) {
        formState.update { it.copy(status = status) }
    }

    fun selectType(type: IssueType) {
        formState.update { it.copy(type = type) }
    }

    fun onDueDateChange(isoDate: String?) {
        formState.update { it.copy(dueDate = isoDate) }
    }

    fun onReviewedChange(reviewed: Boolean) {
        formState.update { it.copy(reviewed = reviewed) }
    }

    fun onReviewNotesChange(notes: String) {
        formState.update { it.copy(reviewNotes = notes) }
    }

    fun saveIssue() {
        val current = formState.value
        if (current.title.isBlank()) {
            formState.update { it.copy(errorMessage = "El título es obligatorio") }
            return
        }
        val project = current.selectedProject
        if (project == null) {
            formState.update { it.copy(errorMessage = "Debes seleccionar un proyecto") }
            return
        }
        // Atomic guard prevents duplicate submissions from rapid taps or dual triggers
        if (!submitLock.compareAndSet(false, true)) return

        formState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            val selectedModules = current.modules.filter { it.id in current.selectedModuleIds }
            val selectedLabels = current.projectLabels.filter { it.id in current.selectedLabelIds }
            val targetId = if (isEditMode && issueId != null) issueId else "iss-" + nowMillis()
            val issue = Issue(
                id = targetId,
                projectId = project.id,
                projectName = project.name,
                projectKey = project.key,
                moduleId = selectedModules.firstOrNull()?.id,
                moduleName = selectedModules.firstOrNull()?.name,
                modules = selectedModules,
                code = current.code,
                title = current.title.trim(),
                description = current.description.trim(),
                status = current.status,
                priority = current.priority,
                type = current.type,
                assigneeId = current.selectedAssignee?.id,
                assigneeName = current.selectedAssignee?.name,
                assigneeEmail = current.selectedAssignee?.email,
                dueDate = current.dueDate,
                reviewed = current.reviewed,
                reviewNotes = current.reviewNotes.trim(),
                goalId = current.selectedGoal?.id,
                goalName = current.selectedGoal?.name,
                goal = current.selectedGoal,
                labels = selectedLabels
            )

            val result = if (isEditMode) {
                repository.updateIssue(issue)
            } else {
                repository.createIssue(issue)
            }

            result.fold(
                onSuccess = {
                    // Keep submitLock true while navigating away so no second tap can fire
                    formState.update { it.copy(isSaving = false) }
                    _events.emit(UpsertIssueUiEvent.Saved)
                },
                onFailure = { err ->
                    submitLock.set(false)
                    formState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "No se pudo guardar el issue"
                        )
                    }
                }
            )
        }
    }
}
