package com.apps.kinety_mobile.ui.screens.projects

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssueGoal
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ProjectIssueViewMode {
    LIST,
    BOARD
}

enum class ProjectIssueSortMode(val label: String) {
    UPDATED("Más recientes"),
    PRIORITY("Prioridad"),
    CODE("Código")
}

data class ProjectAssigneeOption(
    val id: String?,
    val name: String
)

data class ProjectDetailUiState(
    val projectId: String = "",
    val project: Project? = null,
    val goals: List<IssueGoal> = emptyList(),
    val modules: List<ProjectModule> = emptyList(),
    val issues: List<Issue> = emptyList(),
    val filteredIssues: List<Issue> = emptyList(),
    val groupedIssues: List<Pair<IssueStatus, List<Issue>>> = emptyList(),
    val assignees: List<ProjectAssigneeOption> = emptyList(),
    val isLoading: Boolean = true,
    val selectedTab: Int = 0,
    val viewMode: ProjectIssueViewMode = ProjectIssueViewMode.LIST,
    val searchQuery: String = "",
    val onlyMine: Boolean = false,
    val onlyUnassigned: Boolean = false,
    val selectedAssigneeName: String? = null,
    val selectedStatusFilter: IssueStatus? = null,
    val selectedPriorityFilter: IssuePriority? = null,
    val selectedModuleId: String? = null,
    val selectedGoalId: String? = null,
    val sortMode: ProjectIssueSortMode = ProjectIssueSortMode.UPDATED,
    val collapsedStatuses: Set<IssueStatus> = emptySet(),
    val activeFiltersCount: Int = 0
)

sealed interface ProjectDetailUiEvent {
    data class ShowMessage(val message: String) : ProjectDetailUiEvent
    data object ProjectDeleted : ProjectDetailUiEvent
}

class ProjectDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: KinetyRepository
) : ViewModel() {

    private val projectId: String = savedStateHandle["projectId"] ?: ""

    private val _uiState = MutableStateFlow(ProjectDetailUiState(projectId = projectId))
    val uiState: StateFlow<ProjectDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ProjectDetailUiEvent>()
    val events: SharedFlow<ProjectDetailUiEvent> = _events.asSharedFlow()

    private var currentUserId: String = ""
    private var currentUserName: String = ""
    private var currentUserEmail: String = ""

    init {
        if (projectId.isNotBlank()) {
            viewModelScope.launch {
                currentUserId = repository.userIdFlow.first()
                currentUserName = repository.userNameFlow.first()
                currentUserEmail = repository.userEmailFlow.first()
                repository.setLastProjectId(projectId)
                reload()
            }
            // Observe global issues stream so edits/creates reflect immediately
            viewModelScope.launch {
                combine(
                    repository.issuesFlow,
                    repository.projectsFlow
                ) { allIssues, allProjects ->
                    val proj = allProjects.firstOrNull { it.id == projectId }
                    val projIssues = allIssues.filter { it.projectId == projectId }
                    proj to projIssues
                }.collect { (proj, projIssues) ->
                    if (proj != null || projIssues.isNotEmpty()) {
                        _uiState.update { current ->
                            val nextIssues = if (projIssues.isNotEmpty() || !current.isLoading) projIssues else current.issues
                            recomputeDerived(
                                current.copy(
                                    project = proj ?: current.project,
                                    issues = nextIssues
                                )
                            )
                        }
                    }
                }
            }
        } else {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun reload() {
        viewModelScope.launch {
            val project = repository.getProjectById(projectId)
            val goals = repository.getGoalsForProject(projectId)
            val modules = repository.getModulesForProject(projectId)
            val issues = repository.getIssuesForProject(projectId)
            _uiState.update { current ->
                recomputeDerived(
                    current.copy(
                        project = project ?: current.project,
                        goals = goals,
                        modules = modules,
                        issues = issues,
                        isLoading = false
                    )
                )
            }
        }
    }

    fun selectTab(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
    }

    fun setViewMode(mode: ProjectIssueViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { recomputeDerived(it.copy(searchQuery = query)) }
    }

    fun toggleOnlyMine() {
        _uiState.update { current ->
            val next = !current.onlyMine
            recomputeDerived(
                current.copy(
                    onlyMine = next,
                    onlyUnassigned = if (next) false else current.onlyUnassigned,
                    selectedAssigneeName = if (next) null else current.selectedAssigneeName
                )
            )
        }
    }

    fun toggleOnlyUnassigned() {
        _uiState.update { current ->
            val next = !current.onlyUnassigned
            recomputeDerived(
                current.copy(
                    onlyUnassigned = next,
                    onlyMine = if (next) false else current.onlyMine,
                    selectedAssigneeName = if (next) null else current.selectedAssigneeName
                )
            )
        }
    }

    fun toggleAssigneeFilter(assigneeName: String) {
        _uiState.update { current ->
            val next = if (current.selectedAssigneeName == assigneeName) null else assigneeName
            recomputeDerived(
                current.copy(
                    selectedAssigneeName = next,
                    onlyMine = if (next != null) false else current.onlyMine,
                    onlyUnassigned = if (next != null) false else current.onlyUnassigned
                )
            )
        }
    }

    fun setStatusFilter(status: IssueStatus?) {
        _uiState.update { recomputeDerived(it.copy(selectedStatusFilter = status)) }
    }

    fun setPriorityFilter(priority: IssuePriority?) {
        _uiState.update { recomputeDerived(it.copy(selectedPriorityFilter = priority)) }
    }

    fun setModuleFilter(moduleId: String?) {
        _uiState.update { recomputeDerived(it.copy(selectedModuleId = moduleId)) }
    }

    fun setGoalFilter(goalId: String?, switchToIssuesTab: Boolean = false) {
        _uiState.update {
            recomputeDerived(
                it.copy(
                    selectedGoalId = goalId,
                    selectedTab = if (switchToIssuesTab) 0 else it.selectedTab
                )
            )
        }
    }

    fun setSortMode(sortMode: ProjectIssueSortMode) {
        _uiState.update { recomputeDerived(it.copy(sortMode = sortMode)) }
    }

    fun clearAllFilters() {
        _uiState.update { current ->
            recomputeDerived(
                current.copy(
                    searchQuery = "",
                    onlyMine = false,
                    onlyUnassigned = false,
                    selectedAssigneeName = null,
                    selectedStatusFilter = null,
                    selectedPriorityFilter = null,
                    selectedModuleId = null,
                    selectedGoalId = null
                )
            )
        }
    }

    fun toggleStatusGroupCollapse(status: IssueStatus) {
        _uiState.update { current ->
            val next = if (status in current.collapsedStatuses) {
                current.collapsedStatuses - status
            } else {
                current.collapsedStatuses + status
            }
            current.copy(collapsedStatuses = next)
        }
    }

    fun addGoal(name: String, description: String, color: String, status: String, targetDate: String?) {
        val currentProject = _uiState.value.project ?: return
        viewModelScope.launch {
            val res = repository.createGoal(currentProject.id, name, description, color, status, targetDate)
            res.onSuccess {
                reload()
                _events.emit(ProjectDetailUiEvent.ShowMessage("Meta creada"))
            }.onFailure { err ->
                _events.emit(ProjectDetailUiEvent.ShowMessage(err.message ?: "No se pudo crear la meta"))
            }
        }
    }

    fun updateGoal(goalId: String, name: String, description: String, color: String, status: String, targetDate: String?) {
        viewModelScope.launch {
            val res = repository.updateGoal(goalId, name, description, color, status, targetDate)
            res.onSuccess {
                reload()
                _events.emit(ProjectDetailUiEvent.ShowMessage("Meta actualizada"))
            }.onFailure { err ->
                _events.emit(ProjectDetailUiEvent.ShowMessage(err.message ?: "No se pudo actualizar la meta"))
            }
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            val res = repository.deleteGoal(goalId)
            res.onSuccess {
                if (_uiState.value.selectedGoalId == goalId) {
                    setGoalFilter(null)
                }
                reload()
                _events.emit(ProjectDetailUiEvent.ShowMessage("Meta eliminada"))
            }.onFailure { err ->
                _events.emit(ProjectDetailUiEvent.ShowMessage(err.message ?: "No se pudo eliminar la meta"))
            }
        }
    }

    fun addModule(name: String, description: String) {
        val currentProject = _uiState.value.project ?: return
        viewModelScope.launch {
            val newMod = ProjectModule(
                id = "mod-" + System.currentTimeMillis(),
                projectId = currentProject.id,
                name = name,
                description = description
            )
            repository.createModule(newMod)
            reload()
            _events.emit(ProjectDetailUiEvent.ShowMessage("Módulo agregado"))
        }
    }

    fun deleteModule(moduleId: String) {
        viewModelScope.launch {
            repository.deleteModule(moduleId)
            reload()
            _events.emit(ProjectDetailUiEvent.ShowMessage("Módulo eliminado"))
        }
    }

    fun deleteProject() {
        val currentProject = _uiState.value.project ?: return
        viewModelScope.launch {
            repository.deleteProject(currentProject.id)
            _events.emit(ProjectDetailUiEvent.ProjectDeleted)
        }
    }

    private fun recomputeDerived(state: ProjectDetailUiState): ProjectDetailUiState {
        val query = state.searchQuery.trim()
        val assignees = state.issues
            .mapNotNull { issue ->
                val name = issue.assigneeName?.trim()
                if (name.isNullOrBlank()) null else ProjectAssigneeOption(issue.assigneeId, name)
            }
            .distinctBy { it.name.lowercase() }
            .take(5)

        val filtered = state.issues.filter { issue ->
            val matchesQuery = query.isEmpty() ||
                issue.title.contains(query, ignoreCase = true) ||
                issue.code.contains(query, ignoreCase = true) ||
                issue.description.contains(query, ignoreCase = true)

            val matchesMine = !state.onlyMine || isAssignedToCurrentUser(issue)
            val matchesUnassigned = !state.onlyUnassigned ||
                (issue.assigneeId.isNullOrBlank() && issue.assigneeName.isNullOrBlank())
            val matchesAssignee = state.selectedAssigneeName == null ||
                issue.assigneeName.equals(state.selectedAssigneeName, ignoreCase = true)
            val matchesStatus = state.selectedStatusFilter == null ||
                issue.status == state.selectedStatusFilter
            val matchesPriority = state.selectedPriorityFilter == null ||
                issue.priority == state.selectedPriorityFilter
            val matchesModule = state.selectedModuleId == null ||
                issue.moduleId == state.selectedModuleId ||
                issue.modules.any { it.id == state.selectedModuleId }
            val matchesGoal = state.selectedGoalId == null ||
                issue.goalId == state.selectedGoalId ||
                issue.goal?.id == state.selectedGoalId

            matchesQuery && matchesMine && matchesUnassigned && matchesAssignee &&
                matchesStatus && matchesPriority && matchesModule && matchesGoal
        }

        val sorted = when (state.sortMode) {
            ProjectIssueSortMode.UPDATED -> filtered.sortedByDescending { it.updatedAt }
            ProjectIssueSortMode.PRIORITY -> filtered.sortedBy { it.priority.ordinal }
            ProjectIssueSortMode.CODE -> filtered.sortedBy { it.code }
        }

        val statusOrder = listOf(
            IssueStatus.BACKLOG,
            IssueStatus.TODO,
            IssueStatus.IN_PROGRESS,
            IssueStatus.DONE,
            IssueStatus.CANCELLED
        )
        val grouped = statusOrder.mapNotNull { status ->
            val bucket = sorted.filter { it.status == status }
            if (bucket.isNotEmpty()) status to bucket else null
        }

        val activeFiltersCount = listOfNotNull(
            state.selectedStatusFilter,
            state.selectedPriorityFilter,
            state.selectedModuleId,
            state.selectedGoalId
        ).size

        return state.copy(
            filteredIssues = sorted,
            groupedIssues = grouped,
            assignees = assignees,
            activeFiltersCount = activeFiltersCount
        )
    }

    private fun isAssignedToCurrentUser(issue: Issue): Boolean {
        if (currentUserId.isNotBlank() && issue.assigneeId == currentUserId) return true
        if (currentUserEmail.isNotBlank() && issue.assigneeEmail.equals(currentUserEmail, ignoreCase = true)) return true
        if (currentUserName.isNotBlank() && issue.assigneeName.equals(currentUserName, ignoreCase = true)) return true
        return false
    }
}
