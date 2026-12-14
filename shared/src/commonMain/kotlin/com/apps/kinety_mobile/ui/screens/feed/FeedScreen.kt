package com.apps.kinety_mobile.ui.screens.feed

import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalBottomSheet
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.components.IssueStatusIcon
import com.apps.kinety_mobile.ui.components.KinetyIllustration
import com.apps.kinety_mobile.ui.components.KinetyEmptyState
import com.apps.kinety_mobile.ui.components.SkeletonList
import com.apps.kinety_mobile.ui.components.KinetyPrimaryPillButton
import com.apps.kinety_mobile.ui.components.KinetySnackbarHost
import com.apps.kinety_mobile.ui.components.showUndo
import com.apps.kinety_mobile.ui.components.KinetyCelebrationHost
import com.apps.kinety_mobile.ui.components.rememberCelebrationState
import com.apps.kinety_mobile.ui.components.CelebrationState
import com.apps.kinety_mobile.ui.theme.KinetyMono
import com.apps.kinety_mobile.ui.components.FloatingBarScreenInsets
import com.apps.kinety_mobile.ui.components.floatingBarBottomPadding
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.ui.components.IssueCard
import com.apps.kinety_mobile.ui.components.KinetyBackdrop
import com.apps.kinety_mobile.ui.components.KinetyFoxLogo
import com.apps.kinety_mobile.ui.components.KinetyHeaderIconButton
import com.apps.kinety_mobile.ui.components.KinetyIssueGroupSection
import com.apps.kinety_mobile.ui.components.KinetyKpiTile
import com.apps.kinety_mobile.ui.components.WorkspaceBadgePill
import com.apps.kinety_mobile.ui.components.parseHexColorOrDefault
import com.apps.kinety_mobile.ui.screens.projects.WebCompactSearchField
import com.apps.kinety_mobile.ui.theme.StatusBacklog
import com.apps.kinety_mobile.ui.theme.StatusDone
import com.apps.kinety_mobile.ui.theme.StatusInProgress
import com.apps.kinety_mobile.ui.theme.StatusTodo

