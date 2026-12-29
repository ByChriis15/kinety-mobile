package com.apps.kinety_mobile

import com.apps.kinety_mobile.ui.theme.LocalHapticsEnabled
import androidx.savedstate.read
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.platform.ui.rememberNotificationPermissionState
import com.apps.kinety_mobile.platform.ui.supportsDeviceNotifications
import com.apps.kinety_mobile.ui.MainUiEvent
import com.apps.kinety_mobile.ui.MainViewModel
import com.apps.kinety_mobile.ui.components.CarionDrawer
import com.apps.kinety_mobile.ui.components.CreateWorkspaceDialog
import com.apps.kinety_mobile.ui.components.KinetyBottomNav
import com.apps.kinety_mobile.ui.components.MobileSectionsModal
import com.apps.kinety_mobile.ui.components.WorkspaceInvitationBanner
import com.apps.kinety_mobile.ui.navigation.Screen
import com.apps.kinety_mobile.ui.screens.auth.AuthRoute
import com.apps.kinety_mobile.ui.screens.feed.FeedRoute
import com.apps.kinety_mobile.ui.screens.inbox.InboxRoute
import com.apps.kinety_mobile.ui.screens.tickets.TicketDetailRoute
import com.apps.kinety_mobile.ui.screens.tickets.TicketsRoute
import com.apps.kinety_mobile.ui.components.markdown.LocalOpenTicket
import com.apps.kinety_mobile.ui.screens.issues.IssueDetailRoute
import com.apps.kinety_mobile.ui.screens.issues.UpsertIssueRoute
import com.apps.kinety_mobile.ui.screens.projects.ProjectDetailRoute
import com.apps.kinety_mobile.ui.screens.projects.ProjectsRoute
import com.apps.kinety_mobile.ui.screens.review.LiveReviewSessionRoute
import com.apps.kinety_mobile.ui.screens.review.ReviewHubRoute
import com.apps.kinety_mobile.ui.screens.settings.SettingsRoute
import com.apps.kinety_mobile.ui.screens.splash.SplashRoute
import com.apps.kinety_mobile.ui.theme.KinetyTheme
import com.apps.kinety_mobile.ui.theme.LocalReduceMotion
import com.apps.kinety_mobile.ui.navigation.KinetyNavTransitions

