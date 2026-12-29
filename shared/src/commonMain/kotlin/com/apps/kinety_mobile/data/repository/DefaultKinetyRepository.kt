package com.apps.kinety_mobile.data.repository

import com.apps.kinety_mobile.platform.AtomicBoolean
import com.apps.kinety_mobile.platform.AtomicInt
import com.apps.kinety_mobile.platform.AtomicLong
import com.apps.kinety_mobile.platform.ConcurrentHashMap
import com.apps.kinety_mobile.platform.NoOpNotificationBridge
import com.apps.kinety_mobile.platform.PlatformNotificationBridge
import com.apps.kinety_mobile.platform.nowMillis
import kotlinx.coroutines.IO
import com.apps.kinety_mobile.data.local.KinetyDatabaseHelper
import com.apps.kinety_mobile.data.local.PendingSyncOp
import com.apps.kinety_mobile.data.local.UserSessionManager
import com.apps.kinety_mobile.data.model.AIAction
import com.apps.kinety_mobile.data.model.AgentChat
import com.apps.kinety_mobile.data.model.AgentUIContext
import com.apps.kinety_mobile.data.model.AuthMode
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssueAttachment
import com.apps.kinety_mobile.data.model.IssueComment
import com.apps.kinety_mobile.data.model.IssueGoal
import com.apps.kinety_mobile.data.model.IssueLabel
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueType
import com.apps.kinety_mobile.data.model.IssueVersion
import com.apps.kinety_mobile.data.model.KinetyNotification
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.model.ReviewFinalizeResult
import com.apps.kinety_mobile.data.model.ReviewSession
import com.apps.kinety_mobile.data.model.ReviewSessionItem
import com.apps.kinety_mobile.data.model.ReviewSeverity
import com.apps.kinety_mobile.data.model.ReviewSignalResponse
import com.apps.kinety_mobile.data.model.ReviewStreamEvent
import com.apps.kinety_mobile.data.model.Ticket
import com.apps.kinety_mobile.data.model.TicketApp
import com.apps.kinety_mobile.data.model.TicketInbox
import com.apps.kinety_mobile.data.model.TicketMessage
import com.apps.kinety_mobile.data.model.TicketPage
import com.apps.kinety_mobile.data.model.TicketText
import com.apps.kinety_mobile.data.model.User
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.data.model.WorkspaceInvitation
import com.apps.kinety_mobile.data.remote.ClerkAuthClient
import com.apps.kinety_mobile.data.remote.ClerkAuthOutcome
import com.apps.kinety_mobile.data.remote.ClerkOAuthStart
import com.apps.kinety_mobile.data.remote.ClerkSessionExpiredException
import com.apps.kinety_mobile.data.remote.KinetyApiClient
import com.apps.kinety_mobile.data.remote.KinetyHttpException
import com.apps.kinety_mobile.platform.ConnectivityMonitor
import com.apps.kinety_mobile.data.remote.RemoteReviewApiClient
import com.apps.kinety_mobile.data.remote.TicketsApiClient
import com.apps.kinety_mobile.ui.theme.AppThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import com.apps.kinety_mobile.platform.json.JSONArray
import com.apps.kinety_mobile.platform.json.JSONObject
import kotlinx.io.IOException

/**
 * Default implementation of [KinetyRepository].
 * Coordinates local SQLite cache + offline outbox, DataStore session preferences,
 * SSE real-time stream, and remote REST/Clerk APIs.
 */
