package com.apps.kinety_mobile.ui.screens.projects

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.ui.components.AddProjectDialog
import com.apps.kinety_mobile.ui.components.FloatingBarScreenInsets
import com.apps.kinety_mobile.ui.components.KinetyBackdrop
import com.apps.kinety_mobile.ui.components.KinetyEmptyState
import com.apps.kinety_mobile.ui.components.KinetyErrorState
import com.apps.kinety_mobile.ui.components.KinetyIllustration
import com.apps.kinety_mobile.ui.components.KinetyOfflineBanner
import com.apps.kinety_mobile.ui.components.KinetySnackbarHost
import com.apps.kinety_mobile.ui.components.ProjectIcon
import com.apps.kinety_mobile.ui.components.SkeletonList
import com.apps.kinety_mobile.ui.components.UpdatedAgoLabel
import com.apps.kinety_mobile.ui.components.floatingBarBottomPadding
import com.apps.kinety_mobile.ui.components.kinetyClickable
import com.apps.kinety_mobile.ui.components.parseHexColorOrDefault
import com.apps.kinety_mobile.ui.theme.KinetyMono
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.theme.KinetySpacing

/**
 * @param onCreateIssueInProject recibe el id del proyecto: abre «Nueva issue» con ese proyecto ya elegido.
 */