@Composable
fun FeedRoute(
    onIssueClick: (String) -> Unit,
    onCreateIssueClick: (String?) -> Unit
) {
    val viewModel: FeedViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val celebration = rememberCelebrationState()

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.statusChanges.collect { change ->
            if (change.clearedActiveWork) {
                celebration.celebrate("Todo al día", "No te quedan issues por hacer ni en progreso.")
            }
            launch {
                snackbarHostState.showUndo(
                    message = change.message,
                    onUndo = {
                        viewModel.changeStatus(change.issue.copy(status = change.newStatus), change.previous, isUndo = true)
                    }
                )
            }
        }
    }

    FeedScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        celebration = celebration,
        onChangeStatus = viewModel::changeStatus,
        onClearFilters = viewModel::clearFilters,
        onSelectProject = viewModel::selectProject,
        onSelectStatusFilter = viewModel::selectStatusFilter,
        onToggleKpiStatus = viewModel::toggleKpiStatus,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onToggleStatusCollapse = viewModel::toggleStatusGroupCollapse,
        onToggleCompactView = viewModel::toggleCompactView,
        onSync = viewModel::syncIssues,
        onLoadMore = viewModel::loadMore,
        onIssueClick = onIssueClick,
        onCreateIssueClick = { onCreateIssueClick(uiState.selectedProjectId) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    uiState: FeedUiState,
    snackbarHostState: SnackbarHostState,
    celebration: CelebrationState,
    onChangeStatus: (Issue, IssueStatus) -> Unit,
    onClearFilters: () -> Unit,
    onSelectProject: (String?) -> Unit,
    onSelectStatusFilter: (String) -> Unit,
    onToggleKpiStatus: (IssueStatus) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleStatusCollapse: (IssueStatus) -> Unit,
    onToggleCompactView: () -> Unit,
    onSync: () -> Unit,
    onLoadMore: () -> Unit,
    onIssueClick: (String) -> Unit,
    onCreateIssueClick: () -> Unit
) {
    val listState = rememberLazyListState()

    val shouldLoadMore by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            layout.totalItemsCount > 0 && lastVisible >= layout.totalItemsCount - 3
        }
    }

    LaunchedEffect(shouldLoadMore, uiState.hasMore) {
        if (shouldLoadMore && uiState.hasMore) {
            onLoadMore()
        }
    }

    // Menú contextual (pulsación larga) sobre una issue.
    var menuIssue by remember { mutableStateOf<Issue?>(null) }
    val hasFilters = uiState.searchQuery.isNotBlank() || uiState.selectedStatusFilter != "all"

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
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        WorkspaceBadgePill(name = uiState.activeWorkspace?.name ?: "Kinety")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Mi trabajo",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.semantics { heading() },
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KinetyHeaderIconButton(
                            icon = if (uiState.isCompactView) Icons.Outlined.ViewAgenda else Icons.AutoMirrored.Outlined.FormatListBulleted,
                            contentDescription = if (uiState.isCompactView) "Cambiar a vista de tarjetas" else "Cambiar a lista agrupada por estado",
                            onClick = onToggleCompactView
                        )
                        KinetyPrimaryPillButton(
                            icon = Icons.Outlined.Add,
                            label = "Nueva issue",
                            onClick = onCreateIssueClick
                        )
                    }
                }

                // Subtle async loading bar
                AnimatedVisibility(visible = uiState.isLoadingIssues || uiState.isSyncing) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                // Offline / Pending Sync Outbox Banner
                AnimatedVisibility(visible = !uiState.isOnline || uiState.pendingOpsCount > 0) {
                    val isOffline = !uiState.isOnline
                    val accent = if (isOffline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .clickable(enabled = uiState.isOnline && !uiState.isSyncing) { onSync() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isOffline) Icons.Outlined.CloudOff else Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                isOffline && uiState.pendingOpsCount > 0 ->
                                    "Sin conexión. ${pendingChangesText(uiState.pendingOpsCount)} se subirán al reconectar"
                                isOffline ->
                                    "Sin conexión. Ves lo último guardado y puedes seguir trabajando"
                                else ->
                                    "Subiendo ${pendingChangesText(uiState.pendingOpsCount).lowercase()}… Toca para reintentar ahora"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = accent
                        )
                    }
                }

                // Project Segment Selector
                if (uiState.projects.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item(key = "proj-all") {
                            ProjectSegmentChip(
                                label = "Todos los proyectos",
                                dotColor = MaterialTheme.colorScheme.primary,
                                isSelected = uiState.selectedProjectId == null,
                                onClick = { onSelectProject(null) }
                            )
                        }
                        items(uiState.projects, key = { it.id }) { proj ->
                            val projColor = parseHexColorOrDefault(proj.color, MaterialTheme.colorScheme.primary)
                            ProjectSegmentChip(
                                label = proj.name,
                                keyBadge = proj.key,
                                dotColor = projColor,
                                isSelected = uiState.selectedProjectId == proj.id,
                                onClick = { onSelectProject(proj.id) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // KPI Summary Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KinetyKpiTile(
                        label = "Backlog",
                        count = uiState.backlogCount,
                        accentColor = StatusBacklog,
                        isSelected = uiState.selectedStatusFilter == IssueStatus.BACKLOG.rawValue,
                        onClick = { onToggleKpiStatus(IssueStatus.BACKLOG) },
                        modifier = Modifier.weight(1f)
                    )
                    KinetyKpiTile(
                        label = "Por hacer",
                        count = uiState.todoCount,
                        accentColor = StatusTodo,
                        isSelected = uiState.selectedStatusFilter == IssueStatus.TODO.rawValue,
                        onClick = { onToggleKpiStatus(IssueStatus.TODO) },
                        modifier = Modifier.weight(1f)
                    )
                    KinetyKpiTile(
                        label = "En progreso",
                        count = uiState.inProgressCount,
                        accentColor = StatusInProgress,
                        isSelected = uiState.selectedStatusFilter == IssueStatus.IN_PROGRESS.rawValue,
                        onClick = { onToggleKpiStatus(IssueStatus.IN_PROGRESS) },
                        modifier = Modifier.weight(1f)
                    )
                    KinetyKpiTile(
                        label = "Hecho",
                        count = uiState.doneCount,
                        accentColor = StatusDone,
                        isSelected = uiState.selectedStatusFilter == IssueStatus.DONE.rawValue,
                        onClick = { onToggleKpiStatus(IssueStatus.DONE) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Always-accessible Web-style Compact Search Bar + Issue Count
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WebCompactSearchField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = "Buscar por título o código...",
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${uiState.totalFilteredCount} issues",
                        fontFamily = KinetyMono,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Filtro activo: se dice en texto y se quita con un toque (los contadores de arriba filtran).
                AnimatedVisibility(visible = hasFilters) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val statusName = IssueStatus.entries.firstOrNull { it.rawValue == uiState.selectedStatusFilter }?.displayName
                        val parts = listOfNotNull(
                            statusName?.let { "Estado: $it" },
                            uiState.searchQuery.takeIf { it.isNotBlank() }?.let { "«${it.trim()}»" }
                        )
                        Text(
                            text = "Filtrando por " + parts.joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 2
                        )
                        TextButton(onClick = onClearFilters, modifier = Modifier.heightIn(min = 44.dp)) {
                            Text("Quitar filtros", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (uiState.displayedIssues.isEmpty() && (uiState.isLoadingIssues || uiState.isSyncing)) {
                    SkeletonList(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        count = 5
                    )
                } else if (uiState.displayedIssues.isEmpty() && hasFilters) {
                    KinetyEmptyState(
                        title = "Sin resultados",
                        message = if (uiState.searchQuery.isNotBlank()) {
                            "Ninguna issue coincide con «${uiState.searchQuery.trim()}». Revisa la palabra o quita los filtros."
                        } else {
                            "No tienes issues en este estado."
                        },
                        illustration = KinetyIllustration.NoResults,
                        actionLabel = "Quitar filtros",
                        onAction = onClearFilters
                    )
                } else if (uiState.displayedIssues.isEmpty()) {
                    KinetyEmptyState(
                        title = if (uiState.selectedProjectId != null) "Nada asignado en este proyecto" else "No tienes issues asignadas",
                        message = "Aquí verás las issues asignadas a ti, agrupadas por estado. Crea una o pídele a Carion que te ayude a organizarte.",
                        illustration = KinetyIllustration.EmptyList,
                        actionLabel = "Crear issue",
                        onAction = onCreateIssueClick,
                        secondaryLabel = if (uiState.selectedProjectId != null) "Ver todos los proyectos" else null,
                        onSecondary = if (uiState.selectedProjectId != null) ({ onSelectProject(null) }) else null
                    )
                } else {
                    PullToRefreshBox(
                        isRefreshing = uiState.isSyncing,
                        onRefresh = onSync,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = floatingBarBottomPadding(108.dp)
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (uiState.isCompactView) 14.dp else 10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (uiState.isCompactView) {
                                items(
                                    items = uiState.groupedIssues,
                                    key = { (status, _) -> "group-${status.rawValue}" }
                                ) { (status, bucket) ->
                                    KinetyIssueGroupSection(
                                        status = status,
                                        issues = bucket,
                                        isCollapsed = status in uiState.collapsedStatuses,
                                        onToggleCollapse = { onToggleStatusCollapse(status) },
                                        onIssueClick = onIssueClick,
                                        showProjectSubtitle = uiState.selectedProjectId == null,
                                        onIssueLongClick = { menuIssue = it },
                                        highlightQuery = uiState.searchQuery
                                    )
                                }
                            } else {
                                items(items = uiState.displayedIssues, key = { it.id }) { issue ->
                                    IssueCard(
                                        issue = issue,
                                        onClick = { onIssueClick(issue.id) },
                                        onLongClick = { menuIssue = issue },
                                        highlightQuery = uiState.searchQuery,
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }

                            if (uiState.hasMore) {
                                item(key = "load-more-footer") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Cargando más (${uiState.displayedIssues.size} de ${uiState.totalFilteredCount})…",
                                            fontFamily = KinetyMono,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        menuIssue?.let { issue ->
            IssueQuickActionsSheet(
                issue = issue,
                onOpen = { menuIssue = null; onIssueClick(issue.id) },
                onChangeStatus = { status -> menuIssue = null; onChangeStatus(issue, status) },
                onDismiss = { menuIssue = null }
            )
        }
        KinetyCelebrationHost(celebration)
    }
}

private fun pendingChangesText(count: Int): String =
    if (count == 1) "1 cambio pendiente" else "$count cambios pendientes"

/**
 * Acciones rápidas de una issue (pulsación larga en la lista): abrir y cambiar de estado.
 * Es la alternativa visible a los gestos; el cambio ofrece «Deshacer».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IssueQuickActionsSheet(
    issue: Issue,
    onOpen: () -> Unit,
    onChangeStatus: (IssueStatus) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        shape = KinetyRadius.sheet
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(
                text = issue.code,
                fontFamily = KinetyMono,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = issue.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(12.dp))
            QuickActionRow(icon = Icons.AutoMirrored.Outlined.OpenInNew, label = "Abrir issue", onClick = onOpen)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "MOVER A",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            IssueStatus.entries.filter { it != issue.status }.forEach { status ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onChangeStatus(status) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IssueStatusIcon(status = status, size = 18.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(status.displayName, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun QuickActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ProjectSegmentChip(
    label: String,
    dotColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    keyBadge: String? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) dotColor.copy(alpha = 0.18f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) dotColor.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) MaterialTheme.colorScheme.onBackground
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!keyBadge.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = keyBadge,
                fontFamily = KinetyMono,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isSelected) dotColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}
