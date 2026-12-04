package com.apps.kinety_mobile.data.repository

import com.apps.kinety_mobile.data.local.KinetyDatabaseHelper
import com.apps.kinety_mobile.data.local.UserSessionManager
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
import com.apps.kinety_mobile.data.remote.ClerkAuthClient
import com.apps.kinety_mobile.data.remote.ClerkAuthOutcome
import com.apps.kinety_mobile.data.remote.ClerkOAuthStart
import com.apps.kinety_mobile.data.remote.KinetyApiClient
import com.apps.kinety_mobile.ui.theme.AppThemeMode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Default implementation of [KinetyRepository].
 * Coordinates local SQLite cache, DataStore session preferences, and remote REST/Clerk APIs,
 * delegating all I/O work explicitly to [ioDispatcher] (Dispatchers.IO).
 */
class DefaultKinetyRepository(
    private val dbHelper: KinetyDatabaseHelper,
    private val sessionManager: UserSessionManager,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : KinetyRepository {

    private val _issuesFlow = MutableStateFlow<List<Issue>>(emptyList())
    override val issuesFlow: StateFlow<List<Issue>> = _issuesFlow.asStateFlow()

    private val _projectsFlow = MutableStateFlow<List<Project>>(emptyList())
    override val projectsFlow: StateFlow<List<Project>> = _projectsFlow.asStateFlow()

    private val _workspacesFlow = MutableStateFlow<List<Workspace>>(emptyList())
    override val workspacesFlow: StateFlow<List<Workspace>> = _workspacesFlow.asStateFlow()

    private val _activeWorkspaceFlow = MutableStateFlow<Workspace?>(null)
    override val activeWorkspaceFlow: StateFlow<Workspace?> = _activeWorkspaceFlow.asStateFlow()

    private val _notificationsFlow = MutableStateFlow<List<KinetyNotification>>(emptyList())
    override val notificationsFlow: StateFlow<List<KinetyNotification>> = _notificationsFlow.asStateFlow()

    private val _unreadCountFlow = MutableStateFlow(0)
    override val unreadCountFlow: StateFlow<Int> = _unreadCountFlow.asStateFlow()

    private val _agentChatsFlow = MutableStateFlow<List<AgentChat>>(emptyList())
    override val agentChatsFlow: StateFlow<List<AgentChat>> = _agentChatsFlow.asStateFlow()

    private val _activeChatIdFlow = MutableStateFlow<String?>(null)
    override val activeChatIdFlow: StateFlow<String?> = _activeChatIdFlow.asStateFlow()

    private val _aiActionsFlow = MutableStateFlow<List<AIAction>>(emptyList())
    override val aiActionsFlow: StateFlow<List<AIAction>> = _aiActionsFlow.asStateFlow()

    private val _agentBusyFlow = MutableStateFlow(false)
    override val agentBusyFlow: StateFlow<Boolean> = _agentBusyFlow.asStateFlow()

    private val _isSyncingFlow = MutableStateFlow(false)
    override val isSyncingFlow: StateFlow<Boolean> = _isSyncingFlow.asStateFlow()

    private val _isLoadingIssuesFlow = MutableStateFlow(false)
    override val isLoadingIssuesFlow: StateFlow<Boolean> = _isLoadingIssuesFlow.asStateFlow()

    // Session & preferences streams exposed through SSOT
    override val themeModeFlow: Flow<AppThemeMode> = sessionManager.themeModeFlow
    override val isLoggedInFlow: Flow<Boolean> = sessionManager.isLoggedInFlow
    override val rememberMeFlow: Flow<Boolean> = sessionManager.rememberMeFlow
    override val authModeFlow: Flow<AuthMode> = sessionManager.authModeFlow
    override val userNameFlow: Flow<String> = sessionManager.userNameFlow
    override val userEmailFlow: Flow<String> = sessionManager.userEmailFlow
    override val userIdFlow: Flow<String> = sessionManager.userIdFlow

    override suspend fun setThemeMode(mode: AppThemeMode) = withContext(ioDispatcher) {
        sessionManager.setThemeMode(mode)
    }

    override suspend fun setLastProjectId(projectId: String?) = withContext(ioDispatcher) {
        sessionManager.setLastProjectId(projectId)
    }

    private val projectLastFetchedMs = ConcurrentHashMap<String, Long>()
    private val projectMembersCache = ConcurrentHashMap<String, List<User>>()
    private val projectCacheTtlMs = 45_000L

    private var cachedClerkJwt: String? = null
    private var cachedClerkJwtTimeMs: Long = 0L

    private var currentStatusFilter: String? = null
    private var currentProjectFilter: String? = null
    private var currentSearchQuery: String? = null

    private val baseUrl: String
        get() = sessionManager.backendUrl

    private val clerkPublishableKey: String
        get() = sessionManager.clerkPublishableKey

    private suspend fun isRemoteMode(): Boolean {
        val mode = sessionManager.authModeFlow.first()
        return mode != AuthMode.LOCAL && sessionManager.isServerConfigured
    }

    private suspend fun getActiveBearerToken(): String? {
        val mode = sessionManager.authModeFlow.first()
        return when (mode) {
            AuthMode.LOCAL -> null
            AuthMode.PAT -> sessionManager.apiTokenFlow.first().takeIf { it.isNotBlank() }
            AuthMode.CLERK -> {
                val now = System.currentTimeMillis()
                if (!cachedClerkJwt.isNullOrBlank() && (now - cachedClerkJwtTimeMs) < 40_000L) {
                    return cachedClerkJwt
                }
                val sessionId = sessionManager.clerkSessionIdFlow.first()
                val clientToken = sessionManager.clerkClientTokenFlow.first()
                if (clerkPublishableKey.isBlank() || sessionId.isBlank() || clientToken.isBlank()) return null
                val refreshed = ClerkAuthClient.refreshSessionJwt(clerkPublishableKey, sessionId, clientToken)
                refreshed.getOrNull()?.also {
                    cachedClerkJwt = it
                    cachedClerkJwtTimeMs = System.currentTimeMillis()
                }
            }
        }
    }

    // ==========================================
    // CONNECTION & AUTH (CLERK, PAT, LOCAL)
    // ==========================================
    override suspend fun checkServerHealth(): Result<String> = withContext(ioDispatcher) {
        if (!sessionManager.isServerConfigured) {
            return@withContext Result.failure(Exception("KINETY_API_URL no está configurado en .env"))
        }
        KinetyApiClient.checkHealth(baseUrl)
    }

    override suspend fun startClerkOAuth(strategy: String): Result<ClerkOAuthStart> = withContext(ioDispatcher) {
        if (!sessionManager.isClerkConfigured) {
            return@withContext Result.failure(
                Exception("Faltan KINETY_API_URL y/o CLERK_PUBLISHABLE_KEY en el archivo .env")
            )
        }
        ClerkAuthClient.startOAuth(clerkPublishableKey, strategy)
    }

    override suspend fun completeClerkOAuth(
        signInId: String,
        clientToken: String,
        rotatingTokenNonce: String?,
        rememberMe: Boolean
    ): Result<User> = withContext(ioDispatcher) {
        val result = ClerkAuthClient.completeOAuthCallback(clerkPublishableKey, signInId, clientToken, rotatingTokenNonce)
        result.fold(
            onSuccess = { complete -> completeClerkLogin(complete, rememberMe) },
            onFailure = { Result.failure(it) }
        )
    }

    override suspend fun loginWithClerk(
        email: String,
        password: String,
        rememberMe: Boolean
    ): Result<ClerkAuthOutcome> = withContext(ioDispatcher) {
        if (!sessionManager.isClerkConfigured) {
            return@withContext Result.failure(
                Exception("Faltan KINETY_API_URL y/o CLERK_PUBLISHABLE_KEY en el archivo .env")
            )
        }
        val outcomeResult = ClerkAuthClient.signInWithPassword(clerkPublishableKey, email, password)
        outcomeResult.fold(
            onSuccess = { outcome ->
                if (outcome is ClerkAuthOutcome.Complete) {
                    completeClerkLogin(outcome, rememberMe).map { outcome }
                } else {
                    Result.success(outcome)
                }
            },
            onFailure = { Result.failure(it) }
        )
    }

    override suspend fun signUpWithClerk(
        fullName: String,
        username: String,
        email: String,
        password: String,
        rememberMe: Boolean
    ): Result<ClerkAuthOutcome> = withContext(ioDispatcher) {
        if (!sessionManager.isClerkConfigured) {
            return@withContext Result.failure(
                Exception("Faltan KINETY_API_URL y/o CLERK_PUBLISHABLE_KEY en el archivo .env")
            )
        }
        val outcomeResult = ClerkAuthClient.signUp(clerkPublishableKey, fullName, username, email, password)
        outcomeResult.fold(
            onSuccess = { outcome ->
                if (outcome is ClerkAuthOutcome.Complete) {
                    completeClerkLogin(outcome, rememberMe).map { outcome }
                } else {
                    Result.success(outcome)
                }
            },
            onFailure = { Result.failure(it) }
        )
    }

    override suspend fun verifyClerkCode(
        attemptId: String,
        code: String,
        clientToken: String,
        isSignUp: Boolean,
        rememberMe: Boolean
    ): Result<User> = withContext(ioDispatcher) {
        val outcomeResult = if (isSignUp) {
            ClerkAuthClient.verifySignUpEmailCode(clerkPublishableKey, attemptId, code, clientToken)
        } else {
            ClerkAuthClient.verifySignInEmailCode(clerkPublishableKey, attemptId, code, clientToken)
        }
        outcomeResult.fold(
            onSuccess = { outcome ->
                if (outcome is ClerkAuthOutcome.Complete) {
                    completeClerkLogin(outcome, rememberMe)
                } else {
                    Result.failure(Exception("Verificación incompleta"))
                }
            },
            onFailure = { Result.failure(it) }
        )
    }

    private suspend fun completeClerkLogin(
        complete: ClerkAuthOutcome.Complete,
        rememberMe: Boolean
    ): Result<User> {
        cachedClerkJwt = complete.jwt
        cachedClerkJwtTimeMs = System.currentTimeMillis()
        sessionManager.saveClerkSession(complete.sessionId, complete.clientToken)

        val meResult = KinetyApiClient.getMe(baseUrl, complete.jwt)
        return meResult.fold(
            onSuccess = { user ->
                sessionManager.saveSession(user.id, user.name, user.email, rememberMe, AuthMode.CLERK)
                Result.success(user)
            },
            onFailure = { err ->
                Result.failure(Exception("Sesión Clerk OK, pero falló /api/me: ${err.message}"))
            }
        )
    }

    override suspend fun loginWithPat(
        patToken: String,
        rememberMe: Boolean
    ): Result<User> = withContext(ioDispatcher) {
        if (!sessionManager.isServerConfigured) {
            return@withContext Result.failure(
                Exception("Falta KINETY_API_URL en el archivo .env")
            )
        }
        val cleanToken = patToken.trim()
        if (!cleanToken.startsWith("kin_")) {
            return@withContext Result.failure(Exception("El token PAT debe iniciar con kin_"))
        }
        sessionManager.savePatToken(cleanToken)
        val meResult = KinetyApiClient.getMe(baseUrl, cleanToken)
        meResult.fold(
            onSuccess = { user ->
                sessionManager.saveSession(user.id, user.name, user.email, rememberMe, AuthMode.PAT)
                refreshAll()
                Result.success(user)
            },
            onFailure = { Result.failure(it) }
        )
    }

    override suspend fun loginLocal(email: String, pass: String, rememberMe: Boolean): Result<User> = withContext(ioDispatcher) {
        val user = dbHelper.loginUser(email, pass)
        if (user != null) {
            sessionManager.saveSession(user.id, user.name, user.email, rememberMe, AuthMode.LOCAL)
            refreshAll()
            Result.success(user)
        } else {
            Result.failure(Exception("Credenciales locales incorrectas"))
        }
    }

    override suspend fun registerLocal(name: String, email: String, pass: String): Result<User> = withContext(ioDispatcher) {
        val result = dbHelper.registerUser(name, email, pass)
        if (result.isSuccess) {
            val user = result.getOrThrow()
            sessionManager.saveSession(user.id, user.name, user.email, true, AuthMode.LOCAL)
            refreshAll()
        }
        result
    }

    override suspend fun logout() = withContext(ioDispatcher) {
        val mode = sessionManager.authModeFlow.first()
        if (mode == AuthMode.CLERK) {
            ClerkAuthClient.signOut(
                clerkPublishableKey,
                sessionManager.clerkSessionIdFlow.first(),
                sessionManager.clerkClientTokenFlow.first()
            )
        }
        cachedClerkJwt = null
        cachedClerkJwtTimeMs = 0L
        projectLastFetchedMs.clear()
        projectMembersCache.clear()
        dbHelper.clearWorkspaceData()
        _projectsFlow.value = emptyList()
        _issuesFlow.value = emptyList()
        _workspacesFlow.value = emptyList()
        _activeWorkspaceFlow.value = null
        _notificationsFlow.value = emptyList()
        _unreadCountFlow.value = 0
        _agentChatsFlow.value = emptyList()
        _aiActionsFlow.value = emptyList()
        _activeChatIdFlow.value = null
        sessionManager.clearSession()
    }

    // ==========================================
    // SYNC, WORKSPACES, PROJECTS, ISSUES
    // ==========================================
    override suspend fun refreshAll() = withContext(ioDispatcher) {
        _isSyncingFlow.value = true
        try {
            if (isRemoteMode()) {
                val token = getActiveBearerToken()
                if (!token.isNullOrBlank()) {
                    val workspaces = KinetyApiClient.listWorkspaces(baseUrl, token).getOrDefault(emptyList())
                    _workspacesFlow.value = workspaces
                    val savedWsId = sessionManager.activeWorkspaceIdFlow.first()
                    val activeWs = workspaces.firstOrNull { it.id == savedWsId } ?: workspaces.firstOrNull()
                    _activeWorkspaceFlow.value = activeWs
                    if (activeWs != null && activeWs.id != savedWsId) {
                        sessionManager.setActiveWorkspaceId(activeWs.id)
                    }

                    val remoteProjects = KinetyApiClient.listProjects(baseUrl, token, activeWs?.id).getOrNull()
                    if (remoteProjects != null) {
                        val projectIds = remoteProjects.map { it.id }.toSet()
                        dbHelper.replaceProjectsForWorkspace(remoteProjects)
                        refreshProjects()

                        coroutineScope {
                            val myIssuesDeferred = async {
                                KinetyApiClient.listMyIssues(baseUrl, token, activeWs?.id)
                                    .getOrDefault(emptyList())
                                    .filter { it.projectId in projectIds }
                            }
                            val notifsDeferred = async { refreshNotifications() }

                            val personalIssues = myIssuesDeferred.await()
                            dbHelper.upsertIssues(personalIssues)
                            notifsDeferred.await()
                        }

                        val selectedProj = currentProjectFilter
                        if (!selectedProj.isNullOrBlank() && selectedProj in projectIds) {
                            fetchProjectIssuesInternal(baseUrl, token, selectedProj)
                        }
                    }

                    if (activeWs != null) {
                        refreshAgentChats(activeWs.id)
                    }
                }
            } else {
                val localWs = Workspace(id = "ws-local", name = "Kinety Local", slug = "local", plan = "offline")
                _workspacesFlow.value = listOf(localWs)
                _activeWorkspaceFlow.value = localWs
            }

            refreshProjects()
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
        } finally {
            _isSyncingFlow.value = false
        }
    }

    override suspend fun switchWorkspace(workspaceId: String) = withContext(ioDispatcher) {
        val target = _workspacesFlow.value.firstOrNull { it.id == workspaceId } ?: return@withContext
        _activeWorkspaceFlow.value = target
        sessionManager.setActiveWorkspaceId(target.id)
        projectLastFetchedMs.clear()
        projectMembersCache.clear()
        currentProjectFilter = null
        dbHelper.clearWorkspaceData()
        _projectsFlow.value = emptyList()
        _issuesFlow.value = emptyList()
        _activeChatIdFlow.value = null
        _aiActionsFlow.value = emptyList()
        refreshAll()
    }

    override suspend fun loadProjectSegmentAsync(
        projectId: String?,
        statusFilter: String?,
        searchQuery: String?,
        forceRefresh: Boolean
    ) = withContext(ioDispatcher) {
        currentProjectFilter = projectId
        currentStatusFilter = statusFilter
        currentSearchQuery = searchQuery

        // 1. Instant local cache emission
        _issuesFlow.value = dbHelper.getIssues(statusFilter, projectId, searchQuery)

        if (!isRemoteMode()) return@withContext
        val token = getActiveBearerToken() ?: return@withContext

        if (projectId == null) {
            if (forceRefresh) {
                _isLoadingIssuesFlow.value = true
                try {
                    val wsId = _activeWorkspaceFlow.value?.id
                    val validProjectIds = _projectsFlow.value.map { it.id }.toSet()
                    val personal = KinetyApiClient.listMyIssues(baseUrl, token, wsId)
                        .getOrDefault(emptyList())
                        .filter { it.projectId in validProjectIds }
                    dbHelper.upsertIssues(personal)
                    refreshProjects()
                    _issuesFlow.value = dbHelper.getIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
                } finally {
                    _isLoadingIssuesFlow.value = false
                }
            }
            return@withContext
        }

        // 2. Check TTL before hitting network for this project segment
        val lastFetched = projectLastFetchedMs[projectId] ?: 0L
        val isStale = (System.currentTimeMillis() - lastFetched) > projectCacheTtlMs
        if (!forceRefresh && !isStale) return@withContext

        _isLoadingIssuesFlow.value = true
        try {
            fetchProjectIssuesInternal(baseUrl, token, projectId)
            refreshProjects()
            if (currentProjectFilter == projectId) {
                _issuesFlow.value = dbHelper.getIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
            }
        } finally {
            _isLoadingIssuesFlow.value = false
        }
    }

    private suspend fun fetchProjectIssuesInternal(baseUrl: String, token: String, projectId: String) {
        val remote = KinetyApiClient.listProjectIssues(baseUrl, token, projectId).getOrNull()
        if (remote != null) {
            dbHelper.replaceIssuesForProject(projectId, remote)
            projectLastFetchedMs[projectId] = System.currentTimeMillis()
        }
    }

    override suspend fun refreshProjects() = withContext(ioDispatcher) {
        _projectsFlow.value = dbHelper.getProjects()
    }

    override suspend fun refreshIssues(
        statusFilter: String?,
        projectIdFilter: String?,
        searchQuery: String?
    ) = withContext(ioDispatcher) {
        currentStatusFilter = statusFilter
        currentProjectFilter = projectIdFilter
        currentSearchQuery = searchQuery
        _issuesFlow.value = dbHelper.getIssues(statusFilter, projectIdFilter, searchQuery)
    }

    override suspend fun getIssuesForProject(projectId: String): List<Issue> = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                val remote = KinetyApiClient.listProjectIssues(baseUrl, token, projectId).getOrNull()
                if (remote != null) {
                    remote.forEach { iss ->
                        if (dbHelper.getIssueById(iss.id) == null) dbHelper.insertIssue(iss)
                        else dbHelper.updateIssue(iss)
                    }
                    refreshProjects()
                    return@withContext dbHelper.getIssues(null, projectId, null)
                }
            }
        }
        dbHelper.getIssues(null, projectId, null)
    }

    override suspend fun getIssueById(id: String): Issue? = withContext(ioDispatcher) {
        dbHelper.getIssueById(id)
    }

    override suspend fun createIssue(issue: Issue): Boolean = withContext(ioDispatcher) {
        val toSave = if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                KinetyApiClient.createIssue(baseUrl, token, issue).getOrDefault(issue)
            } else issue
        } else issue

        val success = dbHelper.insertIssue(toSave)
        if (success) {
            refreshProjects()
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
        }
        success
    }

    override suspend fun updateIssue(issue: Issue): Boolean = withContext(ioDispatcher) {
        val toSave = if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                KinetyApiClient.updateIssue(baseUrl, token, issue).getOrNull()?.let { remote ->
                    remote.copy(
                        projectName = remote.projectName.ifBlank { issue.projectName },
                        projectKey = remote.projectKey.ifBlank { issue.projectKey }
                    )
                } ?: issue
            } else issue
        } else issue
        val success = dbHelper.updateIssue(toSave)
        if (success) {
            refreshProjects()
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
        }
        success
    }

    override suspend fun updateIssueStatus(issueId: String, newStatus: IssueStatus): Boolean = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                KinetyApiClient.updateIssueStatus(baseUrl, token, issueId, newStatus)
            }
        }
        val success = dbHelper.updateIssueStatus(issueId, newStatus)
        if (success) {
            refreshProjects()
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
        }
        success
    }

    override suspend fun deleteIssue(id: String): Boolean = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                KinetyApiClient.deleteIssue(baseUrl, token, id)
            }
        }
        val success = dbHelper.deleteIssue(id)
        if (success) {
            refreshProjects()
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
        }
        success
    }

    override suspend fun getProjectById(id: String): Project? = withContext(ioDispatcher) {
        dbHelper.getProjectById(id)
    }

    override suspend fun createProject(project: Project): Boolean = withContext(ioDispatcher) {
        val toSave = if (isRemoteMode()) {
            val token = getActiveBearerToken()
            val wsId = _activeWorkspaceFlow.value?.id
            if (!token.isNullOrBlank()) {
                KinetyApiClient.createProject(baseUrl, token, wsId, project).getOrDefault(project)
            } else project
        } else project

        val success = dbHelper.insertProject(toSave)
        if (success) refreshProjects()
        success
    }

    override suspend fun updateProject(project: Project): Boolean = withContext(ioDispatcher) {
        val toSave = if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                KinetyApiClient.updateProject(baseUrl, token, project).getOrDefault(project)
            } else project
        } else project
        val success = dbHelper.updateProject(toSave)
        if (success) refreshProjects()
        success
    }

    override suspend fun deleteProject(id: String): Boolean = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                KinetyApiClient.deleteProject(baseUrl, token, id)
            }
        }
        val success = dbHelper.deleteProject(id)
        if (success) refreshAll()
        success
    }

    override suspend fun getMembersForProject(projectId: String, forceRefresh: Boolean): List<User> = withContext(ioDispatcher) {
        if (!forceRefresh) {
            projectMembersCache[projectId]?.let { return@withContext it }
        }
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                val remote = KinetyApiClient.listProjectMembers(baseUrl, token, projectId).getOrNull()
                if (remote != null) {
                    projectMembersCache[projectId] = remote
                    return@withContext remote
                }
            }
        }
        emptyList()
    }

    override suspend fun getModulesForProject(projectId: String): List<ProjectModule> = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                val remote = KinetyApiClient.listProjectModules(baseUrl, token, projectId).getOrNull()
                if (remote != null) {
                    dbHelper.replaceModulesForProject(projectId, remote)
                    return@withContext remote
                }
            }
        }
        dbHelper.getModulesByProject(projectId)
    }

    override suspend fun getAllModules(): List<ProjectModule> = withContext(ioDispatcher) {
        dbHelper.getAllModules()
    }

    override suspend fun createModule(module: ProjectModule): Boolean = withContext(ioDispatcher) {
        val toSave = if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                KinetyApiClient.createProjectModule(baseUrl, token, module).getOrDefault(module)
            } else module
        } else module
        dbHelper.insertModule(toSave)
    }

    override suspend fun updateModule(module: ProjectModule): Boolean = withContext(ioDispatcher) {
        val toSave = if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                KinetyApiClient.updateProjectModule(baseUrl, token, module).getOrDefault(module)
            } else module
        } else module
        dbHelper.updateModule(toSave)
    }

    override suspend fun deleteModule(id: String): Boolean = withContext(ioDispatcher) {
        val existing = dbHelper.getModuleById(id)
        if (isRemoteMode() && existing != null) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                KinetyApiClient.deleteProjectModule(baseUrl, token, existing.projectId, id)
            }
        }
        val success = dbHelper.deleteModule(id)
        if (success) refreshAll()
        success
    }

    override suspend fun getNextIssueCode(projectId: String): String = withContext(ioDispatcher) {
        dbHelper.getNextIssueCode(projectId)
    }

    override suspend fun resetSeedData() = withContext(ioDispatcher) {
        dbHelper.resetToSeedData()
        refreshAll()
    }

    // ==========================================
    // NOTIFICATIONS (INBOX)
    // ==========================================
    override suspend fun refreshNotifications() = withContext(ioDispatcher) {
        if (!isRemoteMode()) {
            _notificationsFlow.value = emptyList()
            _unreadCountFlow.value = 0
            return@withContext
        }
        val token = getActiveBearerToken() ?: return@withContext
        val list = KinetyApiClient.listNotifications(baseUrl, token).getOrDefault(emptyList())
        _notificationsFlow.value = list
        _unreadCountFlow.value = list.count { !it.read && !it.archived }
    }

    override suspend fun markNotificationRead(id: String) = withContext(ioDispatcher) {
        _notificationsFlow.value = _notificationsFlow.value.map {
            if (it.id == id) it.copy(read = true) else it
        }
        _unreadCountFlow.value = _notificationsFlow.value.count { !it.read && !it.archived }
        if (isRemoteMode()) {
            val token = getActiveBearerToken() ?: return@withContext
            KinetyApiClient.markNotificationRead(baseUrl, token, id)
        }
    }

    override suspend fun markAllNotificationsRead() = withContext(ioDispatcher) {
        _notificationsFlow.value = _notificationsFlow.value.map { it.copy(read = true) }
        _unreadCountFlow.value = 0
        if (isRemoteMode()) {
            val token = getActiveBearerToken() ?: return@withContext
            KinetyApiClient.markAllNotificationsRead(baseUrl, token)
        }
    }

    override suspend fun archiveNotification(id: String, archived: Boolean) = withContext(ioDispatcher) {
        _notificationsFlow.value = _notificationsFlow.value.map {
            if (it.id == id) it.copy(archived = archived) else it
        }
        _unreadCountFlow.value = _notificationsFlow.value.count { !it.read && !it.archived }
        if (isRemoteMode()) {
            val token = getActiveBearerToken() ?: return@withContext
            KinetyApiClient.archiveNotification(baseUrl, token, id, archived)
        }
    }

    // ==========================================
    // CARION AI AGENT
    // ==========================================
    override suspend fun refreshAgentChats(workspaceId: String?) = withContext(ioDispatcher) {
        val targetWsId = workspaceId ?: _activeWorkspaceFlow.value?.id
        if (!isRemoteMode() || targetWsId.isNullOrBlank()) return@withContext
        val token = getActiveBearerToken() ?: return@withContext
        val chats = KinetyApiClient.listAgentChats(baseUrl, token, targetWsId).getOrDefault(emptyList())
        _agentChatsFlow.value = chats
        if (_activeChatIdFlow.value == null && chats.isNotEmpty()) {
            selectAgentChat(chats.first().id)
        }
    }

    override suspend fun selectAgentChat(chatId: String) = withContext(ioDispatcher) {
        _activeChatIdFlow.value = chatId
        if (!isRemoteMode()) return@withContext
        val token = getActiveBearerToken() ?: return@withContext
        val actions = KinetyApiClient.listChatActions(baseUrl, token, chatId).getOrDefault(emptyList())
        _aiActionsFlow.value = actions
    }

    override suspend fun startNewAgentChat() = withContext(ioDispatcher) {
        _activeChatIdFlow.value = null
        _aiActionsFlow.value = emptyList()
    }

    override suspend fun sendCarionPrompt(prompt: String): Result<AIAction> = withContext(ioDispatcher) {
        if (!isRemoteMode()) {
            return@withContext Result.failure(
                Exception("Carion AI requiere iniciar sesión con tu cuenta de Kinety (Clerk o PAT).")
            )
        }
        val token = getActiveBearerToken()
            ?: return@withContext Result.failure(Exception("Sesión expirada. Vuelve a iniciar sesión."))
        val wsId = _activeWorkspaceFlow.value?.id
            ?: return@withContext Result.failure(Exception("No hay un workspace activo seleccionado."))

        _agentBusyFlow.value = true
        try {
            var chatId = _activeChatIdFlow.value
            if (chatId.isNullOrBlank()) {
                val created = KinetyApiClient.createAgentChat(baseUrl, token, wsId, prompt.take(40)).getOrNull()
                if (created != null) {
                    chatId = created.id
                    _activeChatIdFlow.value = chatId
                    _agentChatsFlow.value = listOf(created) + _agentChatsFlow.value
                }
            }
            val result = KinetyApiClient.agentPreview(baseUrl, token, wsId, chatId, prompt)
            result.onSuccess { action ->
                _aiActionsFlow.value = _aiActionsFlow.value + action
                if (action.status == "confirmed") {
                    refreshAll()
                }
            }
            result
        } finally {
            _agentBusyFlow.value = false
        }
    }

    override suspend fun confirmCarionAction(actionId: String): Result<AIAction> = withContext(ioDispatcher) {
        val token = getActiveBearerToken()
            ?: return@withContext Result.failure(Exception("Sesión expirada"))
        _agentBusyFlow.value = true
        try {
            val result = KinetyApiClient.agentConfirm(baseUrl, token, actionId)
            result.onSuccess { updated ->
                _aiActionsFlow.value = _aiActionsFlow.value.map { if (it.id == actionId) updated else it }
                refreshAll()
            }
            result
        } finally {
            _agentBusyFlow.value = false
        }
    }

    override suspend fun cancelCarionAction(actionId: String): Result<AIAction> = withContext(ioDispatcher) {
        val token = getActiveBearerToken()
            ?: return@withContext Result.failure(Exception("Sesión expirada"))
        val result = KinetyApiClient.agentCancel(baseUrl, token, actionId)
        result.onSuccess { updated ->
            _aiActionsFlow.value = _aiActionsFlow.value.map { if (it.id == actionId) updated else it }
        }
        result
    }
}
