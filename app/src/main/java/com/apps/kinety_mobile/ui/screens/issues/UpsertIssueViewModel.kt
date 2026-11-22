package com.apps.kinety_mobile.ui.screens.issues

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueType
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.model.User
import com.apps.kinety_mobile.data.repository.KinetyRepository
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

data class UpsertIssueUiState(
    val isEditMode: Boolean = false,
    val projects: List<Project> = emptyList(),
    val modules: List<ProjectModule> = emptyList(),
    val projectMembers: List<User> = emptyList(),
    val isLoadingMembers: Boolean = false,
    val selectedProject: Project? = null,
    val selectedModule: ProjectModule? = null,
    val selectedAssignee: User? = null,
    val title: String = "",
    val description: String = "",
    val priority: IssuePriority = IssuePriority.MEDIUM,
    val status: IssueStatus = IssueStatus.TODO,
    val type: IssueType = IssueType.ISSUE,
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
            repository.refreshProjects()
            val availableProjects = repository.projectsFlow.value

            if (isEditMode && issueId != null) {
                val existing = repository.getIssueById(issueId)
                if (existing != null) {
                    val project = availableProjects.firstOrNull { it.id == existing.projectId }
                        ?: repository.getProjectById(existing.projectId)
                    formState.update {
                        it.copy(
                            title = existing.title,
                            description = existing.description,
                            priority = existing.priority,
                            status = existing.status,
                            type = existing.type,
                            code = existing.code,
                            selectedProject = project
                        )
                    }
                    if (project != null) {
                        val modules = repository.getModulesForProject(project.id)
                        formState.update { it.copy(isLoadingMembers = true) }
                        val members = repository.getMembersForProject(project.id)
                        val assignee = members.firstOrNull {
                            (!existing.assigneeId.isNullOrBlank() && it.id == existing.assigneeId) ||
                                (!existing.assigneeName.isNullOrBlank() && it.name.equals(existing.assigneeName, ignoreCase = true))
                        }
                        formState.update {
                            it.copy(
                                modules = modules,
                                selectedModule = modules.firstOrNull { m -> m.id == existing.moduleId },
                                projectMembers = members,
                                isLoadingMembers = false,
                                selectedAssignee = assignee
                            )
                        }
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
                    val modules = repository.getModulesForProject(project.id)
                    formState.update { it.copy(isLoadingMembers = true) }
                    val members = repository.getMembersForProject(project.id)
                    formState.update {
                        it.copy(
                            modules = modules,
                            selectedModule = modules.firstOrNull(),
                            projectMembers = members,
                            isLoadingMembers = false,
                            selectedAssignee = null
                        )
                    }
                }
            }
            formState.update { it.copy(isLoading = false) }
        }
    }

    fun selectProject(project: Project) {
        formState.update { it.copy(selectedProject = project, isLoadingMembers = true, errorMessage = null) }
        viewModelScope.launch {
            val modules = repository.getModulesForProject(project.id)
            val members = repository.getMembersForProject(project.id)
            formState.update { current ->
                val validAssignee = current.selectedAssignee?.takeIf { assignee ->
                    members.any { it.id == assignee.id }
                }
                current.copy(
                    modules = modules,
                    selectedModule = modules.firstOrNull(),
                    projectMembers = members,
                    isLoadingMembers = false,
                    selectedAssignee = validAssignee
                )
            }
        }
    }

    fun selectModule(module: ProjectModule?) {
        formState.update { it.copy(selectedModule = module) }
    }

    fun selectAssignee(user: User?) {
        formState.update { it.copy(selectedAssignee = user) }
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

    fun saveIssue() {
        val current = formState.value
        if (current.isSaving) return
        if (current.title.isBlank()) {
            formState.update { it.copy(errorMessage = "El título es obligatorio") }
            return
        }
        val project = current.selectedProject
        if (project == null) {
            formState.update { it.copy(errorMessage = "Debes seleccionar un proyecto") }
            return
        }

        formState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            val targetId = if (isEditMode && issueId != null) issueId else "iss-" + System.currentTimeMillis()
            val issue = Issue(
                id = targetId,
                projectId = project.id,
                projectName = project.name,
                projectKey = project.key,
                moduleId = current.selectedModule?.id,
                moduleName = current.selectedModule?.name,
                code = current.code,
                title = current.title.trim(),
                description = current.description.trim(),
                status = current.status,
                priority = current.priority,
                type = current.type,
                assigneeId = current.selectedAssignee?.id,
                assigneeName = current.selectedAssignee?.name,
                assigneeEmail = current.selectedAssignee?.email
            )

            if (isEditMode) {
                repository.updateIssue(issue)
            } else {
                repository.createIssue(issue)
            }
            formState.update { it.copy(isSaving = false) }
            _events.emit(UpsertIssueUiEvent.Saved)
        }
    }
}
