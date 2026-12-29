package com.apps.kinety_mobile.ui.screens.projects

import androidx.compose.foundation.verticalScroll
import com.apps.kinety_mobile.ui.components.KinetyCelebrationHost
import com.apps.kinety_mobile.ui.components.rememberCelebrationState
import com.apps.kinety_mobile.ui.components.rememberShimmerBrush
import com.apps.kinety_mobile.ui.components.SkeletonList
import com.apps.kinety_mobile.ui.components.SkeletonBlock
import com.apps.kinety_mobile.ui.components.KinetyIllustration
import com.apps.kinety_mobile.ui.components.KinetyEmptyState
import com.apps.kinety_mobile.ui.components.KinetySnackbarHost
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import com.apps.kinety_mobile.ui.theme.KinetyMono
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssueGoal
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.ui.components.AddModuleDialog
import com.apps.kinety_mobile.ui.components.ConfirmDeleteDialog
import com.apps.kinety_mobile.ui.components.GoalCard
import com.apps.kinety_mobile.ui.components.IssueAssigneeAvatar
import com.apps.kinety_mobile.ui.components.IssueStatusIcon
import com.apps.kinety_mobile.ui.components.IssueTypeBadge
import com.apps.kinety_mobile.ui.components.KinetyBackdrop
import com.apps.kinety_mobile.ui.components.KinetyHeaderIconButton
import com.apps.kinety_mobile.ui.components.KinetyIssueGroupSection
import com.apps.kinety_mobile.ui.components.PrioritySignalBadge
import com.apps.kinety_mobile.ui.components.UpsertGoalDialog
import com.apps.kinety_mobile.ui.components.parseHexColorOrDefault
import com.apps.kinety_mobile.ui.theme.LocalKinetyColors