@Composable
fun ProjectsRoute(
    onProjectClick: (String) -> Unit,
    onCreateIssueInProject: (String) -> Unit = {}
) {
    val viewModel: ProjectsViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    ProjectsScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSync = viewModel::syncProjects,
        onSwitchWorkspace = viewModel::switchWorkspace,
        onCreateProject = viewModel::createProject,
        onProjectClick = onProjectClick,
        onCreateIssueInProject = onCreateIssueInProject
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(
    uiState: ProjectsUiState,
    snackbarHostState: SnackbarHostState,
    onSync: () -> Unit,
    onSwitchWorkspace: (String) -> Unit,
    onCreateProject: (name: String, key: String, description: String) -> Unit,
    onProjectClick: (String) -> Unit,
    onCreateIssueInProject: (String) -> Unit = {}
) {
    var showAddDialog by remember { mutableStateOf(false) }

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

                // Header: nombre del workspace + selector si hay más de uno (igual que en Mi trabajo)
                var workspaceMenuExpanded by remember { mutableStateOf(false) }
                val hasMultipleWorkspaces = uiState.workspaces.size > 1
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(KinetyRadius.sm))
                                .then(
                                    if (hasMultipleWorkspaces) {
                                        Modifier.clickable(role = Role.DropdownList) {
                                            workspaceMenuExpanded = true
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = uiState.activeWorkspace?.name ?: "Kinety",
                                style = MaterialTheme.typography.headlineMedium,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .semantics { heading() },
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasMultipleWorkspaces) {
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Cambiar workspace",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        if (hasMultipleWorkspaces) {
                            DropdownMenu(
                                expanded = workspaceMenuExpanded,
                                onDismissRequest = { workspaceMenuExpanded = false },
                                containerColor = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(KinetyRadius.md)
                            ) {
                                uiState.workspaces.forEach { workspace ->
                                    val isSelected = workspace.id == uiState.activeWorkspace?.id
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = workspace.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        trailingIcon = if (isSelected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Outlined.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            workspaceMenuExpanded = false
                                            onSwitchWorkspace(workspace.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KinetySpacing.screen, vertical = KinetySpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Proyectos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        UpdatedAgoLabel(uiState.lastUpdatedMillis)
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        shape = KinetyRadius.pill,
                        modifier = Modifier.heightIn(min = KinetySpacing.touchTarget)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(KinetySpacing.sm))
                        Text("Nuevo", style = MaterialTheme.typography.labelLarge)
                    }
                }

                when {
                    uiState.isLoading && uiState.projects.isEmpty() -> SkeletonList(
                        modifier = Modifier.padding(horizontal = KinetySpacing.screen),
                        count = 4,
                        lines = 2
                    )

                    uiState.projects.isEmpty() && uiState.error != null && !uiState.isOffline ->
                        KinetyErrorState(message = uiState.error, onRetry = onSync)

                    else -> PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onSync,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (uiState.projects.isEmpty()) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                KinetyEmptyState(
                                    title = "Aún no tienes proyectos",
                                    message = "Crea tu primer proyecto en la web o con el botón Nuevo proyecto. Cada proyecto agrupa sus issues y su avance.",
                                    illustration = KinetyIllustration.Projects,
                                    actionLabel = "Nuevo proyecto",
                                    onAction = { showAddDialog = true }
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = KinetySpacing.screen,
                                    end = KinetySpacing.screen,
                                    top = KinetySpacing.xs,
                                    bottom = floatingBarBottomPadding(108.dp)
                                ),
                                verticalArrangement = Arrangement.spacedBy(KinetySpacing.md),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item(key = "summary") { WorkspaceProgressCard(uiState) }
                                items(items = uiState.projects, key = { it.id }) { project ->
                                    ProjectListCard(
                                        project = project,
                                        onOpen = { onProjectClick(project.id) },
                                        onCreateIssue = { onCreateIssueInProject(project.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddProjectDialog(
            onAdd = { name, key, desc ->
                onCreateProject(name, key, desc)
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun WorkspaceProgressCard(uiState: ProjectsUiState) {
    val percent = (uiState.overallProgress * 100).toInt()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KinetyRadius.card)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, KinetyRadius.card)
            .padding(KinetySpacing.lg)
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "PROGRESO GLOBAL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(KinetySpacing.xs))
            Text(
                text = if (uiState.projects.size == 1) "1 proyecto" else "${uiState.projects.size} proyectos",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (uiState.totalIssues == 0) "Sin issues todavía"
                else "${uiState.totalDone} de ${uiState.totalIssues} issues hechas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (uiState.totalIssues > 0) {
            Spacer(Modifier.width(KinetySpacing.md))
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { uiState.overallProgress },
                    modifier = Modifier.size(54.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surface,
                    strokeWidth = 5.dp,
                    strokeCap = StrokeCap.Round
                )
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = KinetyMono),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
private fun ProjectListCard(
    project: Project,
    onOpen: () -> Unit,
    onCreateIssue: () -> Unit
) {
    val accent = parseHexColorOrDefault(project.color, MaterialTheme.colorScheme.primary)
    val progress = if (project.issueCount > 0) project.doneCount.toFloat() / project.issueCount.toFloat() else 0f
    var menuOpen by remember { mutableStateOf(false) }

    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(KinetyRadius.card)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outline, KinetyRadius.card)
                .kinetyClickable(
                    onClickLabel = "Abrir proyecto",
                    onLongClickLabel = "Más acciones",
                    onLongClick = { menuOpen = true },
                    onClick = onOpen
                )
                .padding(KinetySpacing.lg)
                .semantics(mergeDescendants = true) { },
            verticalArrangement = Arrangement.spacedBy(KinetySpacing.md)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    ProjectIcon(icon = project.icon, tint = accent, size = 21.dp)
                }
                Spacer(Modifier.width(KinetySpacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(KinetySpacing.sm))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = project.key,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = KinetyMono),
                                color = accent
                            )
                        }
                    }
                    if (project.description.isNotBlank()) {
                        Text(
                            text = project.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (project.issueCount == 0) {
                Text(
                    text = "Sin issues todavía",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${project.doneCount} de ${project.issueCount} hechas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = KinetyMono),
                        color = accent
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surface
                )
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("Abrir") },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                onClick = { menuOpen = false; onOpen() }
            )
            DropdownMenuItem(
                text = { Text("Nueva issue en este proyecto") },
                leadingIcon = { Icon(Icons.Outlined.PostAdd, contentDescription = null) },
                onClick = { menuOpen = false; onCreateIssue() }
            )
        }
    }
}
