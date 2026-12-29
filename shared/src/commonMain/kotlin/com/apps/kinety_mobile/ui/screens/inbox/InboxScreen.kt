package com.apps.kinety_mobile.ui.screens.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.AuthMode
import com.apps.kinety_mobile.data.model.KinetyNotification
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.platform.formatRelativeIso
import com.apps.kinety_mobile.ui.components.FloatingBarScreenInsets
import com.apps.kinety_mobile.ui.components.KinetyBackdrop
import com.apps.kinety_mobile.ui.components.KinetyEmptyState
import com.apps.kinety_mobile.ui.components.KinetyErrorState
import com.apps.kinety_mobile.ui.components.KinetyIllustration
import com.apps.kinety_mobile.ui.components.KinetyOfflineBanner
import com.apps.kinety_mobile.ui.components.KinetySnackbarHost
import com.apps.kinety_mobile.ui.components.SkeletonList
import com.apps.kinety_mobile.ui.components.SwipeAction
import com.apps.kinety_mobile.ui.components.SwipeableRow
import com.apps.kinety_mobile.ui.components.UpdatedAgoLabel
import com.apps.kinety_mobile.ui.components.floatingBarBottomPadding
import com.apps.kinety_mobile.ui.components.kinetyClickable
import com.apps.kinety_mobile.ui.components.showUndo
import com.apps.kinety_mobile.ui.theme.KinetyMono
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.theme.KinetySpacing
import com.apps.kinety_mobile.ui.theme.LocalKinetySemantic
import com.apps.kinety_mobile.ui.theme.rememberKinetyHaptics
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun InboxRoute(
    onOpenIssue: (String) -> Unit,
    onOpenTicket: (String) -> Unit = {}
) {
    val viewModel: InboxViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        launch {
            viewModel.snackbarMessages.collect { msg -> snackbarHostState.showSnackbar(msg) }
        }
        viewModel.undoEvents.collect { event ->
            launch {
                try {
                    snackbarHostState.showUndo(
                        message = event.message,
                        onUndo = { viewModel.undo(event.id) },
                        onCommit = { viewModel.commit(event.id) }
                    )
                } finally {
                    // Si la pantalla se cierra con el aviso abierto, el cambio igual se confirma.
                    withContext(NonCancellable) { viewModel.commit(event.id) }
                }
            }
        }
    }

    InboxScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSelectTab = viewModel::selectTab,
        onMarkAllRead = viewModel::markAllReadWithUndo,
        onRefresh = viewModel::refresh,
        onOpen = { notification ->
            if (!notification.read) viewModel.markRead(notification.id)
            if (!notification.ticketId.isNullOrBlank()) {
                onOpenTicket(notification.ticketId)
            } else if (!notification.issueId.isNullOrBlank()) {
                onOpenIssue(notification.issueId)
            }
        },
        onMarkRead = { viewModel.markReadWithUndo(it.id) },
        onToggleArchive = { notification ->
            viewModel.archiveWithUndo(notification.id, archive = !notification.archived)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    uiState: InboxUiState,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (KinetyNotification) -> Unit,
    onMarkRead: (KinetyNotification) -> Unit,
    onToggleArchive: (KinetyNotification) -> Unit
) {
    val haptics = rememberKinetyHaptics()
    val tabs = listOf(
        "all" to "Todas",
        "unread" to "No leídas (${uiState.unreadCount})",
        "archived" to "Archivadas"
    )

    KinetyBackdrop {
        Scaffold(
            snackbarHost = { KinetySnackbarHost(snackbarHostState, bottomOffset = 76.dp) },
            containerColor = Color.Transparent,
            contentWindowInsets = FloatingBarScreenInsets
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                KinetyOfflineBanner(isOffline = uiState.isOffline, lastUpdatedMillis = uiState.lastUpdatedMillis)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KinetySpacing.screen, vertical = KinetySpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Inbox",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = if (uiState.unreadCount > 0) "${uiState.unreadCount} sin leer" else "Todo al día",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        UpdatedAgoLabel(uiState.lastUpdatedMillis)
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.size(KinetySpacing.touchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sync,
                            contentDescription = "Actualizar Inbox",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uiState.unreadCount > 0) {
                    TextButton(
                        onClick = {
                            haptics.confirm()
                            onMarkAllRead()
                        },
                        modifier = Modifier
                            .padding(horizontal = KinetySpacing.md)
                            .heightIn(min = KinetySpacing.touchTarget)
                    ) {
                        Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(KinetySpacing.sm))
                        Text("Marcar todo como leído", style = MaterialTheme.typography.labelLarge)
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = KinetySpacing.screen),
                    horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(tabs) { (key, label) ->
                        FilterChip(
                            selected = uiState.selectedTab == key,
                            onClick = {
                                haptics.tap()
                                onSelectTab(key)
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                            shape = KinetyRadius.pill
                        )
                    }
                }

                Spacer(Modifier.size(KinetySpacing.md))

                when {
                    uiState.isLoading -> SkeletonList(
                        modifier = Modifier.padding(horizontal = KinetySpacing.screen),
                        count = 5,
                        lines = 2
                    )

                    uiState.filteredNotifications.isEmpty() && uiState.error != null && !uiState.isOffline ->
                        KinetyErrorState(message = uiState.error, onRetry = onRefresh)

                    else -> PullToRefreshBox(
                        isRefreshing = uiState.isSyncing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (uiState.filteredNotifications.isEmpty()) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                InboxEmptyState(uiState, onShowAll = { onSelectTab("all") })
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = KinetySpacing.screen,
                                    end = KinetySpacing.screen,
                                    top = KinetySpacing.xs,
                                    bottom = floatingBarBottomPadding()
                                ),
                                verticalArrangement = Arrangement.spacedBy(KinetySpacing.md),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(uiState.filteredNotifications, key = { it.id }) { item ->
                                    NotificationRow(
                                        notification = item,
                                        onOpen = { onOpen(item) },
                                        onMarkRead = { onMarkRead(item) },
                                        onToggleArchive = { onToggleArchive(item) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxEmptyState(uiState: InboxUiState, onShowAll: () -> Unit) {
    when {
        uiState.authMode == AuthMode.LOCAL -> KinetyEmptyState(
            title = "Inbox en modo local",
            message = "Conéctate a tu servidor Kinety para recibir notificaciones: menciones, asignaciones y tickets nuevos.",
            illustration = KinetyIllustration.InboxZero
        )

        uiState.selectedTab == "unread" -> KinetyEmptyState(
            title = "Estás al día",
            message = "No tienes notificaciones sin leer. Las leídas siguen en Todas.",
            illustration = KinetyIllustration.Done,
            actionLabel = "Quitar filtros",
            onAction = onShowAll
        )

        uiState.selectedTab == "archived" -> KinetyEmptyState(
            title = "Nada archivado",
            message = "Las notificaciones que archives quedan aquí, por si las necesitas de nuevo.",
            illustration = KinetyIllustration.NoResults,
            actionLabel = "Quitar filtros",
            onAction = onShowAll
        )

        else -> KinetyEmptyState(
            title = "Estás al día",
            message = "No tienes notificaciones. Aquí aparecerán menciones, asignaciones y tickets nuevos de tu equipo.",
            illustration = KinetyIllustration.InboxZero
        )
    }
}

@Composable
private fun NotificationRow(
    notification: KinetyNotification,
    onOpen: () -> Unit,
    onMarkRead: () -> Unit,
    onToggleArchive: () -> Unit
) {
    val semantic = LocalKinetySemantic.current
    val archiveAction = SwipeAction(
        icon = if (notification.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
        label = if (notification.archived) "Desarchivar" else "Archivar",
        background = semantic.info,
        onAction = onToggleArchive
    )
    val readAction = if (!notification.read) {
        SwipeAction(Icons.Outlined.DoneAll, "Marcar como leída", semantic.success, onMarkRead)
    } else null

    SwipeableRow(startAction = readAction, endAction = archiveAction) {
        NotificationCard(notification, onOpen, onMarkRead, onToggleArchive)
    }
}

@Composable
private fun NotificationCard(
    notification: KinetyNotification,
    onOpen: () -> Unit,
    onMarkRead: () -> Unit,
    onToggleArchive: () -> Unit
) {
    val display = remember(notification.type, notification.title, notification.detail) {
        buildNotificationDisplay(notification.type, notification.title, notification.detail)
    }
    val unread = !notification.read
    var menuOpen by remember { mutableStateOf(false) }
    val time = formatRelativeIso(notification.createdAt)
    val archiveLabel = if (notification.archived) "Desarchivar" else "Archivar"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KinetyRadius.card)
            .background(
                if (unread) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
            )
            .border(
                1.dp,
                if (unread) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outline,
                KinetyRadius.card
            ),
        verticalAlignment = Alignment.Top
    ) {
        Box(Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .kinetyClickable(
                        onClickLabel = "Abrir",
                        onLongClickLabel = "Más acciones",
                        onLongClick = { menuOpen = true },
                        onClick = onOpen
                    )
                    .padding(start = KinetySpacing.lg, top = KinetySpacing.lg, bottom = KinetySpacing.lg)
                    .semantics(mergeDescendants = true) {
                        stateDescription = if (unread) "No leída" else "Leída"
                    },
                verticalAlignment = Alignment.Top
            ) {
                // El punto marca lo no leído; el título también va en negrita (no solo color).
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (unread) MaterialTheme.colorScheme.primary else Color.Transparent)
                )
                Spacer(Modifier.width(KinetySpacing.md))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KinetySpacing.xs)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
                    ) {
                        Text(
                            text = display.typeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (display.code != null) {
                            Text(
                                text = display.code,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = KinetyMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (time.isNotEmpty()) {
                            Text(
                                text = time,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = display.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (display.detail.isNotBlank()) {
                        Text(
                            text = display.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (display.countLabel != null) {
                        Box(
                            modifier = Modifier
                                .clip(KinetyRadius.pill)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                .padding(horizontal = KinetySpacing.sm, vertical = KinetySpacing.xxs)
                        ) {
                            Text(
                                text = display.countLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Abrir") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                    onClick = { menuOpen = false; onOpen() }
                )
                if (unread) {
                    DropdownMenuItem(
                        text = { Text("Marcar como leída") },
                        leadingIcon = { Icon(Icons.Outlined.DoneAll, contentDescription = null) },
                        onClick = { menuOpen = false; onMarkRead() }
                    )
                }
                DropdownMenuItem(
                    text = { Text(archiveLabel) },
                    leadingIcon = {
                        Icon(
                            if (notification.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                            contentDescription = null
                        )
                    },
                    onClick = { menuOpen = false; onToggleArchive() }
                )
            }
        }

        IconButton(onClick = onToggleArchive, modifier = Modifier.size(KinetySpacing.touchTarget)) {
            Icon(
                imageVector = if (notification.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                contentDescription = archiveLabel,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