@Composable
fun KinetyApp() {
    val mainViewModel: MainViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        mainViewModel.onAppResumed()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        mainViewModel.onAppPaused()
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val globalSnackbarHostState = remember { SnackbarHostState() }
    var askedNotificationPermission by remember { mutableStateOf(false) }
    val (hasNotificationPermission, requestNotificationPermission) = rememberNotificationPermissionState()

    LaunchedEffect(uiState.isLoggedIn) {
        if (supportsDeviceNotifications &&
            uiState.isLoggedIn &&
            !askedNotificationPermission &&
            !hasNotificationPermission
        ) {
            askedNotificationPermission = true
            requestNotificationPermission()
        }
    }

    // Keep Carion AI aware of what screen/project/issue the user is currently viewing
    LaunchedEffect(navBackStackEntry) {
        val route = navBackStackEntry?.destination?.route.orEmpty()
        val args = navBackStackEntry?.arguments
        when {
            route.startsWith("issue_detail/") -> mainViewModel.updateUIContext(
                view = "issue",
                issueId = args?.read { getStringOrNull("issueId") }
            )
            route.startsWith("project_detail/") -> mainViewModel.updateUIContext(
                view = "project",
                projectId = args?.read { getStringOrNull("projectId") }
            )
            route == Screen.Projects.route -> mainViewModel.updateUIContext(view = "projects")
            route == Screen.RemoteReview.route -> mainViewModel.updateUIContext(view = "remote_review")
            route == Screen.Inbox.route -> mainViewModel.updateUIContext(view = "inbox")
            route == Screen.Settings.route -> mainViewModel.updateUIContext(view = "settings")
            else -> mainViewModel.updateUIContext(view = "feed")
        }
    }

    LaunchedEffect(Unit) {
        mainViewModel.events.collect { event ->
            when (event) {
                MainUiEvent.NavigateToAuth -> {
                    navController.navigate(Screen.Auth.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
                is MainUiEvent.ShowMessage -> {
                    globalSnackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    // Enlaces profundos (atajos del ícono, widget, enlaces web, notificaciones). Se consumen solo
    // con la sesión lista: durante el splash o el login quedan en cola hasta entrar.
    val readyForLinks = currentRoute != null &&
        currentRoute != Screen.Splash.route && currentRoute != Screen.Auth.route
    LaunchedEffect(readyForLinks) {
        if (!readyForLinks) return@LaunchedEffect
        DeepLinkBus.events.collect { link ->
            mainViewModel.closeSections()
            if (link !is DeepLink.Carion) mainViewModel.closeCarion()
            when (link) {
                is DeepLink.Issue -> {
                    link.notificationId?.let { mainViewModel.markNotificationRead(it) }
                    navController.navigate(Screen.IssueDetail.createRoute(link.id))
                }
                is DeepLink.Ticket -> {
                    link.notificationId?.let { mainViewModel.markNotificationRead(it) }
                    navController.navigate(Screen.TicketDetail.createRoute(link.id))
                }
                is DeepLink.NewIssue -> navController.navigate(Screen.UpsertIssue.createRoute(projectId = link.projectId))
                is DeepLink.Project -> {
                    val id = mainViewModel.resolveProjectId(link.idOrKey)
                    if (id != null) navController.navigate(Screen.ProjectDetail.createRoute(id))
                    else navController.navigate(Screen.Projects.route) { launchSingleTop = true }
                }
                is DeepLink.Inbox -> {
                    link.notificationId?.let { mainViewModel.markNotificationRead(it) }
                    navController.navigate(Screen.Inbox.route) {
                        popUpTo(Screen.Feed.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
                DeepLink.Carion -> mainViewModel.openCarion()
            }
        }
    }

    val showBottomBar = currentRoute in listOf(
        Screen.Inbox.route,
        Screen.Feed.route,
        Screen.Projects.route,
        Screen.Tickets.route,
        Screen.RemoteReview.route,
        Screen.Settings.route
    )

    fun navigateTopLevel(route: String) {
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(Screen.Feed.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    KinetyTheme(themeMode = uiState.themeMode) {
        val reduceMotion = LocalReduceMotion.current
        CompositionLocalProvider(LocalHapticsEnabled provides uiState.hapticsEnabled) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Screen.Splash.route,
                modifier = Modifier.fillMaxSize(),
                enterTransition = KinetyNavTransitions.enter(reduceMotion),
                exitTransition = KinetyNavTransitions.exit(reduceMotion),
                popEnterTransition = KinetyNavTransitions.popEnter(reduceMotion),
                popExitTransition = KinetyNavTransitions.popExit(reduceMotion)
            ) {
                composable(Screen.Splash.route) {
                    SplashRoute(
                        onNavigateToAuth = {
                            navController.navigate(Screen.Auth.route) {
                                popUpTo(Screen.Splash.route) { inclusive = true }
                            }
                        },
                        onNavigateToFeed = {
                            navController.navigate(Screen.Feed.route) {
                                popUpTo(Screen.Splash.route) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Screen.Auth.route) {
                    AuthRoute(
                        onAuthSuccess = {
                            navController.navigate(Screen.Feed.route) {
                                popUpTo(Screen.Auth.route) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Screen.Inbox.route) {
                    InboxRoute(
                        onOpenIssue = { issueId ->
                            navController.navigate(Screen.IssueDetail.createRoute(issueId))
                        },
                        onOpenTicket = { ticketId ->
                            navController.navigate(Screen.TicketDetail.createRoute(ticketId))
                        }
                    )
                }

                composable(Screen.Feed.route) {
                    FeedRoute(
                        onIssueClick = { issueId ->
                            navController.navigate(Screen.IssueDetail.createRoute(issueId))
                        },
                        onCreateIssueClick = { projectId ->
                            navController.navigate(Screen.UpsertIssue.createRoute(projectId = projectId))
                        }
                    )
                }

                composable(Screen.Projects.route) {
                    ProjectsRoute(
                        onProjectClick = { projectId ->
                            navController.navigate(Screen.ProjectDetail.createRoute(projectId))
                        },
                        onCreateIssueInProject = { projectId ->
                            navController.navigate(Screen.UpsertIssue.createRoute(projectId = projectId))
                        }
                    )
                }

                composable(
                    route = Screen.ProjectDetail.route,
                    arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                ) {
                    ProjectDetailRoute(
                        onBack = { navController.popBackStack() },
                        onIssueClick = { issueId ->
                            navController.navigate(Screen.IssueDetail.createRoute(issueId))
                        },
                        onCreateIssueClick = { projId ->
                            navController.navigate(Screen.UpsertIssue.createRoute(projectId = projId))
                        }
                    )
                }

                composable(
                    route = Screen.IssueDetail.route,
                    arguments = listOf(navArgument("issueId") { type = NavType.StringType })
                ) {
                    IssueDetailRoute(
                        onBack = { navController.popBackStack() },
                        onEdit = { id ->
                            navController.navigate(Screen.UpsertIssue.createRoute(issueId = id))
                        },
                        onOpenIssue = { targetId ->
                            navController.navigate(Screen.IssueDetail.createRoute(targetId))
                        },
                        workspaceSlug = uiState.activeWorkspace?.slug?.takeIf { it.isNotBlank() }
                    )
                }

                composable(
                    route = Screen.UpsertIssue.route,
                    arguments = listOf(
                        navArgument("issueId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                        navArgument("projectId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) {
                    UpsertIssueRoute(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }

                composable(Screen.Settings.route) {
                    SettingsRoute(
                        onLogout = {
                            navController.navigate(Screen.Auth.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Screen.Tickets.route) {
                    TicketsRoute(
                        onOpenTicket = { ticketId ->
                            navController.navigate(Screen.TicketDetail.createRoute(ticketId))
                        }
                    )
                }

                composable(
                    route = Screen.TicketDetail.route,
                    arguments = listOf(navArgument("ticketId") { type = NavType.StringType })
                ) {
                    TicketDetailRoute(
                        onBack = { navController.popBackStack() },
                        onOpenIssue = { issueId ->
                            navController.navigate(Screen.IssueDetail.createRoute(issueId))
                        }
                    )
                }

                composable(Screen.RemoteReview.route) {
                    ReviewHubRoute(
                        onOpenSession = { sessionId ->
                            navController.navigate(Screen.LiveReviewSession.createRoute(sessionId))
                        },
                        onOpenIssue = { issueId ->
                            navController.navigate(Screen.IssueDetail.createRoute(issueId))
                        }
                    )
                }

                composable(
                    route = Screen.LiveReviewSession.route,
                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType })
                ) {
                    LiveReviewSessionRoute(
                        onBack = { navController.popBackStack() },
                        onOpenIssue = { issueId ->
                            navController.navigate(Screen.IssueDetail.createRoute(issueId))
                        }
                    )
                }
            }

            // Floating Workspace Invitations Banner (mirrors Kinety Web's InvitationBanner)
            if (showBottomBar && uiState.pendingInvitations.isNotEmpty()) {
                WorkspaceInvitationBanner(
                    invitations = uiState.pendingInvitations,
                    processingInvitationId = uiState.processingInvitationId,
                    onAccept = mainViewModel::acceptInvitation,
                    onReject = mainViewModel::rejectInvitation,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }

            // Floating Sections Popover Menu + Workspace Switcher (Stateless child)
            if (showBottomBar) {
                MobileSectionsModal(
                    isOpen = uiState.isSectionsOpen,
                    currentRoute = currentRoute ?: Screen.Feed.route,
                    workspaces = uiState.workspaces,
                    activeWorkspace = uiState.activeWorkspace,
                    unreadCount = uiState.unreadCount,
                    myIssuesCount = uiState.myActiveIssuesCount,
                    onDismiss = mainViewModel::closeSections,
                    onSwitchWorkspace = mainViewModel::switchWorkspace,
                    onCreateWorkspace = mainViewModel::openCreateWorkspace,
                    onNavigate = { route -> navigateTopLevel(route) },
                    onNewIssue = { navController.navigate(Screen.UpsertIssue.createRoute()) },
                    onOpenCarion = mainViewModel::openCarion,
                    onLogout = mainViewModel::logout
                )
            }

            // Dual Floating Bottom Bar + Carion Bubble (Stateless child)
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                KinetyBottomNav(
                    currentRoute = currentRoute ?: Screen.Feed.route,
                    unreadCount = uiState.unreadCount,
                    myIssuesCount = uiState.myActiveIssuesCount,
                    isSectionsOpen = uiState.isSectionsOpen,
                    agentBusy = uiState.agentBusy,
                    hasPendingAgentAction = uiState.hasPendingAgentAction,
                    onNavigate = { route ->
                        mainViewModel.closeSections()
                        navigateTopLevel(route)
                    },
                    onToggleSections = mainViewModel::toggleSections,
                    onCarionClick = mainViewModel::openCarion
                )
            }

            // Carion AI Bottom Drawer (Stateless child - strict State Hoisting)
            if (uiState.isCarionOpen) {
                CompositionLocalProvider(
                    LocalOpenTicket provides { ticketId: String ->
                        mainViewModel.closeCarion()
                        navController.navigate(Screen.TicketDetail.createRoute(ticketId))
                    }
                ) {
                CarionDrawer(
                    actions = uiState.aiActions,
                    chats = uiState.agentChats,
                    activeChatId = uiState.activeChatId,
                    agentBusy = uiState.agentBusy,
                    agentAutoMode = uiState.agentAutoMode,
                    activeWorkspaceName = uiState.activeWorkspace?.name,
                    promptInput = uiState.carionPromptInput,
                    attachedImagesCount = uiState.carionAttachedImages.size,
                    errorMessage = uiState.carionErrorMessage,
                    onPromptChange = mainViewModel::onCarionPromptChange,
                    onAttachImage = mainViewModel::attachCarionImage,
                    onRemoveImage = mainViewModel::removeCarionImage,
                    onSendPrompt = { mainViewModel.sendCarionPrompt() },
                    onSelectSuggestion = { suggestion -> mainViewModel.sendCarionPrompt(suggestion) },
                    onConfirmAction = mainViewModel::confirmCarionAction,
                    onCancelAction = mainViewModel::cancelCarionAction,
                    onRestoreAction = mainViewModel::restoreCarionAction,
                    onRateAction = mainViewModel::rateCarionAction,
                    onToggleAutoMode = mainViewModel::toggleCarionAutoMode,
                    onSelectChat = mainViewModel::selectCarionChat,
                    onDeleteChat = mainViewModel::deleteCarionChat,
                    onNewChat = mainViewModel::startNewCarionChat,
                    onOpenIssue = { issueId ->
                        mainViewModel.closeCarion()
                        navController.navigate(Screen.IssueDetail.createRoute(issueId))
                    },
                    onDismiss = mainViewModel::closeCarion
                )
                }
            }

            // Create Workspace Dialog (manual trigger OR required onboarding when 0 workspaces & 0 invitations)
            val needsWorkspace = showBottomBar &&
                uiState.isLoggedIn &&
                uiState.initialWorkspaceSyncDone &&
                uiState.workspaces.isEmpty() &&
                uiState.pendingInvitations.isEmpty()

            if (uiState.isCreateWorkspaceOpen || needsWorkspace) {
                CreateWorkspaceDialog(
                    required = needsWorkspace,
                    isLoading = uiState.isCreatingWorkspace,
                    errorMessage = uiState.createWorkspaceError,
                    onCreate = mainViewModel::createWorkspace,
                    onDismiss = mainViewModel::closeCreateWorkspace
                )
            }

            SnackbarHost(
                hostState = globalSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (showBottomBar) 82.dp else 16.dp, start = 14.dp, end = 14.dp)
            )
        }
    }
    }
}
