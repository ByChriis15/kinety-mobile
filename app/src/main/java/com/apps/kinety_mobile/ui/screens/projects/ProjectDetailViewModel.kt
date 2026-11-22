package com.apps.kinety_mobile.ui.screens.projects

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProjectDetailUiState(
    val projectId: String = "",
    val project: Project? = null,
    val modules: List<ProjectModule> = emptyList(),
    val issues: List<Issue> = emptyList(),
    val isLoading: Boolean = true,
    val selectedTab: Int = 0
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

    init {
        if (projectId.isNotBlank()) {
            reload()
            viewModelScope.launch {
                repository.setLastProjectId(projectId)
            }
        } else {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun reload() {
        viewModelScope.launch {
            val project = repository.getProjectById(projectId)
            val modules = repository.getModulesForProject(projectId)
            val issues = repository.getIssuesForProject(projectId)
            _uiState.update {
                it.copy(
                    project = project,
                    modules = modules,
                    issues = issues,
                    isLoading = false
                )
            }
        }
    }

    fun selectTab(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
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
}
