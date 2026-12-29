package com.apps.kinety_mobile.ui.screens.issues

import com.apps.kinety_mobile.platform.matchesSearch
import com.apps.kinety_mobile.ui.theme.rememberKinetyHaptics
import com.apps.kinety_mobile.ui.theme.KinetyMono
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.screens.projects.WebCompactSearchField
import com.apps.kinety_mobile.ui.components.SkeletonList
import com.apps.kinety_mobile.ui.components.KinetyConfirmDialog
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.backhandler.BackHandler
import com.apps.kinety_mobile.platform.formatUtcDate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.IssueGoal
import com.apps.kinety_mobile.data.model.IssueLabel
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueType
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.model.User
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.ui.components.MentionSuggestionsStrip
import com.apps.kinety_mobile.ui.components.appendMentionTrigger
import com.apps.kinety_mobile.ui.components.detectActiveMentionQuery
import com.apps.kinety_mobile.ui.components.insertMentionAtEnd
import com.apps.kinety_mobile.ui.components.memberMentionHandle
import com.apps.kinety_mobile.ui.components.parseHexColorOrDefault

@Composable
fun UpsertIssueRoute(
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val viewModel: UpsertIssueViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val haptics = rememberKinetyHaptics()
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                UpsertIssueUiEvent.Saved -> {
                    haptics.confirm()
                    onSaved()
                }
            }
        }
    }
    LaunchedEffect(uiState.errorMessage) {
        if (uiState.errorMessage != null) haptics.reject()
    }

    UpsertIssueScreen(
        uiState = uiState,
        onBack = onBack,
        onSelectProject = viewModel::selectProject,
        onToggleModule = viewModel::toggleModule,
        onSelectGoal = viewModel::selectGoal,
        onToggleLabel = viewModel::toggleLabel,
        onSelectAssignee = viewModel::selectAssignee,
        onAssignToMe = viewModel::assignToMe,
        onTitleChange = viewModel::onTitleChange,
        onDescriptionChange = viewModel::onDescriptionChange,
        onSelectPriority = viewModel::selectPriority,
        onSelectStatus = viewModel::selectStatus,
        onSelectType = viewModel::selectType,
        onDueDateChange = viewModel::onDueDateChange,
        onReviewedChange = viewModel::onReviewedChange,
        onReviewNotesChange = viewModel::onReviewNotesChange,
        onSave = viewModel::saveIssue
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun UpsertIssueScreen(
    uiState: UpsertIssueUiState,
    onBack: () -> Unit,
    onSelectProject: (Project) -> Unit,
    onToggleModule: (ProjectModule) -> Unit,
    onSelectGoal: (IssueGoal?) -> Unit,
    onToggleLabel: (IssueLabel) -> Unit,
    onSelectAssignee: (User?) -> Unit,
    onAssignToMe: () -> Unit,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onSelectPriority: (IssuePriority) -> Unit,
    onSelectStatus: (IssueStatus) -> Unit,
    onSelectType: (IssueType) -> Unit,
    onDueDateChange: (String?) -> Unit,
    onReviewedChange: (Boolean) -> Unit,
    onReviewNotesChange: (String) -> Unit,
    onSave: () -> Unit
) {
    var isProjectDropdownExpanded by remember { mutableStateOf(false) }
    var isGoalDropdownExpanded by remember { mutableStateOf(false) }
    var isAssigneeDropdownExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showAllStatuses by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    var showDiscardDialog by remember { mutableStateOf(false) }

    // Cambios sin guardar: se compara con lo que había al terminar de cargar.
    val snapshot = listOf(
        uiState.title, uiState.description, uiState.priority, uiState.status, uiState.type,
        uiState.selectedProject?.id, uiState.selectedAssignee?.id, uiState.dueDate,
        uiState.selectedModuleIds, uiState.selectedLabelIds, uiState.selectedGoal?.id,
        uiState.reviewed, uiState.reviewNotes
    )
    var initialSnapshot by remember { mutableStateOf<List<Any?>?>(null) }
    LaunchedEffect(uiState.isLoading) {
        if (!uiState.isLoading && initialSnapshot == null) initialSnapshot = snapshot
    }
    val hasUnsavedChanges = initialSnapshot != null && initialSnapshot != snapshot && !uiState.isSaving
    val requestBack = { if (hasUnsavedChanges) showDiscardDialog = true else onBack() }
    BackHandler(enabled = hasUnsavedChanges) { showDiscardDialog = true }

    if (showDiscardDialog) {
        KinetyConfirmDialog(
            title = if (uiState.isEditMode) "¿Descartar los cambios?" else "¿Descartar la issue?",
            message = if (uiState.isEditMode) {
                "Los cambios que hiciste en esta issue no se guardarán."
            } else {
                "Lo que escribiste no se guardará."
            },
            confirmLabel = "Descartar",
            dismissLabel = "Seguir editando",
            destructive = true,
            onConfirm = onBack,
            onDismiss = { showDiscardDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEditMode) "Editar issue" else "Nueva issue",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                navigationIcon = {
                    IconButton(onClick = requestBack) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = if (hasUnsavedChanges) "Cerrar sin guardar" else "Cerrar",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            // Acción principal fija sobre el teclado: siempre visible mientras escribes.
            if (!uiState.isLoading) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    if (uiState.errorMessage != null) {
                        Text(
                            text = uiState.errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Assertive }
                        )
                    }
                    Button(
                        onClick = onSave,
                        enabled = !uiState.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (uiState.isEditMode) "Guardando…" else "Creando…",
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            Text(
                                text = if (uiState.isEditMode) "Guardar cambios" else "Crear issue",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (uiState.isLoading) {
            SkeletonList(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                count = 4,
                lines = 1
            )
        } else {
            val scrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(scrollState)
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Project Selector
                Column {
                    SectionLabel("PROYECTO *")
                    Spacer(modifier = Modifier.height(6.dp))
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .clickable(enabled = !uiState.isEditMode, onClickLabel = "Elegir proyecto", role = Role.Button) { isProjectDropdownExpanded = true }
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.selectedProject?.let { "${it.name} · ${it.key}" } ?: "Elegir proyecto",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                            if (!uiState.isEditMode) {
                                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        if (isProjectDropdownExpanded) {
                            ProjectPickerSheet(
                                projects = uiState.projects,
                                selectedId = uiState.selectedProject?.id,
                                onSelect = { proj ->
                                    onSelectProject(proj)
                                    isProjectDropdownExpanded = false
                                },
                                onDismiss = { isProjectDropdownExpanded = false }
                            )
                        }
                    }
                }

                // Issue Type Selector
                Column {
                    SectionLabel("TIPO")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IssueType.entries.forEach { t ->
                            val isSelected = uiState.type == t
                            val accent = MaterialTheme.colorScheme.primary
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, if (isSelected) accent else MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelectType(t) }
                                    .heightIn(min = 44.dp)
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (t == IssueType.ISSUE) Icons.Outlined.BugReport else Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = t.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Title Input
                OutlinedTextField(
                    value = uiState.title,
                    onValueChange = onTitleChange,
                    label = { Text("Título *") },
                    placeholder = { Text("Ej.: El botón Guardar no responde en Ajustes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Description Input with @mentions support
                val descMentionQuery = detectActiveMentionQuery(uiState.description)
                MentionSuggestionsStrip(
                    members = uiState.projectMembers,
                    query = descMentionQuery,
                    onSelect = { user ->
                        onDescriptionChange(
                            insertMentionAtEnd(uiState.description, memberMentionHandle(user))
                        )
                    }
                )
                OutlinedTextField(
                    value = uiState.description,
                    onValueChange = onDescriptionChange,
                    label = { Text("Descripción") },
                    placeholder = { Text("Qué pasa, qué esperabas y cómo reproducirlo… usa @ para mencionar") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = if (uiState.projectMembers.isNotEmpty()) {
                        {
                            TextButton(
                                onClick = {
                                    onDescriptionChange(appendMentionTrigger(uiState.description))
                                }
                            ) {
                                Text(
                                    text = "@",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else null
                )

                // Priority Selection Chips
                Column {
                    SectionLabel("PRIORIDAD")
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IssuePriority.entries.forEach { prio ->
                            val isSelected = uiState.priority == prio
                            val bgColor = if (isSelected) prio.color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
                            val borderColor = if (isSelected) prio.color else MaterialTheme.colorScheme.outline

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bgColor)
                                    .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelectPriority(prio) }
                                    .heightIn(min = 40.dp)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = (if (isSelected) "✓ " else "") + prio.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) prio.color else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Status Selection Chips
                Column {
                    SectionLabel(if (uiState.isEditMode) "ESTADO" else "ESTADO INICIAL")
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val visibleStatuses = if (uiState.isEditMode || showAllStatuses) {
                            IssueStatus.entries
                        } else {
                            IssueStatus.entries.filter { it == IssueStatus.BACKLOG || it == IssueStatus.TODO || it == uiState.status }
                        }
                        visibleStatuses.forEach { st ->
                            val isSelected = uiState.status == st
                            val bgColor = if (isSelected) st.color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
                            val borderColor = if (isSelected) st.color else MaterialTheme.colorScheme.outline

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bgColor)
                                    .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelectStatus(st) }
                                    .heightIn(min = 40.dp)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = (if (isSelected) "✓ " else "") + st.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) st.color else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!uiState.isEditMode && !showAllStatuses) {
                            TextButton(onClick = { showAllStatuses = true }, modifier = Modifier.heightIn(min = 40.dp)) {
                                Text("Más estados", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Due Date Picker Row
                Column {
                    SectionLabel("FECHA LÍMITE (OPCIONAL)")
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = if (uiState.dueDate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = uiState.dueDate ?: "Sin fecha límite",
                                color = if (uiState.dueDate != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (uiState.dueDate != null) {
                            IconButton(
                                onClick = { onDueDateChange(null) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Quitar fecha",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Multi-Modules Selector
                if (uiState.modules.isNotEmpty()) {
                    Column {
                        SectionLabel("MÓDULOS (Selección múltiple)")
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.modules.forEach { mod ->
                                val isSelected = mod.id in uiState.selectedModuleIds
                                val modColor = parseHexColorOrDefault(mod.color, MaterialTheme.colorScheme.primary)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) modColor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
                                        .border(1.dp, if (isSelected) modColor else MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                        .clickable { onToggleModule(mod) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(modColor)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = mod.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Goal Selector
                if (uiState.projectGoals.isNotEmpty()) {
                    Column {
                        SectionLabel("META / GOAL (Opcional)")
                        Spacer(modifier = Modifier.height(6.dp))
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                    .clickable { isGoalDropdownExpanded = true }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Flag,
                                        contentDescription = null,
                                        tint = if (uiState.selectedGoal != null) {
                                            parseHexColorOrDefault(uiState.selectedGoal.color, MaterialTheme.colorScheme.primary)
                                        } else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = uiState.selectedGoal?.name ?: "Sin meta asociada",
                                        color = if (uiState.selectedGoal != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            DropdownMenu(
                                expanded = isGoalDropdownExpanded,
                                onDismissRequest = { isGoalDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Sin meta") },
                                    onClick = {
                                        onSelectGoal(null)
                                        isGoalDropdownExpanded = false
                                    }
                                )
                                uiState.projectGoals.forEach { goal ->
                                    DropdownMenuItem(
                                        text = { Text("${goal.name} (${goal.progressPercent}%)") },
                                        onClick = {
                                            onSelectGoal(goal)
                                            isGoalDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Labels Selector
                if (uiState.projectLabels.isNotEmpty()) {
                    Column {
                        SectionLabel("ETIQUETAS (Opcional)")
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.projectLabels.forEach { label ->
                                val isSelected = label.id in uiState.selectedLabelIds
                                val labelColor = parseHexColorOrDefault(label.color, MaterialTheme.colorScheme.primary)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isSelected) labelColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant)
                                        .border(1.dp, if (isSelected) labelColor else MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                                        .clickable { onToggleLabel(label) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(labelColor)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = label.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) labelColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Assignee Selector
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel("ASIGNADO A (Miembros del proyecto)")
                        val isAssignedToMe = uiState.currentUserId.isNotBlank() &&
                            uiState.selectedAssignee?.id == uiState.currentUserId
                        if (uiState.currentUserId.isNotBlank() && !isAssignedToMe) {
                            Text(
                                text = "Asignarme a mí",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onAssignToMe)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .clickable { isAssigneeDropdownExpanded = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                val assignee = uiState.selectedAssignee
                                if (assignee != null) {
                                    val memberColor = parseHexColorOrDefault(
                                        assignee.color,
                                        MaterialTheme.colorScheme.primary
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(memberColor.copy(alpha = 0.22f))
                                            .border(1.dp, memberColor.copy(alpha = 0.5f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = assignee.initials.ifBlank { assignee.name.take(1).uppercase() },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = memberColor
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = assignee.name,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Medium,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        if (assignee.email.isNotBlank()) {
                                            Text(
                                                text = assignee.email,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.PersonOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (uiState.isLoadingMembers) "Cargando miembros…" else "Sin asignar",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            Icon(
                                Icons.Outlined.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = isAssigneeDropdownExpanded,
                            onDismissRequest = { isAssigneeDropdownExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sin asignar") },
                                onClick = {
                                    onSelectAssignee(null)
                                    isAssigneeDropdownExpanded = false
                                }
                            )
                            uiState.projectMembers.forEach { member ->
                                val memberColor = parseHexColorOrDefault(member.color, MaterialTheme.colorScheme.primary)
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(memberColor.copy(alpha = 0.22f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = member.initials.ifBlank { member.name.take(1).uppercase() },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = memberColor
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                val displayName = if (member.id == uiState.currentUserId) "${member.name} (Tú)" else member.name
                                                Text(displayName, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                                                if (member.email.isNotBlank()) {
                                                    Text(
                                                        member.email,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onClick = {
                                        onSelectAssignee(member)
                                        isAssigneeDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Review Status (in edit mode)
                if (uiState.isEditMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = null,
                                    tint = if (uiState.reviewed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Marcada como revisada",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Switch(
                                checked = uiState.reviewed,
                                onCheckedChange = onReviewedChange
                            )
                        }
                        if (uiState.reviewed || uiState.reviewNotes.isNotBlank()) {
                            OutlinedTextField(
                                value = uiState.reviewNotes,
                                onValueChange = onReviewNotesChange,
                                label = { Text("Notas de revisión") },
                                placeholder = { Text("Comentarios de QA o validación…") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                                                        onDueDateChange(formatUtcDate(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Selector de proyecto en hoja inferior, con búsqueda cuando hay muchos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectPickerSheet(
    projects: List<Project>,
    selectedId: String?,
    onSelect: (Project) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(projects, query) {
        projects.filter { matchesSearch(it.name, query) || matchesSearch(it.key, query) }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        shape = KinetyRadius.sheet
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(
                "Elegir proyecto",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            if (projects.size > 6) {
                Spacer(modifier = Modifier.height(12.dp))
                WebCompactSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Buscar proyecto",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                Text(
                    "Ningún proyecto coincide con «$query».",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(filtered, key = { it.id }) { proj ->
                    val isSelected = proj.id == selectedId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(proj) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(parseHexColorOrDefault(proj.color, MaterialTheme.colorScheme.primary))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            proj.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            proj.key,
                            fontFamily = KinetyMono,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Outlined.Check, contentDescription = "Seleccionado", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
