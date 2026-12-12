package com.apps.kinety_mobile.ui.screens.projects

import com.apps.kinety_mobile.platform.nowMillis
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.flow.MutableSharedFlow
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
    val totalIssues: Int = 0,
    val totalDone: Int = 0,
    val overallProgress: Float = 0f
)

class ProjectsViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val _snackbarMessages = MutableSharedFlow<String>()
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val uiState: StateFlow<ProjectsUiState> = combine(
        repository.projectsFlow,
        repository.activeWorkspaceFlow
    ) { projects, activeWorkspace ->
        val totalIssues = projects.sumOf { it.issueCount }
        val totalDone = projects.sumOf { it.doneCount }
        val progress = if (totalIssues > 0) totalDone.toFloat() / totalIssues.toFloat() else 0f
        ProjectsUiState(
            projects = projects,
            activeWorkspace = activeWorkspace,
            totalIssues = totalIssues,
            totalDone = totalDone,
            overallProgress = progress
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProjectsUiState()
    )

    init {
        viewModelScope.launch {
            repository.refreshProjects()
        }
    }

    fun syncProjects() {
        viewModelScope.launch {
            repository.refreshAll()
            _snackbarMessages.emit("Proyectos sincronizados")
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
            repository.createProject(newProj)
            _snackbarMessages.emit("Proyecto creado con éxito")
        }
    }
}
