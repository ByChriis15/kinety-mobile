package com.apps.kinety_mobile.data.repository

import com.apps.kinety_mobile.data.model.AIAction
import com.apps.kinety_mobile.data.model.AgentChat
import com.apps.kinety_mobile.data.model.AuthMode
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.KinetyNotification
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.model.User
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.data.remote.ClerkAuthOutcome
import com.apps.kinety_mobile.data.remote.ClerkOAuthStart
import com.apps.kinety_mobile.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Single Source of Truth (SSOT) contract for the Kinety data layer.
 * Abstracts local storage (SQLite + DataStore) and remote APIs (Kinety Go backend + Clerk).
 */
interface KinetyRepository {

    // Reactive domain streams
    val issuesFlow: StateFlow<List<Issue>>
    val projectsFlow: StateFlow<List<Project>>
    val workspacesFlow: StateFlow<List<Workspace>>
    val activeWorkspaceFlow: StateFlow<Workspace?>
    val notificationsFlow: StateFlow<List<KinetyNotification>>
    val unreadCountFlow: StateFlow<Int>
    val agentChatsFlow: StateFlow<List<AgentChat>>
    val activeChatIdFlow: StateFlow<String?>
    val aiActionsFlow: StateFlow<List<AIAction>>
    val agentBusyFlow: StateFlow<Boolean>
    val isSyncingFlow: StateFlow<Boolean>
    val isLoadingIssuesFlow: StateFlow<Boolean>

    // Session & preferences streams
    val themeModeFlow: Flow<AppThemeMode>
    val isLoggedInFlow: Flow<Boolean>
    val rememberMeFlow: Flow<Boolean>
    val authModeFlow: Flow<AuthMode>
    val userNameFlow: Flow<String>
    val userEmailFlow: Flow<String>
    val userIdFlow: Flow<String>

    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setLastProjectId(projectId: String?)

    // Connection & Auth
    suspend fun checkServerHealth(): Result<String>
    suspend fun startClerkOAuth(strategy: String): Result<ClerkOAuthStart>
    suspend fun completeClerkOAuth(
        signInId: String,
        clientToken: String,
        rotatingTokenNonce: String?,
        rememberMe: Boolean
    ): Result<User>
    suspend fun loginWithClerk(
        email: String,
        password: String,
        rememberMe: Boolean
    ): Result<ClerkAuthOutcome>
    suspend fun signUpWithClerk(
        fullName: String,
        username: String,
        email: String,
        password: String,
        rememberMe: Boolean
    ): Result<ClerkAuthOutcome>
    suspend fun verifyClerkCode(
        attemptId: String,
        code: String,
        clientToken: String,
        isSignUp: Boolean,
        rememberMe: Boolean
    ): Result<User>
    suspend fun loginWithPat(patToken: String, rememberMe: Boolean): Result<User>
    suspend fun loginLocal(email: String, pass: String, rememberMe: Boolean): Result<User>
    suspend fun registerLocal(name: String, email: String, pass: String): Result<User>
    suspend fun logout()

    // Sync, Workspaces, Projects, Issues, Modules & Members
    suspend fun refreshAll()
    suspend fun switchWorkspace(workspaceId: String)
    suspend fun loadProjectSegmentAsync(
        projectId: String?,
        statusFilter: String? = null,
        searchQuery: String? = null,
        forceRefresh: Boolean = false
    )
    suspend fun refreshProjects()
    suspend fun refreshIssues(
        statusFilter: String? = null,
        projectIdFilter: String? = null,
        searchQuery: String? = null
    )
    suspend fun getIssuesForProject(projectId: String): List<Issue>
    suspend fun getIssueById(id: String): Issue?
    suspend fun createIssue(issue: Issue): Boolean
    suspend fun updateIssue(issue: Issue): Boolean
    suspend fun updateIssueStatus(issueId: String, newStatus: IssueStatus): Boolean
    suspend fun deleteIssue(id: String): Boolean

    suspend fun getProjectById(id: String): Project?
    suspend fun createProject(project: Project): Boolean
    suspend fun updateProject(project: Project): Boolean
    suspend fun deleteProject(id: String): Boolean

    suspend fun getMembersForProject(projectId: String, forceRefresh: Boolean = false): List<User>
    suspend fun getModulesForProject(projectId: String): List<ProjectModule>
    suspend fun getAllModules(): List<ProjectModule>
    suspend fun createModule(module: ProjectModule): Boolean
    suspend fun updateModule(module: ProjectModule): Boolean
    suspend fun deleteModule(id: String): Boolean

    suspend fun getNextIssueCode(projectId: String): String
    suspend fun resetSeedData()

    // Notifications (Inbox)
    suspend fun refreshNotifications()
    suspend fun markNotificationRead(id: String)
    suspend fun markAllNotificationsRead()
    suspend fun archiveNotification(id: String, archived: Boolean)

    // Carion AI Agent
    suspend fun refreshAgentChats(workspaceId: String? = null)
    suspend fun selectAgentChat(chatId: String)
    suspend fun startNewAgentChat()
    suspend fun sendCarionPrompt(prompt: String): Result<AIAction>
    suspend fun confirmCarionAction(actionId: String): Result<AIAction>
    suspend fun cancelCarionAction(actionId: String): Result<AIAction>
}
