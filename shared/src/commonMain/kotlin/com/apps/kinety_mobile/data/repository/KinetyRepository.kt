package com.apps.kinety_mobile.data.repository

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
import com.apps.kinety_mobile.data.model.IssueVersion
import com.apps.kinety_mobile.data.model.KinetyNotification
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.model.ReviewFinalizeResult
import com.apps.kinety_mobile.data.model.ReviewSession
import com.apps.kinety_mobile.data.model.Ticket
import com.apps.kinety_mobile.data.model.TicketInbox
import com.apps.kinety_mobile.data.model.TicketMessage
import com.apps.kinety_mobile.data.model.TicketPage
import com.apps.kinety_mobile.data.model.ReviewSessionItem
import com.apps.kinety_mobile.data.model.ReviewSeverity
import com.apps.kinety_mobile.data.model.ReviewSignalResponse
import com.apps.kinety_mobile.data.model.ReviewStreamEvent
import com.apps.kinety_mobile.data.model.User
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.data.model.WorkspaceInvitation
import com.apps.kinety_mobile.data.remote.ClerkAuthOutcome
import com.apps.kinety_mobile.data.remote.ClerkOAuthStart
import com.apps.kinety_mobile.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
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
    val pendingInvitationsFlow: StateFlow<List<WorkspaceInvitation>>
    val initialWorkspaceSyncDoneFlow: StateFlow<Boolean>
    val notificationsFlow: StateFlow<List<KinetyNotification>>
    val unreadCountFlow: StateFlow<Int>
    val agentChatsFlow: StateFlow<List<AgentChat>>
    val activeChatIdFlow: StateFlow<String?>
    val aiActionsFlow: StateFlow<List<AIAction>>
    val agentBusyFlow: StateFlow<Boolean>
    val agentAutoModeFlow: StateFlow<Boolean>
    val isSyncingFlow: StateFlow<Boolean>
    val isLoadingIssuesFlow: StateFlow<Boolean>
    val isOnlineFlow: StateFlow<Boolean>
    val pendingOpsCountFlow: StateFlow<Int>
    val sessionExpiredFlow: SharedFlow<String>

    // Session & preferences streams
    val themeModeFlow: Flow<AppThemeMode>
    val hapticsEnabledFlow: Flow<Boolean>
    val notificationsEnabledFlow: Flow<Boolean>
    val isLoggedInFlow: Flow<Boolean>
    val rememberMeFlow: Flow<Boolean>
    val authModeFlow: Flow<AuthMode>
    val userNameFlow: Flow<String>
    val userEmailFlow: Flow<String>
    val userAvatarUrlFlow: Flow<String?>
    val userIdFlow: Flow<String>

    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setNotificationsEnabled(enabled: Boolean)
    fun sendTestNotification(): Boolean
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
    suspend fun validateSessionOnStartup(): Boolean
    suspend fun logout()

    // Sync, Workspaces, Projects, Issues, Modules & Members
    suspend fun refreshAll()
    suspend fun flushPendingOps()
    fun startRealtimeSync()
    fun stopRealtimeSync()
    suspend fun switchWorkspace(workspaceId: String)
    suspend fun createWorkspace(name: String, slug: String? = null): Result<Workspace>
    suspend fun refreshInvitations()
    suspend fun acceptInvitation(invitationId: String): Result<Unit>
    suspend fun rejectInvitation(invitationId: String): Result<Unit>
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
    /** Issues activas (no hechas ni canceladas) guardadas en el teléfono, sin tocar filtros ni red. Para el widget. */
    suspend fun getActiveIssuesSnapshot(limit: Int = 20): List<Issue>
    suspend fun getIssueById(id: String, forceRemote: Boolean = false): Issue?
    suspend fun createIssue(issue: Issue): Result<Issue>
    suspend fun updateIssue(issue: Issue): Result<Issue>
    suspend fun updateIssueStatus(issueId: String, newStatus: IssueStatus): Boolean
    suspend fun updateIssuePriority(issueId: String, priority: IssuePriority): Result<Issue>
    suspend fun updateIssueAssignee(issueId: String, assignee: User?): Result<Issue>
    suspend fun updateIssueDueDate(issueId: String, dueDate: String?): Result<Issue>
    suspend fun updateIssueReview(issueId: String, reviewed: Boolean, reviewNotes: String): Result<Issue>
    suspend fun deleteIssue(id: String): Boolean

    // Issue rich relations: Goals, Labels, Subtasks, Dependencies, Comments, Attachments, Versions
    suspend fun getGoalsForProject(projectId: String): List<IssueGoal>
    suspend fun createGoal(
        projectId: String,
        name: String,
        description: String,
        color: String,
        status: String,
        targetDate: String?
    ): Result<IssueGoal>
    suspend fun updateGoal(
        goalId: String,
        name: String,
        description: String,
        color: String,
        status: String,
        targetDate: String?
    ): Result<IssueGoal>
    suspend fun deleteGoal(goalId: String): Result<Unit>
    suspend fun getLabelsForProject(projectId: String): List<IssueLabel>
    suspend fun createProjectLabel(projectId: String, name: String, color: String): Result<IssueLabel>
    suspend fun setIssueLabels(issueId: String, labelIds: List<String>): Result<Issue>
    suspend fun createSubtask(parentIssueId: String, title: String): Result<Issue>
    suspend fun setIssueParent(issueId: String, parentId: String?): Result<Issue>
    suspend fun addIssueDependency(issueId: String, otherIssueId: String, relation: String): Result<Issue>
    suspend fun removeIssueDependency(issueId: String, otherIssueId: String): Result<Issue>
    suspend fun getIssueComments(issueId: String): List<IssueComment>
    suspend fun createIssueComment(issueId: String, body: String): Result<IssueComment>
    suspend fun deleteIssueComment(commentId: String): Result<Unit>
    suspend fun toggleIssueCommentReaction(issueId: String, commentId: String, emoji: String): Result<Unit>
    suspend fun uploadIssueAttachment(
        issueId: String,
        filename: String,
        contentType: String,
        bytes: ByteArray
    ): Result<IssueAttachment>
    suspend fun deleteAttachment(attachmentId: String): Result<Unit>
    suspend fun getIssueVersions(issueId: String): List<IssueVersion>
    suspend fun restoreIssueVersion(issueId: String, versionId: String): Result<Issue>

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
    suspend fun refreshAgentPreferences()
    suspend fun setAgentAutoMode(enabled: Boolean): Result<Boolean>
    suspend fun refreshAgentChats(workspaceId: String? = null)
    suspend fun selectAgentChat(chatId: String)
    suspend fun deleteAgentChat(chatId: String): Result<Unit>
    suspend fun startNewAgentChat()
    suspend fun sendCarionPrompt(
        prompt: String,
        imagesData: List<String> = emptyList(),
        uiContext: AgentUIContext? = null
    ): Result<AIAction>
    suspend fun confirmCarionAction(actionId: String): Result<AIAction>
    suspend fun cancelCarionAction(actionId: String): Result<AIAction>
    suspend fun restoreCarionAction(actionId: String): Result<AIAction>
    suspend fun rateCarionAction(actionId: String, rating: Int): Result<Unit>

    // Remote Review (Live Collaborative Sessions Web <-> Mobile)
    suspend fun listReviewSessions(): Result<List<ReviewSession>>
    suspend fun getReviewSession(idOrCode: String): Result<ReviewSession>
    suspend fun addReviewSessionItem(
        sessionId: String,
        tag: String,
        selector: String,
        text: String,
        htmlSnippet: String,
        note: String,
        severity: ReviewSeverity,
        boundsJson: String? = null,
        screenshotPngBytes: ByteArray? = null
    ): Result<ReviewSessionItem>
    suspend fun removeReviewSessionItem(sessionId: String, itemId: String): Result<Unit>
    suspend fun finalizeReviewSession(sessionId: String): Result<ReviewFinalizeResult>
    suspend fun sendReviewSessionSignal(
        sessionId: String,
        type: String,
        senderId: String,
        targetId: String? = null,
        payloadJson: String? = null
    ): Result<ReviewSignalResponse>
    suspend fun streamReviewSession(
        sessionId: String,
        peerId: String,
        onEvent: (ReviewStreamEvent) -> Unit
    )
    suspend fun downloadReviewItemScreenshot(sessionId: String, itemId: String): Result<ByteArray>
    suspend fun promoteReviewTicketToIssue(
        appId: String,
        ticketId: String,
        projectId: String,
        priority: String? = null
    ): Result<Pair<String, String>>

    // Soporte (tickets de las apps conectadas, igual que la web)
    suspend fun listTickets(inbox: TicketInbox, search: String? = null): Result<TicketPage>
    /** Con [appId] usa la ruta de la app; sin él (o con un `tkt_…`) el backend resuelve la app. */
    suspend fun getTicket(ticketId: String, appId: String? = null): Result<Ticket>
    suspend fun updateTicket(
        ticket: Ticket,
        status: String? = null,
        severity: String? = null,
        assigneeId: String? = null,
        rejectionReason: String? = null
    ): Result<Ticket>
    suspend fun replyToTicket(ticket: Ticket, content: String): Result<TicketMessage>
}
