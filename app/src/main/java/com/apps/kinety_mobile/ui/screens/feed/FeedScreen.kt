package com.apps.kinety_mobile.ui.screens.feed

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import com.apps.kinety_mobile.ui.components.KinetyKpiTile
import com.apps.kinety_mobile.ui.components.WorkspaceBadgePill
import com.apps.kinety_mobile.ui.components.parseHexColorOrDefault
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

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    FeedScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSelectProject = viewModel::selectProject,
        onSelectStatusFilter = viewModel::selectStatusFilter,
        onToggleKpiStatus = viewModel::toggleKpiStatus,
        onToggleSearch = viewModel::toggleSearchExpanded,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSync = viewModel::syncIssues,
        onLoadMore = viewModel::loadMore,
        onIssueClick = onIssueClick,
        onCreateIssueClick = { onCreateIssueClick(uiState.selectedProjectId) }
    )
}

@Composable
fun FeedScreen(
    uiState: FeedUiState,
    snackbarHostState: SnackbarHostState,
    onSelectProject: (String?) -> Unit,
    onSelectStatusFilter: (String) -> Unit,
    onToggleKpiStatus: (IssueStatus) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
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

    val filterTabs = listOf(
        "all" to "Todas",
        IssueStatus.BACKLOG.rawValue to "Backlog",
        IssueStatus.TODO.rawValue to "Por hacer",
        IssueStatus.IN_PROGRESS.rawValue to "En progreso",
        IssueStatus.DONE.rawValue to "Hecho",
        IssueStatus.CANCELLED.rawValue to "Cancelado"
    )

    KinetyBackdrop {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = Color.Transparent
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
                            text = "Mi Trabajo",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KinetyHeaderIconButton(
                            icon = Icons.Default.Search,
                            contentDescription = "Buscar",
                            isActive = uiState.isSearchExpanded,
                            onClick = onToggleSearch
                        )
                        KinetyHeaderIconButton(
                            icon = Icons.Default.Sync,
                            contentDescription = "Sincronizar",
                            onClick = onSync
                        )
                        KinetyHeaderIconButton(
                            icon = Icons.Default.Add,
                            contentDescription = "Nueva Issue",
                            isPrimary = true,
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
                        label = "En curso",
                        count = uiState.inProgressCount,
                        accentColor = StatusInProgress,
                        isSelected = uiState.selectedStatusFilter == IssueStatus.IN_PROGRESS.rawValue,
                        onClick = { onToggleKpiStatus(IssueStatus.IN_PROGRESS) },
                        modifier = Modifier.weight(1f)
                    )
                    KinetyKpiTile(
                        label = "Hechas",
                        count = uiState.doneCount,
                        accentColor = StatusDone,
                        isSelected = uiState.selectedStatusFilter == IssueStatus.DONE.rawValue,
                        onClick = { onToggleKpiStatus(IssueStatus.DONE) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Expandable Search Bar
                AnimatedVisibility(visible = uiState.isSearchExpanded, enter = fadeIn(), exit = fadeOut()) {
                    Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Buscar por código, título o descripción…", fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Limpiar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // State Filter Pills
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(filterTabs) { (key, label) ->
                        val isSelected = uiState.selectedStatusFilter == key
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(50)
                                )
                                .clickable { onSelectStatusFilter(key) }
                                .padding(horizontal = 13.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (uiState.displayedIssues.isEmpty() && (uiState.isLoadingIssues || uiState.isSyncing)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        repeat(4) { IssueSkeletonCard() }
                    }
                } else if (uiState.displayedIssues.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp, vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                KinetyFoxLogo(
                                    linesColor = MaterialTheme.colorScheme.primary,
                                    facetsColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Sin issues en este segmento",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "Prueba otro proyecto o filtro, o crea una issue con (+).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 108.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items = uiState.displayedIssues, key = { it.id }) { issue ->
                            IssueCard(
                                issue = issue,
                                onClick = { onIssueClick(issue.id) }
                            )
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
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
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
            fontSize = 12.sp,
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
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isSelected) dotColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun IssueSkeletonCard() {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeletonAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.outline)
            )
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.outline)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .height(16.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.outline)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.45f)
                .height(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.outline)
        )
    }
}