@Composable
fun ProjectDetailRoute(
    onBack: () -> Unit,
    onIssueClick: (String) -> Unit,
    onCreateIssueClick: (String) -> Unit
) {
    val viewModel: ProjectDetailViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ProjectDetailUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                ProjectDetailUiEvent.ProjectDeleted -> onBack()
            }
        }
    }

    ProjectDetailScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onReload = viewModel::reload,
        onSelectTab = viewModel::selectTab,
        onSetViewMode = viewModel::setViewMode,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onToggleOnlyMine = viewModel::toggleOnlyMine,
        onToggleOnlyUnassigned = viewModel::toggleOnlyUnassigned,
        onToggleAssignee = viewModel::toggleAssigneeFilter,
        onSelectStatusFilter = viewModel::setStatusFilter,
        onSelectPriorityFilter = viewModel::setPriorityFilter,
        onSelectModuleFilter = viewModel::setModuleFilter,
        onSelectGoalFilter = { goalId, jumpToIssues ->
            viewModel.setGoalFilter(goalId)
            if (jumpToIssues) viewModel.selectTab(0)
        },
        onSelectSortMode = viewModel::setSortMode,
        onClearFilters = viewModel::clearAllFilters,
        onToggleStatusCollapse = viewModel::toggleStatusGroupCollapse,
        onIssueClick = onIssueClick,
        onCreateIssueClick = { onCreateIssueClick(uiState.projectId) },
        onAddGoal = viewModel::createGoal,
        onUpdateGoal = viewModel::updateGoal,
        onDeleteGoal = viewModel::deleteGoal,
        onAddModule = viewModel::addModule,
        onDeleteModule = viewModel::deleteModule,
        onDeleteProject = viewModel::deleteProject
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectDetailScreen(
    uiState: ProjectDetailUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSetViewMode: (ProjectIssueViewMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleOnlyMine: () -> Unit,
    onToggleOnlyUnassigned: () -> Unit,
    onToggleAssignee: (String) -> Unit,
    onSelectStatusFilter: (IssueStatus?) -> Unit,
    onSelectPriorityFilter: (IssuePriority?) -> Unit,
    onSelectModuleFilter: (String?) -> Unit,
    onSelectGoalFilter: (String?, Boolean) -> Unit,
    onSelectSortMode: (ProjectIssueSortMode) -> Unit,
    onClearFilters: () -> Unit,
    onToggleStatusCollapse: (IssueStatus) -> Unit,
    onIssueClick: (String) -> Unit,
    onCreateIssueClick: () -> Unit,
    onAddGoal: (name: String, description: String, color: String, status: String, targetDate: String?) -> Unit,
    onUpdateGoal: (goalId: String, name: String, description: String, color: String, status: String, targetDate: String?) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onAddModule: (name: String, description: String) -> Unit,
    onDeleteModule: (String) -> Unit,
    onDeleteProject: () -> Unit
) {
    var showAddModuleDialog by remember { mutableStateOf(false) }
    var showCreateGoalDialog by remember { mutableStateOf(false) }
    var goalToEdit by remember { mutableStateOf<IssueGoal?>(null) }
    var goalToDelete by remember { mutableStateOf<IssueGoal?>(null) }
    var showDeleteProjectDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showFiltersSheet by remember { mutableStateOf(false) }
    var moduleToDelete by remember { mutableStateOf<ProjectModule?>(null) }

    val project = uiState.project
    val projectColor = parseHexColorOrDefault(project?.color, MaterialTheme.colorScheme.primary)

    // Hito: el proyecto llega a 100 % mientras lo tienes abierto (no al entrar a uno ya terminado).
    val celebration = rememberCelebrationState()
    val activeIssues = uiState.issues.filter { it.status != IssueStatus.CANCELLED }
    val isComplete = activeIssues.isNotEmpty() && activeIssues.all { it.status == IssueStatus.DONE }
    var wasComplete by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(isComplete, uiState.isLoading) {
        if (uiState.isLoading) return@LaunchedEffect
        if (wasComplete == false && isComplete) {
            celebration.celebrate("Proyecto terminado", "Todas las issues de ${project?.name ?: "este proyecto"} están hechas.")
        }
        wasComplete = isComplete
    }

    KinetyBackdrop {
        Scaffold(
            snackbarHost = { KinetySnackbarHost(snackbarHostState) },
            containerColor = Color.Transparent
        ) { padding ->
            if (uiState.isLoading && project == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val brush = rememberShimmerBrush()
                    SkeletonBlock(Modifier.fillMaxWidth(0.6f).height(28.dp), brush)
                    SkeletonBlock(Modifier.fillMaxWidth().height(44.dp), brush)
                    SkeletonList(count = 5, lines = 1)
                }
            } else if (project == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    KinetyEmptyState(
                        title = "No encontramos este proyecto",
                        message = "Puede que se haya eliminado, que esté en otro espacio de trabajo o que no tengas conexión.",
                        illustration = KinetyIllustration.Projects,
                        actionLabel = "Reintentar",
                        onAction = onReload,
                        secondaryLabel = "Volver",
                        onSecondary = onBack
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(bottom = padding.calculateBottomPadding())
                ) {
                    // ==========================================
                    // 1. WEB-STYLE PROJECT HEADER
                    // ==========================================
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onBack),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Volver",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            // Project Icon Square (matches Web rocket badge)
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(projectColor.copy(alpha = 0.16f))
                                    .border(
                                        1.dp,
                                        projectColor.copy(alpha = 0.35f),
                                        RoundedCornerShape(9.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RocketLaunch,
                                    contentDescription = null,
                                    tint = projectColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            // Compact Key / Role Pill
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f))
                                    .border(
                                        0.8.dp,
                                        MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = project.key,
                                    fontFamily = KinetyMono,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            KinetyHeaderIconButton(
                                icon = Icons.Outlined.Add,
                                contentDescription = when (uiState.selectedTab) {
                                    0 -> "Nueva Issue"
                                    1 -> "Nueva Meta"
                                    else -> "Nuevo Módulo"
                                },
                                isPrimary = true,
                                onClick = {
                                    when (uiState.selectedTab) {
                                        0 -> onCreateIssueClick()
                                        1 -> showCreateGoalDialog = true
                                        else -> showAddModuleDialog = true
                                    }
                                }
                            )

                            Box {
                                KinetyHeaderIconButton(
                                    icon = Icons.Outlined.MoreHoriz,
                                    contentDescription = "Más opciones",
                                    onClick = { showMoreMenu = true }
                                )

                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false },
                                    containerColor = LocalKinetyColors.current.popover
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Actualizar") },
                                        leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            onReload()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Nueva meta") },
                                        leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            showCreateGoalDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Nuevo módulo") },
                                        leadingIcon = { Icon(Icons.Outlined.Layers, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            showAddModuleDialog = true
                                        }
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Eliminar proyecto",
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            showDeleteProjectDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // ==========================================
                    // 2. SEGMENTED PILL SECTION BAR (Issues | Metas | Módulos)
                    // ==========================================
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ProjectSectionTabPill(
                            icon = Icons.Outlined.RadioButtonChecked,
                            label = "Issues",
                            count = uiState.issues.size,
                            isSelected = uiState.selectedTab == 0,
                            onClick = { onSelectTab(0) },
                            modifier = Modifier.weight(1f)
                        )
                        ProjectSectionTabPill(
                            icon = Icons.Outlined.Flag,
                            label = "Metas",
                            count = uiState.goals.size,
                            isSelected = uiState.selectedTab == 1,
                            onClick = { onSelectTab(1) },
                            modifier = Modifier.weight(1f)
                        )
                        ProjectSectionTabPill(
                            icon = Icons.Outlined.Layers,
                            label = "Módulos",
                            count = uiState.modules.size,
                            isSelected = uiState.selectedTab == 2,
                            onClick = { onSelectTab(2) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (uiState.selectedTab == 0) {
                        // ==========================================
                        // 3. VIEW SWITCHER (Board | List) + SEARCH + FILTERS
                        // ==========================================
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Row A: Search input + Mías + Assignee Avatars + Unassigned
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Compact Web-style Search Box
                                WebCompactSearchField(
                                    value = uiState.searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    placeholder = "Buscar por título o có...",
                                    modifier = Modifier.weight(1f)
                                )

                                // "Mías" toggle pill
                                WebFilterPill(
                                    label = "Mías",
                                    isActive = uiState.onlyMine,
                                    onClick = onToggleOnlyMine
                                )

                                // Quick Assignee Avatars (overlapping, like Web)
                                if (uiState.assignees.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        uiState.assignees.take(3).forEachIndexed { idx, assignee ->
                                            val selected = uiState.selectedAssigneeName.equals(
                                                assignee.name,
                                                ignoreCase = true
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = if (idx == 0) 0.dp else (-4 * idx).dp)
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .border(
                                                        width = if (selected) 2.dp else 1.5.dp,
                                                        color = if (selected) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.background,
                                                        shape = CircleShape
                                                    )
                                                    .clickable { onToggleAssignee(assignee.name) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                IssueAssigneeAvatar(
                                                    assigneeName = assignee.name,
                                                    size = 25.dp
                                                )
                                            }
                                        }
                                    }
                                }

                                // Unassigned toggle button
                                WebIconFilterButton(
                                    icon = Icons.Outlined.PersonOff,
                                    contentDescription = "Sin asignar",
                                    isActive = uiState.onlyUnassigned,
                                    onClick = onToggleOnlyUnassigned
                                )
                            }

                            // Row B: Filtros + Sort + View Switcher + Issue Count
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Filtros pill button
                                    Row(
                                        modifier = Modifier
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (uiState.activeFiltersCount > 0)
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                else MaterialTheme.colorScheme.surface
                                            )
                                            .border(
                                                1.dp,
                                                if (uiState.activeFiltersCount > 0)
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                                else MaterialTheme.colorScheme.outline,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { showFiltersSheet = true }
                                            .padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.FilterAlt,
                                            contentDescription = "Filtros",
                                            tint = if (uiState.activeFiltersCount > 0)
                                                MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (uiState.activeFiltersCount > 0)
                                                "Filtros (${uiState.activeFiltersCount})"
                                            else "Filtros",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (uiState.activeFiltersCount > 0)
                                                MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onBackground
                                        )
                                    }

                                    // Sort / Display options icon button
                                    Box {
                                        WebIconFilterButton(
                                            icon = Icons.Outlined.Tune,
                                            contentDescription = "Ordenar",
                                            isActive = uiState.sortMode != ProjectIssueSortMode.UPDATED,
                                            onClick = { showSortMenu = true }
                                        )
                                        DropdownMenu(
                                            expanded = showSortMenu,
                                            onDismissRequest = { showSortMenu = false },
                                            containerColor = LocalKinetyColors.current.popover
                                        ) {
                                            ProjectIssueSortMode.entries.forEach { mode ->
                                                DropdownMenuItem(
                                                    text = { Text(mode.label, style = MaterialTheme.typography.bodyMedium) },
                                                    trailingIcon = {
                                                        if (uiState.sortMode == mode) {
                                                            Icon(
                                                                Icons.Outlined.Check,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    },
                                                    onClick = {
                                                        showSortMenu = false
                                                        onSelectSortMode(mode)
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // View Switcher (Board | List)
                                    Row(
                                        modifier = Modifier
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                            .padding(3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        ViewModeSegmentButton(
                                            icon = Icons.Outlined.ViewColumn,
                                            contentDescription = "Tablero",
                                            isSelected = uiState.viewMode == ProjectIssueViewMode.BOARD,
                                            onClick = { onSetViewMode(ProjectIssueViewMode.BOARD) }
                                        )
                                        ViewModeSegmentButton(
                                            icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                                            contentDescription = "Lista agrupada",
                                            isSelected = uiState.viewMode == ProjectIssueViewMode.LIST,
                                            onClick = { onSetViewMode(ProjectIssueViewMode.LIST) }
                                        )
                                    }
                                }

                                // Right-aligned total count ("25 issues")
                                Text(
                                    text = "${uiState.filteredIssues.size} issues",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = KinetyMono,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(
                            thickness = 0.8.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        )

                        // ==========================================
                        // 4. ISSUES CONTENT (GROUPED LIST or KANBAN BOARD)
                        // ==========================================
                        if (uiState.filteredIssues.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                if (uiState.issues.isEmpty()) {
                                    KinetyEmptyState(
                                        title = "Este proyecto aún no tiene issues",
                                        message = "Crea la primera para empezar a organizar el trabajo. Puedes agruparlas por módulo y asignarlas al equipo.",
                                        illustration = KinetyIllustration.EmptyList,
                                        actionLabel = "Crear issue",
                                        onAction = onCreateIssueClick
                                    )
                                } else {
                                    KinetyEmptyState(
                                        title = "Sin resultados",
                                        message = "Ninguna issue coincide con la búsqueda o los filtros.",
                                        illustration = KinetyIllustration.NoResults,
                                        actionLabel = "Quitar filtros",
                                        onAction = onClearFilters
                                    )
                                }
                            }
                        } else if (uiState.viewMode == ProjectIssueViewMode.LIST) {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 14.dp,
                                    end = 14.dp,
                                    top = 10.dp,
                                    bottom = 32.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = uiState.groupedIssues,
                                    key = { (status, _) -> status.rawValue }
                                ) { (status, bucket) ->
                                    KinetyIssueGroupSection(
                                        status = status,
                                        issues = bucket,
                                        isCollapsed = status in uiState.collapsedStatuses,
                                        onToggleCollapse = { onToggleStatusCollapse(status) },
                                        highlightQuery = uiState.searchQuery,
                                        onIssueClick = onIssueClick
                                    )
                                }
                            }
                        } else {
                            // KANBAN BOARD VIEW
                            LazyRow(
                                contentPadding = PaddingValues(
                                    horizontal = 14.dp,
                                    vertical = 12.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = uiState.groupedIssues,
                                    key = { (status, _) -> "board-${status.rawValue}" }
                                ) { (status, bucket) ->
                                    KanbanStatusColumn(
                                        status = status,
                                        issues = bucket,
                                        onIssueClick = onIssueClick
                                    )
                                }
                            }
                        }
                    } else if (uiState.selectedTab == 1) {
                        // ==========================================
                        // GOALS TAB (METAS)
                        // ==========================================
                        if (uiState.goals.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Este proyecto no tiene metas aún.\nToca (+) arriba para crear una meta.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(items = uiState.goals, key = { it.id }) { goal ->
                                    GoalCard(
                                        goal = goal,
                                        onFilterIssues = { onSelectGoalFilter(goal.id, true) },
                                        onEdit = { goalToEdit = goal },
                                        onDelete = { goalToDelete = goal }
                                    )
                                }
                            }
                        }
                    } else {
                        // ==========================================
                        // MODULES TAB
                        // ==========================================
                        if (uiState.modules.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Este proyecto no tiene módulos.\nToca (+) arriba para agregar uno.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(items = uiState.modules, key = { it.id }) { mod ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f))
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outline,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .padding(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Layers,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(12.dp))

                                                Column {
                                                    Text(
                                                        text = mod.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onBackground
                                                    )
                                                    if (mod.description.isNotBlank()) {
                                                        Text(
                                                            text = mod.description,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = "${mod.issueCount} issues asociados",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontFamily = KinetyMono,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }

                                            IconButton(onClick = { moduleToDelete = mod }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Delete,
                                                    contentDescription = "Eliminar módulo",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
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
        }
        KinetyCelebrationHost(celebration)
    }

    // Filters Bottom Sheet
    if (showFiltersSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFiltersSheet = false },
            sheetState = sheetState,
            containerColor = LocalKinetyColors.current.popover
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filtros",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = {
                            onClearFilters()
                            showFiltersSheet = false
                        }
                    ) {
                        Text("Limpiar todo")
                    }
                }

                // Status Filter
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Estado",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IssueStatus.entries.forEach { st ->
                            val selected = uiState.selectedStatusFilter == st
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        onSelectStatusFilter(if (selected) null else st)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IssueStatusIcon(status = st, size = 13.dp)
                                Text(
                                    text = st.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }

                // Priority Filter
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Prioridad",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IssuePriority.entries.forEach { prio ->
                            val selected = uiState.selectedPriorityFilter == prio
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        onSelectPriorityFilter(if (selected) null else prio)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(prio.color)
                                )
                                Text(
                                    text = prio.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }

                // Module Filter
                if (uiState.modules.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Módulo",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.modules.forEach { mod ->
                                val selected = uiState.selectedModuleId == mod.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            else MaterialTheme.colorScheme.surface
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            onSelectModuleFilter(if (selected) null else mod.id)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = mod.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                    }
                }

                // Goal Filter
                if (uiState.goals.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Meta",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.goals.forEach { goal ->
                                val selected = uiState.selectedGoalId == goal.id
                                val gColor = parseHexColorOrDefault(goal.color, MaterialTheme.colorScheme.primary)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (selected) gColor.copy(alpha = 0.22f)
                                            else MaterialTheme.colorScheme.surface
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) gColor else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            onSelectGoalFilter(if (selected) null else goal.id, false)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = goal.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) gColor else MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showCreateGoalDialog && project != null) {
        UpsertGoalDialog(
            initialGoal = null,
            onSave = { name, desc, color, status, targetDate ->
                showCreateGoalDialog = false
                onAddGoal(name, desc, color, status, targetDate)
            },
            onDismiss = { showCreateGoalDialog = false }
        )
    }

    if (goalToEdit != null) {
        val target = goalToEdit!!
        UpsertGoalDialog(
            initialGoal = target,
            onSave = { name, desc, color, status, targetDate ->
                goalToEdit = null
                onUpdateGoal(target.id, name, desc, color, status, targetDate)
            },
            onDismiss = { goalToEdit = null }
        )
    }

    if (goalToDelete != null) {
        val target = goalToDelete!!
        ConfirmDeleteDialog(
            title = "Eliminar meta \"${target.name}\"",
            message = "¿Deseas eliminar esta meta? Las issues vinculadas no se eliminarán.",
            onConfirm = {
                goalToDelete = null
                onDeleteGoal(target.id)
            },
            onDismiss = { goalToDelete = null }
        )
    }

    if (showAddModuleDialog && project != null) {
        AddModuleDialog(
            projectName = project.name,
            onAdd = onAddModule,
            onDismiss = { showAddModuleDialog = false }
        )
    }

    if (moduleToDelete != null) {
        val target = moduleToDelete!!
        ConfirmDeleteDialog(
            title = "Eliminar ${target.name}",
            message = "¿Deseas eliminar este módulo? Los issues asociados no se perderán pero quedarán sin módulo asignado.",
            onConfirm = {
                moduleToDelete = null
                onDeleteModule(target.id)
            },
            onDismiss = { moduleToDelete = null }
        )
    }

    if (showDeleteProjectDialog && project != null) {
        ConfirmDeleteDialog(
            title = "Eliminar ${project.name}",
            message = "¡ADVERTENCIA! Se eliminarán todos los módulos e issues asociados a este proyecto. ¿Continuar?",
            onConfirm = {
                showDeleteProjectDialog = false
                onDeleteProject()
            },
            onDismiss = { showDeleteProjectDialog = false }
        )
    }
}

@Composable
private fun ProjectSectionTabPill(
    icon: ImageVector,
    label: String,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
    val border = if (isSelected) MaterialTheme.colorScheme.outline else Color.Transparent
    val contentColor = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(0.8.dp, border, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = count.toString(),
            fontFamily = KinetyMono,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun WebCompactSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onBackground
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = placeholder }
            )
        }
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Borrar búsqueda", role = Role.Button) { onValueChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Clear,
                    contentDescription = "Borrar búsqueda",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}

@Composable
private fun WebFilterPill(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                else MaterialTheme.colorScheme.surface
            )
            .border(
                1.dp,
                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isActive) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun WebIconFilterButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                else MaterialTheme.colorScheme.surface
            )
            .border(
                1.dp,
                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun ViewModeSegmentButton(
    icon: ImageVector,
    contentDescription: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 28.dp, height = 24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.surfaceVariant
                else Color.Transparent
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isSelected) MaterialTheme.colorScheme.onBackground
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun KanbanStatusColumn(
    status: IssueStatus,
    issues: List<Issue>,
    onIssueClick: (String) -> Unit
) {
    val extra = LocalKinetyColors.current
    val columnShape = RoundedCornerShape(14.dp)
    val borderBrush = Brush.verticalGradient(
        colors = listOf(extra.topBevel.copy(alpha = 0.14f), MaterialTheme.colorScheme.outline)
    )

    Column(
        modifier = Modifier
            .width(268.dp)
            .fillMaxHeight()
            .clip(columnShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = if (extra.isDark) 0.72f else 0.92f))
            .border(1.dp, borderBrush, columnShape)
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IssueStatusIcon(status = status, size = 15.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = status.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = issues.size.toString(),
                fontFamily = KinetyMono,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(items = issues, key = { it.id }) { issue ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f))
                        .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                        .clickable { onIssueClick(issue.id) }
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = issue.code,
                                fontFamily = KinetyMono,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IssueTypeBadge(type = issue.type)
                        }
                        PrioritySignalBadge(priority = issue.priority)
                    }

                    Text(
                        text = issue.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!issue.moduleName.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(5.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = issue.moduleName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }

                        IssueAssigneeAvatar(
                            assigneeName = issue.assigneeName,
                            size = 20.dp
                        )
                    }
                }
            }
        }
    }
}
