package com.apps.kinety_mobile.ui.screens.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueType
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableSharedFlow
import com.apps.kinety_mobile.platform.matchesSearch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val FEED_PAGE_SIZE = 40

enum class FeedDateFilter(val displayName: String) {
    ALL("Todas"),
    OVERDUE("Vencidas"),
    TODAY("Hoy"),
    THIS_WEEK("Esta semana"),
    NO_DATE("Sin fecha")
}

data class FeedUiState(
    val activeWorkspace: Workspace? = null,
    val workspaces: List<Workspace> = emptyList(),
    val projects: List<Project> = emptyList(),
    val displayedIssues: List<Issue> = emptyList(),
    val groupedIssues: List<Pair<IssueStatus, List<Issue>>> = emptyList(),
    val collapsedStatuses: Set<IssueStatus> = emptySet(),
    val isCompactView: Boolean = true,
    val totalFilteredCount: Int = 0,
    val hasMore: Boolean = false,
    val selectedProjectId: String? = null,
    val selectedStatusFilter: String = "all",
    val selectedDateFilter: FeedDateFilter = FeedDateFilter.ALL,
    val selectedTypeFilter: IssueType? = null,
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val isLoadingIssues: Boolean = false,
    val isSyncing: Boolean = false,
    val isOnline: Boolean = true,
    val pendingOpsCount: Int = 0,
    val backlogCount: Int = 0,
    val todoCount: Int = 0,
    val inProgressCount: Int = 0,
    val doneCount: Int = 0
)

private data class FeedFilterState(
    val selectedProjectId: String? = null,
    val selectedStatusFilter: String = "all",
    val selectedDateFilter: FeedDateFilter = FeedDateFilter.ALL,
    val selectedTypeFilter: IssueType? = null,
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val visibleCount: Int = FEED_PAGE_SIZE,
    val collapsedStatuses: Set<IssueStatus> = emptySet(),
    val isCompactView: Boolean = true
)

private data class FeedDataSnapshot(
    val issues: List<Issue>,
    val projects: List<Project>,
    val activeWorkspace: Workspace?,
    val workspaces: List<Workspace>,
    val isLoadingIssues: Boolean,
    val isSyncing: Boolean,
    val isOnline: Boolean,
    val pendingOpsCount: Int
)

/** Un cambio de estado que se puede deshacer. [clearedActiveWork]: no queda nada por hacer ni en progreso. */
data class FeedStatusChange(
    val issue: Issue,
    val previous: IssueStatus,
    val newStatus: IssueStatus,
    val message: String,
    val clearedActiveWork: Boolean
)

class FeedViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val filterState = MutableStateFlow(FeedFilterState())

    private val _statusChanges = MutableSharedFlow<FeedStatusChange>()

    /** Cambios de estado hechos desde la lista: la pantalla ofrece «Deshacer» y celebra los hitos. */
    val statusChanges: SharedFlow<FeedStatusChange> = _statusChanges.asSharedFlow()

    /**
     * Cambia el estado desde el menú contextual. El repositorio lo aplica al instante en la caché local
     * (y lo encola si no hay red), así que la lista se actualiza sin esperar al servidor.
     */
    fun changeStatus(issue: Issue, newStatus: IssueStatus, isUndo: Boolean = false) {
        if (issue.status == newStatus) return
        val activeBefore = uiState.value.let { it.todoCount + it.inProgressCount }
        viewModelScope.launch {
            val ok = repository.updateIssueStatus(issue.id, newStatus)
            if (!ok) {
                _snackbarMessages.emit("No se pudo cambiar el estado de ${issue.code}. Prueba otra vez.")
                return@launch
            }
            if (isUndo) return@launch
            val wasActive = issue.status == IssueStatus.TODO || issue.status == IssueStatus.IN_PROGRESS
            val clearedAll = wasActive && newStatus == IssueStatus.DONE && activeBefore == 1
            _statusChanges.emit(
                FeedStatusChange(
                    issue = issue,
                    previous = issue.status,
                    newStatus = newStatus,
                    message = "${issue.code} pasó a ${newStatus.displayName}",
                    clearedActiveWork = clearedAll
                )
            )
        }
    }

    fun clearFilters() {
        val hadProject = filterState.value.selectedProjectId != null
        filterState.update {
            it.copy(
                selectedProjectId = null,
                selectedStatusFilter = "all",
                selectedDateFilter = FeedDateFilter.ALL,
                selectedTypeFilter = null,
                searchQuery = "",
                visibleCount = FEED_PAGE_SIZE
            )
        }
        if (hadProject) {
            viewModelScope.launch {
                repository.loadProjectSegmentAsync(
                    projectId = null,
                    statusFilter = null,
                    searchQuery = null,
                    forceRefresh = false
                )
            }
        }
    }

    private val _snackbarMessages = MutableSharedFlow<String>()
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val syncStatusFlow = combine(
        repository.isLoadingIssuesFlow,
        repository.isSyncingFlow,
        repository.isOnlineFlow,
        repository.pendingOpsCountFlow
    ) { isLoading, isSyncing, isOnline, pendingOps ->
        SyncMeta(isLoading, isSyncing, isOnline, pendingOps)
    }

    private val dataSnapshot = combine(
        repository.issuesFlow,
        repository.projectsFlow,
        repository.activeWorkspaceFlow,
        repository.workspacesFlow,
        syncStatusFlow
    ) { issues, projects, workspace, workspaces, sync ->
        FeedDataSnapshot(
            issues = issues,
            projects = projects,
            activeWorkspace = workspace,
            workspaces = workspaces,
            isLoadingIssues = sync.isLoadingIssues,
            isSyncing = sync.isSyncing,
            isOnline = sync.isOnline,
            pendingOpsCount = sync.pendingOpsCount
        )
    }

    val uiState: StateFlow<FeedUiState> = combine(
        dataSnapshot,
        filterState
    ) { data, filter ->
        val query = filter.searchQuery.trim()
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        val weekEnd = today.plus(7, DateTimeUnit.DAY)
        val filtered = data.issues.filter { issue ->
            val matchesStatus = filter.selectedStatusFilter == "all" ||
                issue.status.rawValue == filter.selectedStatusFilter
            val matchesType = filter.selectedTypeFilter == null ||
                issue.type == filter.selectedTypeFilter
            val matchesDate = when (filter.selectedDateFilter) {
                FeedDateFilter.ALL -> true
                FeedDateFilter.NO_DATE -> issue.dueDate.isNullOrBlank()
                FeedDateFilter.OVERDUE -> {
                    val due = parseIssueDueDate(issue.dueDate)
                    due != null && due < today &&
                        issue.status != IssueStatus.DONE &&
                        issue.status != IssueStatus.CANCELLED
                }
                FeedDateFilter.TODAY -> parseIssueDueDate(issue.dueDate) == today
                FeedDateFilter.THIS_WEEK -> {
                    val due = parseIssueDueDate(issue.dueDate)
                    due != null && due >= today && due <= weekEnd
                }
            }
            val matchesQuery = query.isEmpty() ||
                matchesSearch(issue.title, query) ||
                matchesSearch(issue.code, query) ||
                matchesSearch(issue.description, query)
            matchesStatus && matchesType && matchesDate && matchesQuery
        }
        val displayed = if (filtered.size <= filter.visibleCount) {
            filtered
        } else {
            filtered.take(filter.visibleCount)
        }
        val statusOrder = listOf(
            IssueStatus.BACKLOG,
            IssueStatus.TODO,
            IssueStatus.IN_PROGRESS,
            IssueStatus.DONE,
            IssueStatus.CANCELLED
        )
        val grouped = statusOrder.mapNotNull { status ->
            val bucket = displayed.filter { it.status == status }
            if (bucket.isNotEmpty()) status to bucket else null
        }

        FeedUiState(
            activeWorkspace = data.activeWorkspace,
            workspaces = data.workspaces,
            projects = data.projects,
            displayedIssues = displayed,
            groupedIssues = grouped,
            collapsedStatuses = filter.collapsedStatuses,
            isCompactView = filter.isCompactView,
            totalFilteredCount = filtered.size,
            hasMore = filtered.size > filter.visibleCount,
            selectedProjectId = filter.selectedProjectId,
            selectedStatusFilter = filter.selectedStatusFilter,
            selectedDateFilter = filter.selectedDateFilter,
            selectedTypeFilter = filter.selectedTypeFilter,
            searchQuery = filter.searchQuery,
            isSearchExpanded = filter.isSearchExpanded,
            isLoadingIssues = data.isLoadingIssues,
            isSyncing = data.isSyncing,
            isOnline = data.isOnline,
            pendingOpsCount = data.pendingOpsCount,
            backlogCount = data.issues.count { it.status == IssueStatus.BACKLOG },
            todoCount = data.issues.count { it.status == IssueStatus.TODO },
            inProgressCount = data.issues.count { it.status == IssueStatus.IN_PROGRESS },
            doneCount = data.issues.count { it.status == IssueStatus.DONE }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FeedUiState()
    )

    init {
        viewModelScope.launch {
            repository.activeWorkspaceFlow
                .map { it?.id }
                .distinctUntilChanged()
                .collect {
                    filterState.update {
                        it.copy(selectedProjectId = null, visibleCount = FEED_PAGE_SIZE)
                    }
                    repository.loadProjectSegmentAsync(
                        projectId = null,
                        statusFilter = null,
                        searchQuery = null,
                        forceRefresh = false
                    )
                }
        }
    }

    fun switchWorkspace(workspaceId: String) {
        if (workspaceId == uiState.value.activeWorkspace?.id) return
        viewModelScope.launch {
            repository.switchWorkspace(workspaceId)
        }
    }

    fun selectProject(projectId: String?) {
        filterState.update {
            it.copy(selectedProjectId = projectId, visibleCount = FEED_PAGE_SIZE)
        }
        viewModelScope.launch {
            repository.loadProjectSegmentAsync(
                projectId = projectId,
                statusFilter = null,
                searchQuery = null,
                forceRefresh = false
            )
        }
    }

    fun selectStatusFilter(statusKey: String) {
        filterState.update {
            it.copy(selectedStatusFilter = statusKey, visibleCount = FEED_PAGE_SIZE)
        }
    }

    fun selectDateFilter(dateFilter: FeedDateFilter) {
        filterState.update {
            it.copy(selectedDateFilter = dateFilter, visibleCount = FEED_PAGE_SIZE)
        }
    }

    fun selectTypeFilter(type: IssueType?) {
        filterState.update {
            it.copy(selectedTypeFilter = type, visibleCount = FEED_PAGE_SIZE)
        }
    }

    private fun parseIssueDueDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank() || raw.length < 10) return null
        return runCatching { LocalDate.parse(raw.substring(0, 10)) }.getOrNull()
    }

    fun toggleKpiStatus(status: IssueStatus) {
        filterState.update { current ->
            val next = if (current.selectedStatusFilter == status.rawValue) "all" else status.rawValue
            current.copy(selectedStatusFilter = next, visibleCount = FEED_PAGE_SIZE)
        }
    }

    fun toggleSearchExpanded() {
        filterState.update { it.copy(isSearchExpanded = !it.isSearchExpanded) }
    }

    fun onSearchQueryChange(query: String) {
        filterState.update { it.copy(searchQuery = query, visibleCount = FEED_PAGE_SIZE) }
    }

    fun loadMore() {
        filterState.update { it.copy(visibleCount = it.visibleCount + FEED_PAGE_SIZE) }
    }

    fun toggleStatusGroupCollapse(status: IssueStatus) {
        filterState.update { current ->
            val next = if (status in current.collapsedStatuses) {
                current.collapsedStatuses - status
            } else {
                current.collapsedStatuses + status
            }
            current.copy(collapsedStatuses = next)
        }
    }

    fun toggleCompactView() {
        filterState.update { it.copy(isCompactView = !it.isCompactView) }
    }

    fun syncIssues() {
        val projectId = filterState.value.selectedProjectId
        viewModelScope.launch {
            if (projectId != null) {
                repository.loadProjectSegmentAsync(
                    projectId = projectId,
                    statusFilter = null,
                    searchQuery = null,
                    forceRefresh = true
                )
            } else {
                repository.refreshAll()
            }
            _snackbarMessages.emit("Issues actualizadas")
        }
    }
}

private data class SyncMeta(
    val isLoadingIssues: Boolean,
    val isSyncing: Boolean,
    val isOnline: Boolean,
    val pendingOpsCount: Int
)
