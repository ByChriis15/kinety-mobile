package com.apps.kinety_mobile.ui.screens.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.data.repository.KinetyRepository
import com.apps.kinety_mobile.platform.nowMillis
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProjectsUiState(
    val projects: List<Project> = emptyList(),
    val activeWorkspace: Workspace? = null,
    val workspaces: List<Workspace> = emptyList(),
    val totalIssues: Int = 0,
    val totalDone: Int = 0,
    val overallProgress: Float = 0f,
    /** true hasta leer lo guardado; las tarjetas de carga solo salen si aún no hay nada que mostrar. */
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val lastUpdatedMillis: Long? = null,
    val error: String? = null
)

class ProjectsViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val loadedFlow = MutableStateFlow(false)
    private val refreshingFlow = MutableStateFlow(false)
    private val lastUpdatedFlow = MutableStateFlow<Long?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    private val meta = combine(
        loadedFlow, refreshingFlow, lastUpdatedFlow, errorFlow, repository.isOnlineFlow
    ) { loaded, refreshing, updated, error, online -> Meta(loaded, refreshing, updated, error, online) }

    val uiState: StateFlow<ProjectsUiState> = combine(
        repository.projectsFlow,
        repository.activeWorkspaceFlow,
        repository.workspacesFlow,
        meta,
        repository.isSyncingFlow
    ) { projects, activeWorkspace, workspaces, m, syncing ->
        val totalIssues = projects.sumOf { it.issueCount }
        val totalDone = projects.sumOf { it.doneCount }
        val progress = if (totalIssues > 0) totalDone.toFloat() / totalIssues.toFloat() else 0f
        ProjectsUiState(
            projects = projects,
            activeWorkspace = activeWorkspace,
            workspaces = workspaces,
            totalIssues = totalIssues,
            totalDone = totalDone,
            overallProgress = progress,
            isLoading = !m.loaded,
            isRefreshing = m.refreshing || syncing,
            isOffline = !m.online,
            lastUpdatedMillis = m.updated,
            error = m.error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProjectsUiState()
    )

    init {
        viewModelScope.launch {
            // Primero lo guardado en el teléfono (instantáneo), después la red en segundo plano.
            repository.refreshProjects()
            loadedFlow.value = true
            sync(announce = false)
        }
    }

    fun syncProjects() {
        viewModelScope.launch { sync(announce = true) }
    }

    fun switchWorkspace(workspaceId: String) {
        viewModelScope.launch {
            repository.switchWorkspace(workspaceId)
        }
    }

    private suspend fun sync(announce: Boolean) {
        refreshingFlow.value = true
        try {
            repository.refreshAll()
            errorFlow.value = null
            if (repository.isOnlineFlow.value) {
                lastUpdatedFlow.value = nowMillis()
                if (announce) _snackbarMessages.emit("Proyectos actualizados")
            } else if (announce) {
                _snackbarMessages.emit("Sin conexión. Te mostramos lo último guardado.")
            }
        } catch (e: Exception) {
            errorFlow.value = e.message ?: "No se pudieron actualizar los proyectos"
            if (announce) _snackbarMessages.emit("No se pudieron actualizar los proyectos")
        } finally {
            refreshingFlow.value = false
        }
    }

    fun createProject(name: String, key: String, description: String) {
        viewModelScope.launch {
            val newProj = Project(
                id = "proj-" + nowMillis(),
                name = name,
                key = key,
                description = description
            )
            val ok = repository.createProject(newProj)
            _snackbarMessages.emit(if (ok) "Proyecto creado" else "No se pudo crear el proyecto")
        }
    }

    private class Meta(
        val loaded: Boolean,
        val refreshing: Boolean,
        val updated: Long?,
        val error: String?,
        val online: Boolean
    )
}