class DefaultKinetyRepository(
    private val dbHelper: KinetyDatabaseHelper,
    private val sessionManager: UserSessionManager,
    private val connectivityMonitor: ConnectivityMonitor,
    private val notificationBridge: PlatformNotificationBridge = NoOpNotificationBridge,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : KinetyRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val syncMutex = Mutex()
    private var realtimeJob: Job? = null

    private val _issuesFlow = MutableStateFlow<List<Issue>>(emptyList())
    override val issuesFlow: StateFlow<List<Issue>> = _issuesFlow.asStateFlow()

    private val _projectsFlow = MutableStateFlow<List<Project>>(emptyList())
    override val projectsFlow: StateFlow<List<Project>> = _projectsFlow.asStateFlow()

    private val _workspacesFlow = MutableStateFlow<List<Workspace>>(emptyList())
    override val workspacesFlow: StateFlow<List<Workspace>> = _workspacesFlow.asStateFlow()

    private val _activeWorkspaceFlow = MutableStateFlow<Workspace?>(null)
    override val activeWorkspaceFlow: StateFlow<Workspace?> = _activeWorkspaceFlow.asStateFlow()

    private val _pendingInvitationsFlow = MutableStateFlow<List<WorkspaceInvitation>>(emptyList())
    override val pendingInvitationsFlow: StateFlow<List<WorkspaceInvitation>> = _pendingInvitationsFlow.asStateFlow()

    private val _initialWorkspaceSyncDoneFlow = MutableStateFlow(false)
    override val initialWorkspaceSyncDoneFlow: StateFlow<Boolean> = _initialWorkspaceSyncDoneFlow.asStateFlow()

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

    private val _agentAutoModeFlow = MutableStateFlow(false)
    override val agentAutoModeFlow: StateFlow<Boolean> = _agentAutoModeFlow.asStateFlow()

    private val _isSyncingFlow = MutableStateFlow(false)
    override val isSyncingFlow: StateFlow<Boolean> = _isSyncingFlow.asStateFlow()

    private val _isLoadingIssuesFlow = MutableStateFlow(false)
    override val isLoadingIssuesFlow: StateFlow<Boolean> = _isLoadingIssuesFlow.asStateFlow()

    override val isOnlineFlow: StateFlow<Boolean> = connectivityMonitor.isOnlineFlow

    private val _pendingOpsCountFlow = MutableStateFlow(0)
    override val pendingOpsCountFlow: StateFlow<Int> = _pendingOpsCountFlow.asStateFlow()

    private val _sessionExpiredFlow = MutableSharedFlow<String>(extraBufferCapacity = 1)
    override val sessionExpiredFlow: SharedFlow<String> = _sessionExpiredFlow.asSharedFlow()

    private val tokenMutex = Mutex()
    private val handlingExpiry = AtomicBoolean(false)

    init {
        repoScope.launch {
            _pendingOpsCountFlow.value = dbHelper.getPendingOpsCount()
            val cachedNotifs = dbHelper.getNotifications()
            if (cachedNotifs.isNotEmpty()) {
                _notificationsFlow.value = cachedNotifs
                _unreadCountFlow.value = cachedNotifs.count { !it.read && !it.archived }
            }
        }
        // Automatically flush pending offline queue and sync when connectivity returns
        repoScope.launch {
            connectivityMonitor.isOnlineFlow
                .drop(1)
                .collect { online ->
                    if (online && sessionManager.isLoggedInFlow.first() && isRemoteMode()) {
                        flushPendingOps()
                        refreshAll()
                    }
                }
        }
    }

    private fun isNetworkError(err: Throwable?): Boolean {
        return err is IOException || err?.cause is IOException || !connectivityMonitor.isOnlineNow()
    }

    private fun refreshPendingCount() {
        _pendingOpsCountFlow.value = dbHelper.getPendingOpsCount()
    }

    // Session & preferences streams exposed through SSOT
    override val themeModeFlow: Flow<AppThemeMode> = sessionManager.themeModeFlow
    override val hapticsEnabledFlow: Flow<Boolean> = sessionManager.hapticsEnabledFlow
    override val notificationsEnabledFlow: Flow<Boolean> = sessionManager.notificationsEnabledFlow
    override val isLoggedInFlow: Flow<Boolean> = sessionManager.isLoggedInFlow
    override val rememberMeFlow: Flow<Boolean> = sessionManager.rememberMeFlow
    override val authModeFlow: Flow<AuthMode> = sessionManager.authModeFlow
    override val userNameFlow: Flow<String> = sessionManager.userNameFlow
    override val userEmailFlow: Flow<String> = sessionManager.userEmailFlow
    override val userAvatarUrlFlow: Flow<String?> = sessionManager.userAvatarUrlFlow
    override val userIdFlow: Flow<String> = sessionManager.userIdFlow

    override suspend fun setThemeMode(mode: AppThemeMode) = withContext(ioDispatcher) {
        sessionManager.setThemeMode(mode)
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) = withContext(ioDispatcher) {
        sessionManager.setHapticsEnabled(enabled)
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) = withContext(ioDispatcher) {
        sessionManager.setNotificationsEnabled(enabled)
        if (enabled && sessionManager.isLoggedInFlow.first() && isRemoteMode()) {
            notificationBridge.scheduleBackgroundSync()
        } else if (!enabled) {
            notificationBridge.cancelBackgroundSync()
        }
    }

    override fun sendTestNotification(): Boolean {
        return notificationBridge.showTestNotification()
    }

    override suspend fun setLastProjectId(projectId: String?) = withContext(ioDispatcher) {
        sessionManager.setLastProjectId(projectId)
    }

    private val projectLastFetchedMs = ConcurrentHashMap<String, Long>()
    private val projectMembersCache = ConcurrentHashMap<String, List<User>>()
    private val inFlightProjectFetches = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val workspaceGeneration = AtomicLong(0L)
    private val activeSyncCount = AtomicInt(0)
    private val activeIssueLoadCount = AtomicInt(0)
    private val projectCacheTtlMs = 45_000L

    private var cachedClerkJwt: String? = null
    private var cachedClerkJwtTimeMs: Long = 0L

    @Volatile
    private var currentStatusFilter: String? = null
    @Volatile
    private var currentProjectFilter: String? = null
    @Volatile
    private var currentSearchQuery: String? = null

    private val baseUrl: String
        get() = sessionManager.backendUrl

    private val clerkPublishableKey: String
        get() = sessionManager.clerkPublishableKey

    private suspend fun isRemoteMode(): Boolean {
        val mode = sessionManager.authModeFlow.first()
        return mode != AuthMode.LOCAL && sessionManager.isServerConfigured
    }

    private suspend fun getActiveBearerToken(forceRefresh: Boolean = false): String? = tokenMutex.withLock {
        val mode = sessionManager.authModeFlow.first()
        when (mode) {
            AuthMode.LOCAL -> null
            AuthMode.PAT -> sessionManager.apiTokenFlow.first().takeIf { it.isNotBlank() }
            AuthMode.CLERK -> {
                val backupPat = sessionManager.apiTokenFlow.first().takeIf { it.startsWith("kin_") }
                // Prefer non-expiring device PAT when available so mobile sessions never expire
                if (!forceRefresh && !backupPat.isNullOrBlank()) {
                    return@withLock backupPat
                }

                val now = nowMillis()
                if (!forceRefresh && !cachedClerkJwt.isNullOrBlank() && (now - cachedClerkJwtTimeMs) < 30_000L) {
                    return@withLock cachedClerkJwt
                }

                val sessionId = sessionManager.clerkSessionIdFlow.first()
                val clientToken = sessionManager.clerkClientTokenFlow.first()
                if (clerkPublishableKey.isNotBlank() && sessionId.isNotBlank() && clientToken.isNotBlank()) {
                    val refreshedResult = ClerkAuthClient.refreshSessionJwt(clerkPublishableKey, sessionId, clientToken)
                    val refreshed = refreshedResult.getOrNull()
                    if (refreshed != null) {
                        cachedClerkJwt = refreshed.jwt
                        cachedClerkJwtTimeMs = nowMillis()
                        // Persist rotated client token and active session ID so Clerk never drifts
                        if (refreshed.clientToken != clientToken || refreshed.sessionId != sessionId) {
                            sessionManager.saveClerkSession(refreshed.sessionId, refreshed.clientToken)
                        }
                        // If we didn't have a long-lived mobile PAT yet, mint one silently
                        if (backupPat.isNullOrBlank()) {
                            KinetyApiClient.createPersonalAccessToken(baseUrl, refreshed.jwt, "Kinety Mobile")
                                .getOrNull()
                                ?.let { sessionManager.savePatToken(it) }
                        }
                        return@withLock refreshed.jwt
                    }

                    // If Clerk explicitly expired/revoked the session
                    val err = refreshedResult.exceptionOrNull()
                    if (err is ClerkSessionExpiredException) {
                        // Fall back to backup PAT if we have one; otherwise expire cleanly
                        if (!backupPat.isNullOrBlank()) {
                            return@withLock backupPat
                        }
                        triggerSessionExpired("Tu sesión expiró. Inicia sesión nuevamente.")
                        return@withLock null
                    }
                }

                // Network error or missing Clerk creds: fall back to backup PAT if present
                if (!backupPat.isNullOrBlank()) {
                    return@withLock backupPat
                }
                if (sessionId.isBlank() || clientToken.isBlank()) {
                    triggerSessionExpired("Tu sesión se dañó. Inicia sesión nuevamente.")
                }
                null
            }
        }
    }

    private suspend fun <T> executeAuthenticated(block: suspend (token: String) -> Result<T>): Result<T> {
        val firstToken = getActiveBearerToken(forceRefresh = false)
            ?: return Result.failure(Exception("Sesión expirada. Inicia sesión nuevamente."))
        val firstResult = block(firstToken)
        val firstErr = firstResult.exceptionOrNull()
        if (firstErr is KinetyHttpException && firstErr.code == 401) {
            // Invalidate cached JWT / backup PAT and try one forced refresh
            cachedClerkJwt = null
            cachedClerkJwtTimeMs = 0L
            val retryToken = getActiveBearerToken(forceRefresh = true)
            if (retryToken != null && retryToken != firstToken) {
                val retryResult = block(retryToken)
                val retryErr = retryResult.exceptionOrNull()
                if (retryErr is KinetyHttpException && retryErr.code == 401) {
                    triggerSessionExpired("Tu sesión expiró. Inicia sesión nuevamente.")
                }
                return retryResult
            }
            triggerSessionExpired("Tu sesión expiró. Inicia sesión nuevamente.")
        }
        return firstResult
    }

    private suspend fun triggerSessionExpired(reason: String) {
        if (!handlingExpiry.compareAndSet(false, true)) return
        try {
            clearLocalSessionOnly()
            _sessionExpiredFlow.tryEmit(reason)
        } finally {
            handlingExpiry.set(false)
        }
    }

    private fun resetWorkspaceCacheState() {
        workspaceGeneration.incrementAndGet()
        projectLastFetchedMs.clear()
        projectMembersCache.clear()
        inFlightProjectFetches.clear()
        currentProjectFilter = null
        dbHelper.clearWorkspaceData()
        _projectsFlow.value = emptyList()
        _issuesFlow.value = emptyList()
        _activeChatIdFlow.value = null
        _aiActionsFlow.value = emptyList()
    }

    private suspend fun clearLocalSessionOnly() {
        stopRealtimeSync()
        cachedClerkJwt = null
        cachedClerkJwtTimeMs = 0L
        resetWorkspaceCacheState()
        dbHelper.clearNotifications()
        dbHelper.clearPendingOps()
        _pendingOpsCountFlow.value = 0
        _workspacesFlow.value = emptyList()
        _activeWorkspaceFlow.value = null
        _pendingInvitationsFlow.value = emptyList()
        _initialWorkspaceSyncDoneFlow.value = false
        _notificationsFlow.value = emptyList()
        _unreadCountFlow.value = 0
        _agentChatsFlow.value = emptyList()
        notificationBridge.cancelBackgroundSync()
        sessionManager.clearSession()
    }

    override suspend fun validateSessionOnStartup(): Boolean = withContext(ioDispatcher) {
        val isLoggedIn = sessionManager.isLoggedInFlow.first()
        val rememberMe = sessionManager.rememberMeFlow.first()
        if (!isLoggedIn || !rememberMe) return@withContext false

        val mode = sessionManager.authModeFlow.first()
        if (mode == AuthMode.LOCAL) return@withContext true
        if (!sessionManager.isServerConfigured) return@withContext false

        val token = getActiveBearerToken(forceRefresh = false)
        if (token.isNullOrBlank()) {
            // If Clerk session was explicitly expired/damaged, clearLocalSessionOnly already ran
            return@withContext sessionManager.isLoggedInFlow.first()
        }

        val meResult = KinetyApiClient.getMe(baseUrl, token)
        meResult.getOrNull()?.let { user ->
            sessionManager.updateUserProfile(user.name, user.email, user.avatarUrl)
        }
        val err = meResult.exceptionOrNull()
        if (err is KinetyHttpException && err.code == 401) {
            // Try once with forced refresh (in case backup PAT was revoked on web)
            cachedClerkJwt = null
            cachedClerkJwtTimeMs = 0L
            val freshToken = getActiveBearerToken(forceRefresh = true)
            if (!freshToken.isNullOrBlank() && freshToken != token) {
                val retryMe = KinetyApiClient.getMe(baseUrl, freshToken)
                retryMe.getOrNull()?.let { user ->
                    sessionManager.updateUserProfile(user.name, user.email, user.avatarUrl)
                }
                if (retryMe.isSuccess) return@withContext true
                val retryErr = retryMe.exceptionOrNull()
                if (retryErr is KinetyHttpException && retryErr.code == 401) {
                    clearLocalSessionOnly()
                    return@withContext false
                }
                return@withContext true // Network hiccup, allow offline cache
            }
            clearLocalSessionOnly()
            return@withContext false
        }
        true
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
        cachedClerkJwtTimeMs = nowMillis()
        sessionManager.saveClerkSession(complete.sessionId, complete.clientToken)

        val meResult = KinetyApiClient.getMe(baseUrl, complete.jwt)
        return meResult.fold(
            onSuccess = { user ->
                // Clear any local seed/previous workspace cache before entering the remote account
                resetWorkspaceCacheState()
                // Silently mint a long-lived device PAT so mobile sessions never expire
                KinetyApiClient.createPersonalAccessToken(baseUrl, complete.jwt, "Kinety Mobile")
                    .getOrNull()
                    ?.let { sessionManager.savePatToken(it) }
                sessionManager.saveSession(user.id, user.name, user.email, rememberMe, AuthMode.CLERK, user.avatarUrl)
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
                resetWorkspaceCacheState()
                sessionManager.saveSession(user.id, user.name, user.email, rememberMe, AuthMode.PAT, user.avatarUrl)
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
        stopRealtimeSync()
        cachedClerkJwt = null
        cachedClerkJwtTimeMs = 0L
        resetWorkspaceCacheState()
        _workspacesFlow.value = emptyList()
        _activeWorkspaceFlow.value = null
        _pendingInvitationsFlow.value = emptyList()
        _initialWorkspaceSyncDoneFlow.value = false
        _notificationsFlow.value = emptyList()
        _unreadCountFlow.value = 0
        _agentChatsFlow.value = emptyList()
        notificationBridge.cancelBackgroundSync()
        sessionManager.clearSession()
    }

    // ==========================================
    // REALTIME SSE & OFFLINE OUTBOX FLUSH
    // ==========================================
    override fun startRealtimeSync() {
        repoScope.launch {
            if (sessionManager.isLoggedInFlow.first() &&
                isRemoteMode() &&
                sessionManager.notificationsEnabledFlow.first()
            ) {
                notificationBridge.scheduleBackgroundSync()
            }
        }
        if (realtimeJob?.isActive == true) return
        realtimeJob = repoScope.launch {
            var backoffMs = 3_000L
            while (isActive) {
                if (!sessionManager.isLoggedInFlow.first() || !isRemoteMode() || !connectivityMonitor.isOnlineNow()) {
                    delay(5_000L)
                    continue
                }
                val token = getActiveBearerToken(forceRefresh = false)
                if (token.isNullOrBlank()) {
                    delay(5_000L)
                    continue
                }
                val res = KinetyApiClient.streamNotifications(baseUrl, token) { _, _ ->
                    // Server pushed a live event: refresh notifications, invitations and active issues
                    backoffMs = 3_000L
                    refreshNotifications()
                    refreshInvitations()
                    val selectedProj = currentProjectFilter
                    if (!selectedProj.isNullOrBlank()) {
                        loadProjectSegmentAsync(selectedProj, currentStatusFilter, currentSearchQuery, forceRefresh = true)
                    } else {
                        loadProjectSegmentAsync(null, currentStatusFilter, currentSearchQuery, forceRefresh = true)
                    }
                }
                val err = res.exceptionOrNull()
                if (err is KinetyHttpException && err.code == 401) {
                    cachedClerkJwt = null
                    cachedClerkJwtTimeMs = 0L
                }
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
            }
        }
    }

    override fun stopRealtimeSync() {
        realtimeJob?.cancel()
        realtimeJob = null
    }

    override suspend fun flushPendingOps() = withContext(ioDispatcher) {
        if (!isRemoteMode() || !connectivityMonitor.isOnlineNow()) return@withContext
        syncMutex.withLock {
            val ops = dbHelper.getPendingOps()
            if (ops.isEmpty()) {
                refreshPendingCount()
                return@withLock
            }
            for (op in ops) {
                if (!connectivityMonitor.isOnlineNow()) break
                val res = replayPendingOp(op)
                if (res.isSuccess) {
                    dbHelper.deletePendingOp(op.id)
                } else {
                    val err = res.exceptionOrNull()
                    if (isNetworkError(err)) {
                        // Still offline or flaky network: keep op for next attempt
                        break
                    } else if ((err is KinetyHttpException && err.code in listOf(400, 404, 409)) || op.retries >= 5) {
                        // Permanent error or max retries reached: drop op so it doesn't block queue
                        dbHelper.deletePendingOp(op.id)
                    } else {
                        dbHelper.incrementPendingOpRetries(op.id)
                    }
                }
            }
            refreshPendingCount()
        }
    }

    private suspend fun replayPendingOp(op: PendingSyncOp): Result<Unit> {
        val json = runCatching { JSONObject(op.payloadJson) }.getOrElse { JSONObject() }
        return when (op.opType) {
            "CREATE_ISSUE" -> {
                val issue = Issue(
                    id = op.entityId,
                    projectId = json.optString("project_id"),
                    projectName = json.optString("project_name", ""),
                    projectKey = json.optString("project_key", ""),
                    moduleId = json.optString("module_id").takeIf { it.isNotBlank() },
                    code = "",
                    title = json.optString("title"),
                    description = json.optString("description", ""),
                    status = IssueStatus.fromRaw(json.optString("status", "todo")),
                    priority = IssuePriority.fromRaw(json.optString("priority", "medium")),
                    type = IssueType.fromRaw(json.optString("type", "issue")),
                    assigneeId = json.optString("assignee_id").takeIf { it.isNotBlank() },
                    dueDate = json.optString("due_date").takeIf { it.isNotBlank() },
                    goalId = json.optString("goal_id").takeIf { it.isNotBlank() }
                )
                executeAuthenticated { token ->
                    KinetyApiClient.createIssue(baseUrl, token, issue)
                }.map { remoteCreated ->
                    val enriched = remoteCreated.copy(
                        projectName = remoteCreated.projectName.ifBlank { issue.projectName },
                        projectKey = remoteCreated.projectKey.ifBlank { issue.projectKey }
                    )
                    dbHelper.replaceIssueId(op.entityId, enriched)
                    val labelIdsArr = json.optJSONArray("label_ids")
                    if (labelIdsArr != null && labelIdsArr.length() > 0) {
                        val ids = (0 until labelIdsArr.length()).map { labelIdsArr.optString(it) }.filter { it.isNotBlank() }
                        if (ids.isNotEmpty()) {
                            executeAuthenticated { token -> KinetyApiClient.setIssueLabels(baseUrl, token, enriched.id, ids) }
                        }
                    }
                }
            }
            "PATCH_ISSUE" -> executeAuthenticated { token ->
                KinetyApiClient.patchIssueFields(baseUrl, token, op.entityId, json)
            }.map { updated -> dbHelper.insertIssue(updated) }
            "DELETE_ISSUE" -> executeAuthenticated { token ->
                KinetyApiClient.deleteIssue(baseUrl, token, op.entityId)
            }
            "CREATE_PROJECT" -> {
                val wsId = json.optString("workspace_id").takeIf { it.isNotBlank() }
                val project = Project(
                    id = op.entityId,
                    name = json.optString("name"),
                    key = json.optString("key"),
                    description = json.optString("description", ""),
                    color = json.optString("color", "#A33C59"),
                    icon = json.optString("icon", "folder")
                )
                executeAuthenticated { token ->
                    KinetyApiClient.createProject(baseUrl, token, wsId, project)
                }.onSuccess { created ->
                    if (created.id.isNotBlank() && created.id != op.entityId) {
                        dbHelper.deleteProject(op.entityId)
                        dbHelper.insertProject(created)
                        refreshProjects()
                    }
                }.map { Unit }
            }
            "UPDATE_PROJECT" -> {
                val project = Project(
                    id = op.entityId,
                    name = json.optString("name"),
                    key = json.optString("key"),
                    description = json.optString("description", ""),
                    color = json.optString("color", "#A33C59"),
                    icon = json.optString("icon", "folder")
                )
                executeAuthenticated { token ->
                    KinetyApiClient.updateProject(baseUrl, token, project)
                }.map { Unit }
            }
            "DELETE_PROJECT" -> executeAuthenticated { token ->
                KinetyApiClient.deleteProject(baseUrl, token, op.entityId)
            }
            "CREATE_MODULE" -> {
                val mod = ProjectModule(
                    id = op.entityId,
                    projectId = json.optString("project_id"),
                    name = json.optString("name"),
                    description = json.optString("description", ""),
                    color = json.optString("color", "#A33C59")
                )
                executeAuthenticated { token ->
                    KinetyApiClient.createProjectModule(baseUrl, token, mod)
                }.map { Unit }
            }
            "DELETE_MODULE" -> executeAuthenticated { token ->
                KinetyApiClient.deleteProjectModule(baseUrl, token, json.optString("project_id"), op.entityId)
            }
            "NOTIF_READ" -> executeAuthenticated { token ->
                KinetyApiClient.markNotificationRead(baseUrl, token, op.entityId)
            }
            "NOTIF_READ_ALL" -> executeAuthenticated { token ->
                KinetyApiClient.markAllNotificationsRead(baseUrl, token)
            }
            "NOTIF_ARCHIVE" -> executeAuthenticated { token ->
                KinetyApiClient.archiveNotification(baseUrl, token, op.entityId, json.optBoolean("archived", true))
            }
            else -> Result.success(Unit)
        }
    }

    // ==========================================
    // SYNC, WORKSPACES, PROJECTS, ISSUES
    // ==========================================
    override suspend fun refreshAll() = withContext(ioDispatcher) {
        val syncGen = workspaceGeneration.get()
        if (activeSyncCount.incrementAndGet() > 0) {
            _isSyncingFlow.value = true
        }
        try {
            if (isRemoteMode()) {
                // First flush any queued offline mutations before pulling remote state
                flushPendingOps()
                val wsResult = executeAuthenticated { token ->
                    KinetyApiClient.listWorkspaces(baseUrl, token)
                }
                if (wsResult.isFailure) {
                    val err = wsResult.exceptionOrNull()
                    if (err is KinetyHttpException && err.code == 401) return@withContext
                }
                if (workspaceGeneration.get() != syncGen) return@withContext
                val token = getActiveBearerToken()
                if (!token.isNullOrBlank()) {
                    val activeWs = if (wsResult.isSuccess) {
                        val workspaces = wsResult.getOrDefault(emptyList())
                        _workspacesFlow.value = workspaces
                        val savedWsId = sessionManager.activeWorkspaceIdFlow.first()
                        val resolved = workspaces.firstOrNull { it.id == savedWsId } ?: workspaces.firstOrNull()
                        _activeWorkspaceFlow.value = resolved
                        if (resolved != null && resolved.id != savedWsId) {
                            sessionManager.setActiveWorkspaceId(resolved.id)
                        }
                        resolved
                    } else {
                        _activeWorkspaceFlow.value
                    }

                    // Always fetch pending invitations for the current user even if workspaces is empty
                    val invDeferred = KinetyApiClient.listMyInvitations(baseUrl, token).getOrNull()
                    if (invDeferred != null) {
                        _pendingInvitationsFlow.value = invDeferred
                    }
                    _initialWorkspaceSyncDoneFlow.value = true

                    val remoteProjects = KinetyApiClient.listProjects(baseUrl, token, activeWs?.id).getOrNull()
                    if (workspaceGeneration.get() != syncGen) return@withContext
                    if (remoteProjects != null) {
                        dbHelper.replaceProjectsForWorkspace(remoteProjects)
                        dbHelper.deleteLocalOrphanIssues()
                        refreshProjects()

                        coroutineScope {
                            val issuesDeferred = async {
                                fetchProjectsIssuesParallel(
                                    token = token,
                                    workspaceId = activeWs?.id,
                                    projects = remoteProjects,
                                    syncGeneration = syncGen
                                )
                            }
                            val notifsDeferred = async { refreshNotifications() }
                            issuesDeferred.await()
                            notifsDeferred.await()
                        }
                    }

                    if (workspaceGeneration.get() != syncGen) return@withContext
                    if (activeWs != null) {
                        refreshAgentChats(activeWs.id)
                    }
                }
            } else {
                val localWs = Workspace(id = "ws-local", name = "Kinety Local", slug = "local", plan = "offline")
                _workspacesFlow.value = listOf(localWs)
                _activeWorkspaceFlow.value = localWs
                _pendingInvitationsFlow.value = emptyList()
                _initialWorkspaceSyncDoneFlow.value = true
            }

            if (workspaceGeneration.get() == syncGen) {
                refreshProjects()
                refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
                com.apps.kinety_mobile.platform.SyncHooks.notifySynced()
            }
        } finally {
            if (activeSyncCount.decrementAndGet() <= 0) {
                activeSyncCount.set(0)
                _isSyncingFlow.value = false
            }
        }
    }

    override suspend fun switchWorkspace(workspaceId: String) = withContext(ioDispatcher) {
        val target = _workspacesFlow.value.firstOrNull { it.id == workspaceId } ?: return@withContext
        _activeWorkspaceFlow.value = target
        sessionManager.setActiveWorkspaceId(target.id)
        resetWorkspaceCacheState()
        refreshAll()
    }

    override suspend fun createWorkspace(name: String, slug: String?): Result<Workspace> = withContext(ioDispatcher) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("El nombre del workspace es obligatorio"))
        }
        val cleanSlug = slug?.trim()?.takeIf { it.isNotBlank() }
        if (!isRemoteMode()) {
            val localWs = Workspace(
                id = "ws-local-${nowMillis()}",
                name = cleanName,
                slug = cleanSlug ?: cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-'),
                plan = "offline"
            )
            _workspacesFlow.value = _workspacesFlow.value + localWs
            _activeWorkspaceFlow.value = localWs
            return@withContext Result.success(localWs)
        }
        val res = executeAuthenticated { token ->
            KinetyApiClient.createWorkspace(baseUrl, token, cleanName, cleanSlug)
        }
        res.onSuccess { created ->
            val updatedList = (_workspacesFlow.value.filterNot { it.id == created.id }) + created
            _workspacesFlow.value = updatedList
            switchWorkspace(created.id)
        }
        res
    }

    override suspend fun refreshInvitations() = withContext(ioDispatcher) {
        if (!isRemoteMode()) {
            _pendingInvitationsFlow.value = emptyList()
            return@withContext
        }
        val res = executeAuthenticated { token ->
            KinetyApiClient.listMyInvitations(baseUrl, token)
        }
        res.onSuccess { list ->
            _pendingInvitationsFlow.value = list
        }
    }

    override suspend fun acceptInvitation(invitationId: String): Result<Unit> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(IllegalStateException("Disponible solo en modo conectado"))
        val targetInv = _pendingInvitationsFlow.value.firstOrNull { it.id == invitationId }
        val res = executeAuthenticated { token ->
            KinetyApiClient.acceptInvitation(baseUrl, token, invitationId)
        }
        res.onSuccess {
            _pendingInvitationsFlow.value = _pendingInvitationsFlow.value.filterNot { it.id == invitationId }
            refreshAll()
            val invitedWsId = targetInv?.workspaceId
            if (!invitedWsId.isNullOrBlank() && _workspacesFlow.value.any { it.id == invitedWsId }) {
                switchWorkspace(invitedWsId)
            }
        }
        res
    }

    override suspend fun rejectInvitation(invitationId: String): Result<Unit> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(IllegalStateException("Disponible solo en modo conectado"))
        val res = executeAuthenticated { token ->
            KinetyApiClient.rejectInvitation(baseUrl, token, invitationId)
        }
        res.onSuccess {
            _pendingInvitationsFlow.value = _pendingInvitationsFlow.value.filterNot { it.id == invitationId }
            refreshNotifications()
        }
        res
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
        val syncGen = workspaceGeneration.get()

        if (projectId == null) {
            val projects = _projectsFlow.value
            if (projects.isEmpty()) {
                if (forceRefresh) {
                    refreshAll()
                }
                return@withContext
            }

            val now = nowMillis()
            val targetProjects = if (forceRefresh) {
                projects
            } else {
                projects.filter { proj ->
                    val lastFetched = projectLastFetchedMs[proj.id] ?: 0L
                    (now - lastFetched) > projectCacheTtlMs
                }
            }
            if (targetProjects.isEmpty()) return@withContext

            if (activeIssueLoadCount.incrementAndGet() > 0) {
                _isLoadingIssuesFlow.value = true
            }
            try {
                fetchProjectsIssuesParallel(
                    token = token,
                    workspaceId = _activeWorkspaceFlow.value?.id,
                    projects = targetProjects,
                    syncGeneration = syncGen
                )
                if (workspaceGeneration.get() == syncGen) {
                    refreshProjects()
                    if (currentProjectFilter == null) {
                        _issuesFlow.value = dbHelper.getIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
                    }
                }
            } finally {
                if (activeIssueLoadCount.decrementAndGet() <= 0) {
                    activeIssueLoadCount.set(0)
                    _isLoadingIssuesFlow.value = false
                }
            }
            return@withContext
        }

        // 2. Check TTL before hitting network for this project segment
        val lastFetched = projectLastFetchedMs[projectId] ?: 0L
        val isStale = (nowMillis() - lastFetched) > projectCacheTtlMs
        if (!forceRefresh && !isStale) return@withContext

        if (activeIssueLoadCount.incrementAndGet() > 0) {
            _isLoadingIssuesFlow.value = true
        }
        try {
            fetchProjectIssuesInternal(baseUrl, token, projectId, syncGen)
            if (workspaceGeneration.get() == syncGen) {
                refreshProjects()
                if (currentProjectFilter == projectId) {
                    _issuesFlow.value = dbHelper.getIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
                }
            }
        } finally {
            if (activeIssueLoadCount.decrementAndGet() <= 0) {
                activeIssueLoadCount.set(0)
                _isLoadingIssuesFlow.value = false
            }
        }
    }

    private suspend fun fetchProjectsIssuesParallel(
        token: String,
        workspaceId: String?,
        projects: List<Project>,
        syncGeneration: Long
    ) {
        if (projects.isEmpty()) return
        val semaphore = Semaphore(permits = 6)
        val results = coroutineScope {
            projects.map { project ->
                async {
                    semaphore.withPermit {
                        if (workspaceGeneration.get() != syncGeneration) {
                            return@withPermit project.id to false
                        }
                        val ok = fetchProjectIssuesInternal(baseUrl, token, project.id, syncGeneration)
                        if (ok && workspaceGeneration.get() == syncGeneration) {
                            refreshProjects()
                            if (currentProjectFilter == null || currentProjectFilter == project.id) {
                                _issuesFlow.value = dbHelper.getIssues(
                                    currentStatusFilter,
                                    currentProjectFilter,
                                    currentSearchQuery
                                )
                            }
                        }
                        project.id to ok
                    }
                }
            }.awaitAll()
        }

        if (workspaceGeneration.get() != syncGeneration) return

        val failedProjectIds = results.filterNot { it.second }.map { it.first }.toSet()
        if (failedProjectIds.isNotEmpty()) {
            val fallbackIssues = KinetyApiClient.listMyIssues(baseUrl, token, workspaceId)
                .getOrDefault(emptyList())
                .filter { it.projectId in failedProjectIds }
            if (fallbackIssues.isNotEmpty() && workspaceGeneration.get() == syncGeneration) {
                dbHelper.upsertIssues(fallbackIssues)
            }
        }
    }

    private suspend fun fetchProjectIssuesInternal(
        baseUrl: String,
        token: String,
        projectId: String,
        syncGeneration: Long
    ): Boolean {
        val key = "$syncGeneration:$projectId"
        val newDeferred = CompletableDeferred<Boolean>()
        val existing = inFlightProjectFetches.putIfAbsent(key, newDeferred)
        if (existing != null) {
            return existing.await()
        }
        var succeeded = false
        try {
            if (workspaceGeneration.get() != syncGeneration) return false
            var result = KinetyApiClient.listProjectIssues(baseUrl, token, projectId)
            val err = result.exceptionOrNull()
            if (err is KinetyHttpException && err.code == 401) {
                result = executeAuthenticated { freshToken ->
                    KinetyApiClient.listProjectIssues(baseUrl, freshToken, projectId)
                }
            }
            val remote = result.getOrNull()
            if (remote != null && workspaceGeneration.get() == syncGeneration) {
                dbHelper.replaceIssuesForProject(projectId, remote)
                projectLastFetchedMs[projectId] = nowMillis()
                succeeded = true
            }
            return succeeded
        } finally {
            newDeferred.complete(succeeded)
            inFlightProjectFetches.remove(key, newDeferred)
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

    override suspend fun getActiveIssuesSnapshot(limit: Int): List<Issue> = withContext(ioDispatcher) {
        dbHelper.getIssues(null, null, null)
            .filter { it.status != IssueStatus.DONE && it.status != IssueStatus.CANCELLED }
            .take(limit)
    }

    override suspend fun getIssuesForProject(projectId: String): List<Issue> = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                val syncGen = workspaceGeneration.get()
                val fetched = fetchProjectIssuesInternal(baseUrl, token, projectId, syncGen)
                if (fetched && workspaceGeneration.get() == syncGen) {
                    refreshProjects()
                    if (currentProjectFilter == null || currentProjectFilter == projectId) {
                        _issuesFlow.value = dbHelper.getIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
                    }
                    return@withContext dbHelper.getIssues(null, projectId, null)
                }
            }
        }
        dbHelper.getIssues(null, projectId, null)
    }

    override suspend fun getIssueById(id: String, forceRemote: Boolean): Issue? = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                val remote = KinetyApiClient.getIssue(baseUrl, token, id).getOrNull()
                if (remote != null) {
                    val proj = dbHelper.getProjectById(remote.projectId)
                    val enriched = remote.copy(
                        projectName = remote.projectName.ifBlank { proj?.name ?: "" },
                        projectKey = remote.projectKey.ifBlank { proj?.key ?: "" }
                    )
                    dbHelper.insertIssue(enriched)
                    return@withContext enriched
                }
            }
        }
        dbHelper.getIssueById(id)
    }

    override suspend fun createIssue(issue: Issue): Result<Issue> = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            if (issue.projectId.startsWith("proj-")) {
                return@withContext Result.failure(
                    Exception("Este proyecto aún no está sincronizado con el servidor. Actualiza tus proyectos e intenta de nuevo.")
                )
            }
            val createdResult = executeAuthenticated { token ->
                KinetyApiClient.createIssue(baseUrl, token, issue)
            }
            return@withContext createdResult.fold(
                onSuccess = { remoteCreated ->
                    var finalIssue = remoteCreated.copy(
                        projectName = remoteCreated.projectName.ifBlank { issue.projectName },
                        projectKey = remoteCreated.projectKey.ifBlank { issue.projectKey }
                    )
                    if (issue.labels.isNotEmpty()) {
                        val token = getActiveBearerToken()
                        if (!token.isNullOrBlank()) {
                            val withLabels = KinetyApiClient.setIssueLabels(
                                baseUrl,
                                token,
                                finalIssue.id,
                                issue.labels.map { it.id }
                            ).getOrNull()
                            if (withLabels != null) {
                                finalIssue = withLabels.copy(
                                    projectName = finalIssue.projectName,
                                    projectKey = finalIssue.projectKey
                                )
                            }
                        }
                    }
                    dbHelper.insertIssue(finalIssue)
                    refreshProjects()
                    refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
                    Result.success(finalIssue)
                },
                onFailure = { err ->
                    if (isNetworkError(err)) {
                        // Offline outbox: save locally and enqueue CREATE_ISSUE (temp ID will be replaced on flush)
                        val payload = JSONObject().apply {
                            put("project_id", issue.projectId)
                            put("project_name", issue.projectName)
                            put("project_key", issue.projectKey)
                            if (!issue.moduleId.isNullOrBlank()) put("module_id", issue.moduleId)
                            put("title", issue.title)
                            put("description", issue.description)
                            put("status", issue.status.rawValue)
                            put("priority", issue.priority.rawValue)
                            put("type", issue.type.rawValue)
                            if (!issue.assigneeId.isNullOrBlank()) put("assignee_id", issue.assigneeId)
                            if (!issue.dueDate.isNullOrBlank()) put("due_date", issue.dueDate)
                            if (!issue.goalId.isNullOrBlank()) put("goal_id", issue.goalId)
                            if (issue.labels.isNotEmpty()) put("label_ids", JSONArray(issue.labels.map { it.id }))
                        }
                        dbHelper.insertIssue(issue)
                        dbHelper.enqueuePendingOp("CREATE_ISSUE", issue.id, payload.toString())
                        refreshPendingCount()
                        refreshProjects()
                        refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
                        Result.success(issue)
                    } else {
                        Result.failure(err)
                    }
                }
            )
        } else {
            val success = dbHelper.insertIssue(issue)
            if (success) {
                refreshProjects()
                refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
                Result.success(issue)
            } else {
                Result.failure(Exception("No se pudo guardar el issue localmente"))
            }
        }
    }

    override suspend fun updateIssue(issue: Issue): Result<Issue> = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val updatedResult = executeAuthenticated { token ->
                KinetyApiClient.updateIssue(baseUrl, token, issue)
            }
            return@withContext updatedResult.fold(
                onSuccess = { remote ->
                    var finalIssue = remote.copy(
                        projectName = remote.projectName.ifBlank { issue.projectName },
                        projectKey = remote.projectKey.ifBlank { issue.projectKey }
                    )
                    val token = getActiveBearerToken()
                    if (!token.isNullOrBlank()) {
                        val withLabels = KinetyApiClient.setIssueLabels(
                            baseUrl,
                            token,
                            finalIssue.id,
                            issue.labels.map { it.id }
                        ).getOrNull()
                        if (withLabels != null) {
                            finalIssue = withLabels.copy(
                                projectName = finalIssue.projectName,
                                projectKey = finalIssue.projectKey
                            )
                        }
                    }
                    dbHelper.insertIssue(finalIssue)
                    refreshProjects()
                    refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
                    Result.success(finalIssue)
                },
                onFailure = { Result.failure(it) }
            )
        } else {
            val success = dbHelper.updateIssue(issue)
            if (success) {
                refreshProjects()
                refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
                Result.success(issue)
            } else {
                Result.failure(Exception("No se pudo actualizar el issue"))
            }
        }
    }

    override suspend fun updateIssueStatus(issueId: String, newStatus: IssueStatus): Boolean = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val res = executeAuthenticated { token ->
                KinetyApiClient.updateIssueStatus(baseUrl, token, issueId, newStatus)
            }
            if (res.isFailure && isNetworkError(res.exceptionOrNull())) {
                dbHelper.enqueuePendingOp("PATCH_ISSUE", issueId, JSONObject().put("status", newStatus.rawValue).toString())
                refreshPendingCount()
            }
        }
        val success = dbHelper.updateIssueStatus(issueId, newStatus)
        if (success) {
            refreshProjects()
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
        }
        success
    }

    override suspend fun updateIssuePriority(issueId: String, priority: IssuePriority): Result<Issue> = withContext(ioDispatcher) {
        val local = dbHelper.getIssueById(issueId)
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
                ?: return@withContext Result.failure(Exception("Sesión expirada"))
            val res = KinetyApiClient.patchIssueFields(baseUrl, token, issueId, JSONObject().put("priority", priority.rawValue))
            return@withContext res.onSuccess { updated ->
                dbHelper.insertIssue(updated)
                refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
            }
        }
        if (local != null) {
            val updated = local.copy(priority = priority)
            dbHelper.updateIssue(updated)
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
            Result.success(updated)
        } else Result.failure(Exception("Issue no encontrada"))
    }

    override suspend fun updateIssueAssignee(issueId: String, assignee: User?): Result<Issue> = withContext(ioDispatcher) {
        val local = dbHelper.getIssueById(issueId)
        if (isRemoteMode()) {
            val payload = JSONObject().apply {
                if (assignee != null && assignee.id.isNotBlank()) {
                    put("assignee_id", assignee.id)
                } else {
                    put("assignee_id", JSONObject.NULL)
                }
            }
            val res = executeAuthenticated { token ->
                KinetyApiClient.patchIssueFields(baseUrl, token, issueId, payload)
            }
            return@withContext res.onSuccess { updated ->
                dbHelper.insertIssue(updated)
                refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
            }
        }
        if (local != null) {
            val updated = local.copy(
                assigneeId = assignee?.id,
                assigneeName = assignee?.name,
                assigneeEmail = assignee?.email
            )
            dbHelper.updateIssue(updated)
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
            Result.success(updated)
        } else Result.failure(Exception("Issue no encontrada"))
    }

    override suspend fun updateIssueDueDate(issueId: String, dueDate: String?): Result<Issue> = withContext(ioDispatcher) {
        val local = dbHelper.getIssueById(issueId)
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
                ?: return@withContext Result.failure(Exception("Sesión expirada"))
            val payload = JSONObject().apply {
                if (!dueDate.isNullOrBlank()) put("due_date", dueDate) else put("due_date", JSONObject.NULL)
            }
            val res = KinetyApiClient.patchIssueFields(baseUrl, token, issueId, payload)
            return@withContext res.onSuccess { updated ->
                dbHelper.insertIssue(updated)
                refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
            }
        }
        if (local != null) {
            val updated = local.copy(dueDate = dueDate)
            dbHelper.updateIssue(updated)
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
            Result.success(updated)
        } else Result.failure(Exception("Issue no encontrada"))
    }

    override suspend fun updateIssueReview(issueId: String, reviewed: Boolean, reviewNotes: String): Result<Issue> = withContext(ioDispatcher) {
        val local = dbHelper.getIssueById(issueId)
        if (isRemoteMode()) {
            val token = getActiveBearerToken()
                ?: return@withContext Result.failure(Exception("Sesión expirada"))
            val payload = JSONObject()
                .put("reviewed", reviewed)
                .put("review_notes", reviewNotes)
            val res = KinetyApiClient.patchIssueFields(baseUrl, token, issueId, payload)
            return@withContext res.onSuccess { updated ->
                dbHelper.insertIssue(updated)
                refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
            }
        }
        if (local != null) {
            val updated = local.copy(reviewed = reviewed, reviewNotes = reviewNotes)
            dbHelper.updateIssue(updated)
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
            Result.success(updated)
        } else Result.failure(Exception("Issue no encontrada"))
    }

    override suspend fun deleteIssue(id: String): Boolean = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val res = executeAuthenticated { token ->
                KinetyApiClient.deleteIssue(baseUrl, token, id)
            }
            if (res.isFailure && isNetworkError(res.exceptionOrNull())) {
                dbHelper.enqueuePendingOp("DELETE_ISSUE", id, "{}")
                refreshPendingCount()
            }
        }
        val success = dbHelper.deleteIssue(id)
        if (success) {
            refreshProjects()
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
        }
        success
    }

    // ==========================================
    // ISSUE RICH RELATIONS
    // ==========================================
    override suspend fun getGoalsForProject(projectId: String): List<IssueGoal> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext emptyList()
        val token = getActiveBearerToken() ?: return@withContext emptyList()
        KinetyApiClient.listProjectGoals(baseUrl, token, projectId).getOrDefault(emptyList())
    }

    override suspend fun createGoal(
        projectId: String,
        name: String,
        description: String,
        color: String,
        status: String,
        targetDate: String?
    ): Result<IssueGoal> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        executeAuthenticated { token ->
            KinetyApiClient.createGoal(baseUrl, token, projectId, name, description, color, status, targetDate)
        }
    }

    override suspend fun updateGoal(
        goalId: String,
        name: String,
        description: String,
        color: String,
        status: String,
        targetDate: String?
    ): Result<IssueGoal> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        executeAuthenticated { token ->
            KinetyApiClient.updateGoal(baseUrl, token, goalId, name, description, color, status, targetDate)
        }
    }

    override suspend fun deleteGoal(goalId: String): Result<Unit> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        executeAuthenticated { token ->
            KinetyApiClient.deleteGoal(baseUrl, token, goalId)
        }
    }

    override suspend fun getLabelsForProject(projectId: String): List<IssueLabel> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext emptyList()
        val token = getActiveBearerToken() ?: return@withContext emptyList()
        KinetyApiClient.listProjectLabels(baseUrl, token, projectId).getOrDefault(emptyList())
    }

    override suspend fun createProjectLabel(projectId: String, name: String, color: String): Result<IssueLabel> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.createProjectLabel(baseUrl, token, projectId, name, color)
    }

    override suspend fun setIssueLabels(issueId: String, labelIds: List<String>): Result<Issue> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.setIssueLabels(baseUrl, token, issueId, labelIds).onSuccess {
            dbHelper.insertIssue(it)
        }
    }

    override suspend fun createSubtask(parentIssueId: String, title: String): Result<Issue> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.createSubtask(baseUrl, token, parentIssueId, title).onSuccess { created ->
            dbHelper.insertIssue(created)
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
        }
    }

    override suspend fun setIssueParent(issueId: String, parentId: String?): Result<Issue> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.setIssueParent(baseUrl, token, issueId, parentId).onSuccess {
            dbHelper.insertIssue(it)
        }
    }

    override suspend fun addIssueDependency(issueId: String, otherIssueId: String, relation: String): Result<Issue> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.addIssueDependency(baseUrl, token, issueId, otherIssueId, relation)
    }

    override suspend fun removeIssueDependency(issueId: String, otherIssueId: String): Result<Issue> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.removeIssueDependency(baseUrl, token, issueId, otherIssueId)
    }

    override suspend fun getIssueComments(issueId: String): List<IssueComment> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext emptyList()
        val token = getActiveBearerToken() ?: return@withContext emptyList()
        KinetyApiClient.listIssueComments(baseUrl, token, issueId).getOrDefault(emptyList())
    }

    override suspend fun createIssueComment(issueId: String, body: String): Result<IssueComment> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.createIssueComment(baseUrl, token, issueId, body)
    }

    override suspend fun deleteIssueComment(commentId: String): Result<Unit> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.deleteIssueComment(baseUrl, token, commentId)
    }

    override suspend fun toggleIssueCommentReaction(issueId: String, commentId: String, emoji: String): Result<Unit> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.toggleIssueCommentReaction(baseUrl, token, issueId, commentId, emoji)
    }

    override suspend fun uploadIssueAttachment(
        issueId: String,
        filename: String,
        contentType: String,
        bytes: ByteArray
    ): Result<IssueAttachment> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.uploadIssueAttachment(baseUrl, token, issueId, filename, contentType, bytes)
    }

    override suspend fun deleteAttachment(attachmentId: String): Result<Unit> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.deleteAttachment(baseUrl, token, attachmentId)
    }

    override suspend fun getIssueVersions(issueId: String): List<IssueVersion> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext emptyList()
        val token = getActiveBearerToken() ?: return@withContext emptyList()
        KinetyApiClient.listIssueVersions(baseUrl, token, issueId).getOrDefault(emptyList())
    }

    override suspend fun restoreIssueVersion(issueId: String, versionId: String): Result<Issue> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Disponible con cuenta Kinety Cloud"))
        val token = getActiveBearerToken() ?: return@withContext Result.failure(Exception("Sesión expirada"))
        KinetyApiClient.restoreIssueVersion(baseUrl, token, issueId, versionId).onSuccess {
            dbHelper.insertIssue(it)
            refreshIssues(currentStatusFilter, currentProjectFilter, currentSearchQuery)
        }
    }

    override suspend fun getProjectById(id: String): Project? = withContext(ioDispatcher) {
        dbHelper.getProjectById(id)
    }

    override suspend fun createProject(project: Project): Boolean = withContext(ioDispatcher) {
        val wsId = _activeWorkspaceFlow.value?.id
        val toSave = if (isRemoteMode()) {
            val res = executeAuthenticated { token -> KinetyApiClient.createProject(baseUrl, token, wsId, project) }
            res.getOrElse { err ->
                if (isNetworkError(err)) {
                    val payload = JSONObject().apply {
                        if (!wsId.isNullOrBlank()) put("workspace_id", wsId)
                        put("name", project.name)
                        put("key", project.key)
                        put("description", project.description)
                        put("color", project.color)
                        put("icon", project.icon)
                    }
                    dbHelper.enqueuePendingOp("CREATE_PROJECT", project.id, payload.toString())
                    refreshPendingCount()
                    project
                } else {
                    return@withContext false
                }
            }
        } else project

        val success = dbHelper.insertProject(toSave)
        if (success) refreshProjects()
        success
    }

    override suspend fun updateProject(project: Project): Boolean = withContext(ioDispatcher) {
        val toSave = if (isRemoteMode()) {
            val res = executeAuthenticated { token -> KinetyApiClient.updateProject(baseUrl, token, project) }
            res.getOrElse { err ->
                if (isNetworkError(err)) {
                    val payload = JSONObject().apply {
                        put("name", project.name)
                        put("key", project.key)
                        put("description", project.description)
                        put("color", project.color)
                        put("icon", project.icon)
                    }
                    dbHelper.enqueuePendingOp("UPDATE_PROJECT", project.id, payload.toString())
                    refreshPendingCount()
                }
                project
            }
        } else project
        val success = dbHelper.updateProject(toSave)
        if (success) refreshProjects()
        success
    }

    override suspend fun deleteProject(id: String): Boolean = withContext(ioDispatcher) {
        if (isRemoteMode()) {
            val res = executeAuthenticated { token -> KinetyApiClient.deleteProject(baseUrl, token, id) }
            if (res.isFailure && isNetworkError(res.exceptionOrNull())) {
                dbHelper.enqueuePendingOp("DELETE_PROJECT", id, "{}")
                refreshPendingCount()
            }
        }
        val success = dbHelper.deleteProject(id)
        if (success) refreshAll()
        success
    }

    override suspend fun getMembersForProject(projectId: String, forceRefresh: Boolean): List<User> = withContext(ioDispatcher) {
        if (!forceRefresh) {
            projectMembersCache[projectId]?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
        }
        val merged = linkedMapOf<String, User>()

        // Always include the currently logged-in user first so self-assignment always works
        val meId = sessionManager.userIdFlow.first()
        val meName = sessionManager.userNameFlow.first()
        val meEmail = sessionManager.userEmailFlow.first()
        if (meId.isNotBlank()) {
            val displayName = meName.ifBlank { meEmail.ifBlank { "Yo" } }
            merged[meId] = User(
                id = meId,
                name = displayName,
                email = meEmail,
                initials = displayName.split(" ").take(2)
                    .mapNotNull { it.firstOrNull()?.uppercase() }
                    .joinToString("").ifEmpty { "U" },
                color = "#A33C59"
            )
        }

        if (isRemoteMode()) {
            val token = getActiveBearerToken()
            if (!token.isNullOrBlank()) {
                val projMembers = KinetyApiClient.listProjectMembers(baseUrl, token, projectId).getOrDefault(emptyList())
                projMembers.forEach { merged[it.id] = it }

                val wsId = _activeWorkspaceFlow.value?.id
                if (!wsId.isNullOrBlank()) {
                    val wsMembers = KinetyApiClient.listWorkspaceMembers(baseUrl, token, wsId).getOrDefault(emptyList())
                    wsMembers.forEach { if (it.id !in merged) merged[it.id] = it }
                }
            }
        }

        val result = merged.values.toList()
        if (result.isNotEmpty()) {
            projectMembersCache[projectId] = result
        }
        result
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
        val res = executeAuthenticated { token ->
            KinetyApiClient.listNotifications(baseUrl, token)
        }
        val list = res.getOrNull()
        if (list != null) {
            dbHelper.replaceNotifications(list)
            _notificationsFlow.value = list
            _unreadCountFlow.value = list.count { !it.read && !it.archived }
            dispatchNativeAlertsIfNeeded(list)
        } else {
            val cached = dbHelper.getNotifications()
            _notificationsFlow.value = cached
            _unreadCountFlow.value = cached.count { !it.read && !it.archived }
        }
    }

    private suspend fun dispatchNativeAlertsIfNeeded(notifications: List<KinetyNotification>) {
        if (!sessionManager.notificationsEnabledFlow.first()) return
        val unread = notifications.filter { !it.read && !it.archived }
        val seeded = sessionManager.notifiedIdsSeededFlow.first()
        if (!seeded) {
            sessionManager.markNotifiedIds(unread.map { it.id }, markSeeded = true)
            return
        }
        val alreadyNotified = sessionManager.notifiedIdsFlow.first()
        val fresh = unread.filter { it.id !in alreadyNotified }
        if (fresh.isNotEmpty()) {
            fresh.filter { notificationBridge.shouldPushAlert(it) }
                .take(5)
                .forEach { notif ->
                    notificationBridge.showNotification(notif)
                }
            sessionManager.markNotifiedIds(fresh.map { it.id }, markSeeded = true)
        }
    }

    override suspend fun markNotificationRead(id: String) = withContext(ioDispatcher) {
        val updated = _notificationsFlow.value.map { if (it.id == id) it.copy(read = true) else it }
        _notificationsFlow.value = updated
        _unreadCountFlow.value = updated.count { !it.read && !it.archived }
        dbHelper.replaceNotifications(updated)
        if (isRemoteMode()) {
            val res = executeAuthenticated { token -> KinetyApiClient.markNotificationRead(baseUrl, token, id) }
            if (res.isFailure && isNetworkError(res.exceptionOrNull())) {
                dbHelper.enqueuePendingOp("NOTIF_READ", id, "{}")
                refreshPendingCount()
            }
        }
    }

    override suspend fun markAllNotificationsRead() = withContext(ioDispatcher) {
        val updated = _notificationsFlow.value.map { it.copy(read = true) }
        _notificationsFlow.value = updated
        _unreadCountFlow.value = 0
        dbHelper.replaceNotifications(updated)
        if (isRemoteMode()) {
            val res = executeAuthenticated { token -> KinetyApiClient.markAllNotificationsRead(baseUrl, token) }
            if (res.isFailure && isNetworkError(res.exceptionOrNull())) {
                dbHelper.enqueuePendingOp("NOTIF_READ_ALL", "all", "{}")
                refreshPendingCount()
            }
        }
    }

    override suspend fun archiveNotification(id: String, archived: Boolean) = withContext(ioDispatcher) {
        val updated = _notificationsFlow.value.map { if (it.id == id) it.copy(archived = archived) else it }
        _notificationsFlow.value = updated
        _unreadCountFlow.value = updated.count { !it.read && !it.archived }
        dbHelper.replaceNotifications(updated)
        if (isRemoteMode()) {
            val res = executeAuthenticated { token -> KinetyApiClient.archiveNotification(baseUrl, token, id, archived) }
            if (res.isFailure && isNetworkError(res.exceptionOrNull())) {
                dbHelper.enqueuePendingOp("NOTIF_ARCHIVE", id, JSONObject().put("archived", archived).toString())
                refreshPendingCount()
            }
        }
    }

    // ==========================================
    // CARION AI AGENT
    // ==========================================
    override suspend fun refreshAgentPreferences() = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext
        executeAuthenticated { token ->
            KinetyApiClient.getAgentAutoMode(baseUrl, token)
        }.onSuccess { enabled ->
            _agentAutoModeFlow.value = enabled
        }
    }

    override suspend fun setAgentAutoMode(enabled: Boolean): Result<Boolean> = withContext(ioDispatcher) {
        if (!isRemoteMode()) {
            return@withContext Result.failure(Exception("Requiere iniciar sesión en Kinety Cloud."))
        }
        val prev = _agentAutoModeFlow.value
        _agentAutoModeFlow.value = enabled
        val result = executeAuthenticated { token ->
            KinetyApiClient.setAgentAutoMode(baseUrl, token, enabled)
        }
        result.onSuccess { confirmed ->
            _agentAutoModeFlow.value = confirmed
        }.onFailure {
            _agentAutoModeFlow.value = prev
        }
        result
    }

    override suspend fun refreshAgentChats(workspaceId: String?) = withContext(ioDispatcher) {
        val targetWsId = workspaceId ?: _activeWorkspaceFlow.value?.id
        if (!isRemoteMode() || targetWsId.isNullOrBlank()) return@withContext
        refreshAgentPreferences()
        val chats = executeAuthenticated { token ->
            KinetyApiClient.listAgentChats(baseUrl, token, targetWsId)
        }.getOrDefault(emptyList())
        _agentChatsFlow.value = chats
        if (_activeChatIdFlow.value == null && chats.isNotEmpty()) {
            selectAgentChat(chats.first().id)
        }
    }

    override suspend fun selectAgentChat(chatId: String) = withContext(ioDispatcher) {
        _activeChatIdFlow.value = chatId
        if (!isRemoteMode()) return@withContext
        val actions = executeAuthenticated { token ->
            KinetyApiClient.listChatActions(baseUrl, token, chatId)
        }.getOrDefault(emptyList())
        _aiActionsFlow.value = actions
    }

    override suspend fun deleteAgentChat(chatId: String): Result<Unit> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext Result.failure(Exception("Requiere Kinety Cloud"))
        val res = executeAuthenticated { token ->
            KinetyApiClient.deleteAgentChat(baseUrl, token, chatId)
        }
        res.onSuccess {
            val remaining = _agentChatsFlow.value.filterNot { it.id == chatId }
            _agentChatsFlow.value = remaining
            if (_activeChatIdFlow.value == chatId) {
                val next = remaining.firstOrNull()
                if (next != null) {
                    selectAgentChat(next.id)
                } else {
                    _activeChatIdFlow.value = null
                    _aiActionsFlow.value = emptyList()
                }
            }
        }
        res
    }

    override suspend fun startNewAgentChat() = withContext(ioDispatcher) {
        _activeChatIdFlow.value = null
        _aiActionsFlow.value = emptyList()
    }

    override suspend fun sendCarionPrompt(
        prompt: String,
        imagesData: List<String>,
        uiContext: AgentUIContext?
    ): Result<AIAction> = withContext(ioDispatcher) {
        if (!isRemoteMode()) {
            return@withContext Result.failure(
                Exception("Carion AI requiere iniciar sesión con tu cuenta de Kinety (Clerk o PAT).")
            )
        }
        val wsId = _activeWorkspaceFlow.value?.id
            ?: return@withContext Result.failure(Exception("No hay un workspace activo seleccionado."))

        _agentBusyFlow.value = true
        try {
            var chatId = _activeChatIdFlow.value
            if (chatId.isNullOrBlank()) {
                val titleSeed = prompt.ifBlank { "Análisis de imagen" }.take(40)
                val created = executeAuthenticated { token ->
                    KinetyApiClient.createAgentChat(baseUrl, token, wsId, titleSeed)
                }.getOrNull()
                if (created != null) {
                    chatId = created.id
                    _activeChatIdFlow.value = chatId
                    _agentChatsFlow.value = listOf(created) + _agentChatsFlow.value
                }
            }
            val result = executeAuthenticated { token ->
                KinetyApiClient.agentPreview(baseUrl, token, wsId, chatId, prompt, imagesData, uiContext)
            }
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
        _agentBusyFlow.value = true
        try {
            val result = executeAuthenticated { token ->
                KinetyApiClient.agentConfirm(baseUrl, token, actionId)
            }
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
        val result = executeAuthenticated { token ->
            KinetyApiClient.agentCancel(baseUrl, token, actionId)
        }
        result.onSuccess { updated ->
            _aiActionsFlow.value = _aiActionsFlow.value.map { if (it.id == actionId) updated else it }
        }
        result
    }

    override suspend fun restoreCarionAction(actionId: String): Result<AIAction> = withContext(ioDispatcher) {
        _agentBusyFlow.value = true
        try {
            val result = executeAuthenticated { token ->
                KinetyApiClient.agentRestore(baseUrl, token, actionId)
            }
            result.onSuccess { updated ->
                _aiActionsFlow.value = _aiActionsFlow.value.map { if (it.id == actionId) updated else it }
                refreshAll()
            }
            result
        } finally {
            _agentBusyFlow.value = false
        }
    }

    override suspend fun rateCarionAction(actionId: String, rating: Int): Result<Unit> = withContext(ioDispatcher) {
        _aiActionsFlow.value = _aiActionsFlow.value.map {
            if (it.id == actionId) it.copy(userRating = rating) else it
        }
        executeAuthenticated { token ->
            KinetyApiClient.rateAgentAction(baseUrl, token, actionId, rating)
        }
    }

    // -------------------------------------------------------------------------
    // Remote Review (Live Collaborative Sessions Web <-> Mobile)
    // -------------------------------------------------------------------------

    private fun requireActiveWorkspaceId(): String {
        return _activeWorkspaceFlow.value?.id
            ?: _workspacesFlow.value.firstOrNull()?.id
            ?: throw IllegalStateException("Selecciona un workspace primero")
    }

    override suspend fun listReviewSessions(): Result<List<ReviewSession>> = withContext(ioDispatcher) {
        if (!isRemoteMode()) {
            return@withContext Result.failure(IllegalStateException("Inicia sesión con tu servidor Kinety para usar Remote Review"))
        }
        val wsId = runCatching { requireActiveWorkspaceId() }.getOrElse { return@withContext Result.failure(it) }
        executeAuthenticated { token ->
            RemoteReviewApiClient.listWorkspaceReviewSessions(baseUrl, token, wsId)
        }
    }

    override suspend fun getReviewSession(idOrCode: String): Result<ReviewSession> = withContext(ioDispatcher) {
        if (!isRemoteMode()) {
            return@withContext Result.failure(IllegalStateException("Inicia sesión con tu servidor Kinety para usar Remote Review"))
        }
        val wsId = runCatching { requireActiveWorkspaceId() }.getOrElse { return@withContext Result.failure(it) }
        executeAuthenticated { token ->
            RemoteReviewApiClient.getWorkspaceReviewSession(baseUrl, token, wsId, idOrCode)
        }
    }

    override suspend fun addReviewSessionItem(
        sessionId: String,
        tag: String,
        selector: String,
        text: String,
        htmlSnippet: String,
        note: String,
        severity: ReviewSeverity,
        boundsJson: String?,
        screenshotPngBytes: ByteArray?
    ): Result<ReviewSessionItem> = withContext(ioDispatcher) {
        val wsId = runCatching { requireActiveWorkspaceId() }.getOrElse { return@withContext Result.failure(it) }
        val authorName = sessionManager.userNameFlow.first()
        executeAuthenticated { token ->
            RemoteReviewApiClient.addReviewSessionItem(
                baseUrl = baseUrl,
                token = token,
                workspaceId = wsId,
                sessionId = sessionId,
                tag = tag,
                selector = selector,
                text = text,
                htmlSnippet = htmlSnippet,
                note = note,
                severity = severity,
                boundsJson = boundsJson,
                authorName = authorName,
                screenshotPngBytes = screenshotPngBytes
            )
        }
    }

    override suspend fun removeReviewSessionItem(sessionId: String, itemId: String): Result<Unit> = withContext(ioDispatcher) {
        val wsId = runCatching { requireActiveWorkspaceId() }.getOrElse { return@withContext Result.failure(it) }
        executeAuthenticated { token ->
            RemoteReviewApiClient.removeReviewSessionItem(baseUrl, token, wsId, sessionId, itemId)
        }
    }

    override suspend fun finalizeReviewSession(sessionId: String): Result<ReviewFinalizeResult> = withContext(ioDispatcher) {
        val wsId = runCatching { requireActiveWorkspaceId() }.getOrElse { return@withContext Result.failure(it) }
        executeAuthenticated { token ->
            RemoteReviewApiClient.finalizeReviewSession(baseUrl, token, wsId, sessionId)
        }
    }

    override suspend fun sendReviewSessionSignal(
        sessionId: String,
        type: String,
        senderId: String,
        targetId: String?,
        payloadJson: String?
    ): Result<ReviewSignalResponse> = withContext(ioDispatcher) {
        val wsId = runCatching { requireActiveWorkspaceId() }.getOrElse { return@withContext Result.failure(it) }
        val authorName = sessionManager.userNameFlow.first()
        val payloadObj = payloadJson?.takeIf { it.isNotBlank() }?.let {
            runCatching { JSONObject(it) }.getOrNull()
        }
        executeAuthenticated { token ->
            RemoteReviewApiClient.sendReviewSignal(
                baseUrl = baseUrl,
                token = token,
                workspaceId = wsId,
                sessionId = sessionId,
                type = type,
                senderId = senderId,
                targetId = targetId,
                name = authorName,
                payload = payloadObj
            )
        }
    }

    override suspend fun streamReviewSession(
        sessionId: String,
        peerId: String,
        onEvent: (ReviewStreamEvent) -> Unit
    ) = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext
        val wsId = runCatching { requireActiveWorkspaceId() }.getOrNull() ?: return@withContext
        val token = getActiveBearerToken(forceRefresh = false) ?: return@withContext
        try {
            RemoteReviewApiClient.streamReviewSession(
                baseUrl = baseUrl,
                token = token,
                workspaceId = wsId,
                sessionId = sessionId,
                peerId = peerId,
                onEvent = onEvent
            )
        } catch (e: KinetyHttpException) {
            if (e.code == 401) {
                val refreshed = getActiveBearerToken(forceRefresh = true) ?: throw e
                RemoteReviewApiClient.streamReviewSession(
                    baseUrl = baseUrl,
                    token = refreshed,
                    workspaceId = wsId,
                    sessionId = sessionId,
                    peerId = peerId,
                    onEvent = onEvent
                )
            } else {
                throw e
            }
        }
    }

    override suspend fun downloadReviewItemScreenshot(sessionId: String, itemId: String): Result<ByteArray> = withContext(ioDispatcher) {
        val wsId = runCatching { requireActiveWorkspaceId() }.getOrElse { return@withContext Result.failure(it) }
        executeAuthenticated { token ->
            RemoteReviewApiClient.downloadItemScreenshot(baseUrl, token, wsId, sessionId, itemId)
        }
    }

    override suspend fun promoteReviewTicketToIssue(
        appId: String,
        ticketId: String,
        projectId: String,
        priority: String?
    ): Result<Pair<String, String>> = withContext(ioDispatcher) {
        val result = executeAuthenticated { token ->
            RemoteReviewApiClient.promoteTicketToIssue(
                baseUrl = baseUrl,
                token = token,
                appId = appId,
                ticketId = ticketId,
                projectId = projectId,
                priority = priority
            )
        }
        if (result.isSuccess) {
            refreshIssues()
        }
        result
    }

    // -------------------------------------------------------------------------
    // Soporte (tickets)
    // -------------------------------------------------------------------------

    private var ticketAppsCache: Pair<String, List<TicketApp>>? = null

    private suspend fun ticketApps(wsId: String, forceRefresh: Boolean): Result<List<TicketApp>> {
        ticketAppsCache?.let { (cachedWs, apps) -> if (!forceRefresh && cachedWs == wsId) return Result.success(apps) }
        val res = executeAuthenticated { token -> TicketsApiClient.listApps(baseUrl, token, wsId) }
        res.getOrNull()?.let { ticketAppsCache = wsId to it }
        return res
    }

    private fun ticketsOfflineError(): Result<Nothing> =
        Result.failure(IllegalStateException("Inicia sesión con tu servidor Kinety para ver los tickets"))

    override suspend fun listTickets(inbox: TicketInbox, search: String?): Result<TicketPage> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext ticketsOfflineError()
        val wsId = runCatching { requireActiveWorkspaceId() }.getOrElse { return@withContext Result.failure(it) }
        val apps = ticketApps(wsId, forceRefresh = true).getOrElse { return@withContext Result.failure(it) }
            .filter { it.isActive }
        if (apps.isEmpty()) return@withContext Result.success(TicketPage(emptyList(), 0))
        val query = inbox.toQuery().copy(search = search)
        val results = coroutineScope {
            apps.map { app ->
                async {
                    app to executeAuthenticated { token -> TicketsApiClient.listTickets(baseUrl, token, app.id, query) }
                }
            }.map { it.await() }
        }
        // Si todas las apps fallan, se muestra el error; si solo algunas, se muestran las que respondieron.
        if (results.all { it.second.isFailure }) {
            return@withContext Result.failure(results.first().second.exceptionOrNull() ?: IllegalStateException("No se pudieron cargar los tickets"))
        }
        val merged = results.flatMap { (app, res) ->
            res.getOrNull()?.tickets.orEmpty().map { it.copy(appName = app.name) }
        }.sortedByDescending { TicketText.parseMillis(it.updatedAt) ?: 0L }
        Result.success(TicketPage(merged, results.sumOf { it.second.getOrNull()?.total ?: 0 }))
    }

    override suspend fun getTicket(ticketId: String, appId: String?): Result<Ticket> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext ticketsOfflineError()
        val byApp = !appId.isNullOrBlank() && !ticketId.startsWith("tkt_")
        val res = executeAuthenticated { token ->
            if (byApp) TicketsApiClient.getTicket(baseUrl, token, appId!!, ticketId)
            else TicketsApiClient.resolveTicket(baseUrl, token, ticketId)
        }
        res.map { ticket ->
            val name = ticketAppsCache?.second?.firstOrNull { it.id == ticket.appId }?.name
            if (ticket.appName.isBlank() && name != null) ticket.copy(appName = name) else ticket
        }
    }

    override suspend fun updateTicket(
        ticket: Ticket,
        status: String?,
        severity: String?,
        assigneeId: String?,
        rejectionReason: String?
    ): Result<Ticket> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext ticketsOfflineError()
        // El PATCH devuelve solo el ticket plano: se conservan mensajes, adjuntos y app del detalle.
        executeAuthenticated { token ->
            TicketsApiClient.updateTicket(baseUrl, token, ticket.appId, ticket.id, status, severity, assigneeId, rejectionReason)
        }.map { updated ->
            updated.copy(
                appName = ticket.appName,
                messages = ticket.messages,
                attachments = ticket.attachments,
                promotedIssue = updated.promotedIssue ?: ticket.promotedIssue
            )
        }
    }

    override suspend fun replyToTicket(ticket: Ticket, content: String): Result<TicketMessage> = withContext(ioDispatcher) {
        if (!isRemoteMode()) return@withContext ticketsOfflineError()
        executeAuthenticated { token -> TicketsApiClient.replyToTicket(baseUrl, token, ticket.appId, ticket.id, content) }
    }
}
