package com.apps.kinety_mobile.ui.screens.issues

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueType
import com.apps.kinety_mobile.data.model.User
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.ui.components.ConfirmDeleteDialog
import com.apps.kinety_mobile.ui.components.MentionHighlightedText
import com.apps.kinety_mobile.ui.components.MentionSuggestionsStrip
import com.apps.kinety_mobile.ui.components.PriorityBadge
import com.apps.kinety_mobile.ui.components.StatusChip
import com.apps.kinety_mobile.ui.components.StatusSelectorDialog
import com.apps.kinety_mobile.ui.components.appendMentionTrigger
import com.apps.kinety_mobile.ui.components.detectActiveMentionQuery
import com.apps.kinety_mobile.ui.components.insertMentionAtEnd
import com.apps.kinety_mobile.ui.components.memberMentionHandle
import com.apps.kinety_mobile.ui.components.parseHexColorOrDefault
import com.apps.kinety_mobile.ui.theme.StatusDone
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun IssueDetailRoute(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenIssue: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val viewModel: IssueDetailViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri) ?: "image/jpeg"
                var filename = "adjunto_${System.currentTimeMillis()}"
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && cursor.moveToFirst()) {
                        filename = cursor.getString(nameIdx) ?: filename
                    }
                }
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    viewModel.uploadAttachment(filename, mime, bytes)
                }
            } catch (_: Exception) {
                // Handled gracefully
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is IssueDetailUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                IssueDetailUiEvent.IssueDeleted -> onBack()
            }
        }
    }

    IssueDetailScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onEdit = onEdit,
        onOpenIssue = onOpenIssue,
        onOpenExternalUrl = { url ->
            if (url.isNotBlank()) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        },
        onPickAttachment = { filePickerLauncher.launch("*/*") },
        onUpdateStatus = viewModel::updateStatus,
        onUpdatePriority = viewModel::updatePriority,
        onUpdateAssignee = viewModel::updateAssignee,
        onAssignToMe = viewModel::assignToMe,
        onUpdateDueDate = viewModel::updateDueDate,
        onUpdateReview = viewModel::updateReview,
        onToggleLabel = viewModel::toggleLabel,
        onCreateLabel = viewModel::createAndAttachLabel,
        onNewSubtaskChange = viewModel::onNewSubtaskInputChange,
        onAddSubtask = viewModel::addSubtask,
        onToggleSubtaskDone = viewModel::toggleSubtaskDone,
        onUnlinkParent = viewModel::unlinkParent,
        onAddDependency = viewModel::addDependency,
        onRemoveDependency = viewModel::removeDependency,
        onDeleteAttachment = viewModel::deleteAttachment,
        onCommentInputChange = viewModel::onCommentInputChange,
        onSubmitComment = viewModel::submitComment,
        onDeleteComment = viewModel::deleteComment,
        onToggleReaction = viewModel::toggleCommentReaction,
        onLoadVersions = viewModel::loadVersions,
        onRestoreVersion = viewModel::restoreVersion,
        onDeleteIssue = viewModel::deleteIssue
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IssueDetailScreen(
    uiState: IssueDetailUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenIssue: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onPickAttachment: () -> Unit,
    onUpdateStatus: (IssueStatus) -> Unit,
    onUpdatePriority: (IssuePriority) -> Unit,
    onUpdateAssignee: (User?) -> Unit,
    onAssignToMe: () -> Unit,
    onUpdateDueDate: (String?) -> Unit,
    onUpdateReview: (Boolean, String) -> Unit,
    onToggleLabel: (String) -> Unit,
    onCreateLabel: (String, String) -> Unit,
    onNewSubtaskChange: (String) -> Unit,
    onAddSubtask: () -> Unit,
    onToggleSubtaskDone: (Issue) -> Unit,
    onUnlinkParent: () -> Unit,
    onAddDependency: (String, String) -> Unit,
    onRemoveDependency: (String) -> Unit,
    onDeleteAttachment: (String) -> Unit,
    onCommentInputChange: (String) -> Unit,
    onSubmitComment: () -> Unit,
    onDeleteComment: (String) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onLoadVersions: () -> Unit,
    onRestoreVersion: (String) -> Unit,
    onDeleteIssue: () -> Unit
) {
    var showStatusDialog by remember { mutableStateOf(false) }
    var showPriorityDialog by remember { mutableStateOf(false) }
    var showAssigneeDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var showLabelsDialog by remember { mutableStateOf(false) }
    var showDependencyDialog by remember { mutableStateOf(false) }
    var showVersionsDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var activityExpanded by remember { mutableStateOf(false) }

    val issue = uiState.issue

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = issue?.code ?: "Detalle",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (issue?.aiGenerated == true) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("AI", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    if (issue != null) {
                        if (uiState.isRemoteMode) {
                            IconButton(
                                onClick = {
                                    onLoadVersions()
                                    showVersionsDialog = true
                                }
                            ) {
                                Icon(Icons.Default.History, contentDescription = "Historial", tint = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        IconButton(onClick = { onEdit(issue.id) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (issue == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("El issue no existe o fue eliminado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val scrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Parent Breadcrumb (if subtask)
                if (!issue.parentId.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                            .clickable { onOpenIssue(issue.parentId) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Subtarea de ${issue.parentCode ?: "Issue padre"}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (uiState.isRemoteMode) {
                            IconButton(onClick = onUnlinkParent, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Desvincular", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }

                // Status & Priority Quick Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("ESTADO (Toca)", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            StatusChip(status = issue.status, onClick = { showStatusDialog = true })
                        }
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.clickable { showPriorityDialog = true }) {
                            Text("PRIORIDAD (Toca)", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            PriorityBadge(priority = issue.priority)
                        }
                    }
                }

                // Title
                Text(
                    text = issue.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // Chips Strip: Type + Project + Modules + Goal + Due Date
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Type chip
                    MetaPill(
                        icon = if (issue.type == IssueType.ISSUE) Icons.Default.BugReport else Icons.Default.AutoAwesome,
                        text = issue.type.displayName,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    // Project chip
                    MetaPill(
                        icon = Icons.Default.Folder,
                        text = issue.projectName.ifBlank { "Proyecto" },
                        tint = MaterialTheme.colorScheme.primary
                    )
                    // Multi-modules
                    val mods = issue.modules.ifEmpty {
                        if (!issue.moduleName.isNullOrBlank()) {
                            listOf(
                                com.apps.kinety_mobile.data.model.ProjectModule(
                                    id = issue.moduleId ?: "",
                                    projectId = issue.projectId,
                                    name = issue.moduleName
                                )
                            )
                        } else emptyList()
                    }
                    mods.forEach { mod ->
                        MetaPill(
                            icon = Icons.Default.Layers,
                            text = mod.name,
                            tint = parseHexColorOrDefault(mod.color, MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                    }
                    // Goal chip
                    val goalLabel = issue.goal?.let { "${it.name} (${it.progressPercent}%)" } ?: issue.goalName
                    if (!goalLabel.isNullOrBlank()) {
                        MetaPill(
                            icon = Icons.Default.Flag,
                            text = goalLabel,
                            tint = parseHexColorOrDefault(issue.goal?.color, MaterialTheme.colorScheme.primary)
                        )
                    }
                    // Due Date chip (interactive)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .clickable { showDatePicker = true }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = if (issue.dueDate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = issue.dueDate ?: "Sin fecha límite",
                                fontSize = 11.5.sp,
                                color = if (issue.dueDate != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Labels Section
                DetailCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DetailSectionTitle("ETIQUETAS (${issue.labels.size})")
                        if (uiState.isRemoteMode) {
                            TextButton(onClick = { showLabelsDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Gestionar", fontSize = 12.sp)
                            }
                        }
                    }
                    if (issue.labels.isEmpty()) {
                        Text("Sin etiquetas asignadas.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            issue.labels.forEach { label ->
                                val c = parseHexColorOrDefault(label.color, MaterialTheme.colorScheme.primary)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(c.copy(alpha = 0.18f))
                                        .border(1.dp, c.copy(alpha = 0.6f), RoundedCornerShape(50))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(c))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(label.name, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = c)
                                }
                            }
                        }
                    }
                }

                // Description Section
                DetailCard {
                    DetailSectionTitle("DESCRIPCIÓN")
                    Spacer(modifier = Modifier.height(6.dp))
                    MentionHighlightedText(
                        text = if (issue.description.isNotBlank()) issue.description else "Sin descripción adicional.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 22.sp
                    )
                }

                // People, Review & Timestamps Card
                DetailCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val isAssignedToMe = uiState.currentUserId.isNotBlank() &&
                            issue.assigneeId == uiState.currentUserId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { showAssigneeDialog = true }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Asignado a: ", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = issue.assigneeName ?: "Sin asignar",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (uiState.currentUserId.isNotBlank() && !isAssignedToMe) {
                                Text(
                                    text = "Asignarme",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                        .clickable(onClick = onAssignToMe)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (!issue.creatorName.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Creado por: ", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(issue.creatorName, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (issue.reviewed) StatusDone.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .clickable { showReviewDialog = true }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = if (issue.reviewed) StatusDone else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (issue.reviewed) "Revisada / Aprobada" else "Pendiente de revisión (Toca)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (issue.reviewed) StatusDone else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (issue.reviewNotes.isNotBlank()) {
                                        Text(
                                            text = issue.reviewNotes,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Actualizado: ${dateFormat.format(Date(issue.updatedAt))}",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Subtasks Section (only for root issues, backend disallows nested subtasks)
                if (issue.parentId.isNullOrBlank()) {
                    DetailCard {
                        val doneCount = uiState.subtasks.count { it.status == IssueStatus.DONE }.coerceAtLeast(issue.subtasksDone)
                        val totalCount = uiState.subtasks.size.coerceAtLeast(issue.subtasksTotal)
                        DetailSectionTitle("SUBTAREAS ($doneCount/$totalCount)")
                        Spacer(modifier = Modifier.height(8.dp))

                        if (uiState.subtasks.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                uiState.subtasks.forEach { sub ->
                                    val isDone = sub.status == IssueStatus.DONE
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                            .clickable { onOpenIssue(sub.id) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { onToggleSubtaskDone(sub) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                contentDescription = "Completar subtarea",
                                                tint = if (isDone) StatusDone else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = sub.code,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = sub.title,
                                            fontSize = 13.sp,
                                            color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (uiState.isRemoteMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = uiState.newSubtaskInput,
                                    onValueChange = onNewSubtaskChange,
                                    placeholder = { Text("Nueva subtarea…", fontSize = 13.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                IconButton(
                                    onClick = onAddSubtask,
                                    enabled = uiState.newSubtaskInput.isNotBlank()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Agregar subtarea", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                // Dependencies Section
                DetailCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DetailSectionTitle("DEPENDENCIAS (${issue.blocks.size + issue.blockedBy.size})")
                        if (uiState.isRemoteMode) {
                            TextButton(onClick = { showDependencyDialog = true }) {
                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Vincular", fontSize = 12.sp)
                            }
                        }
                    }

                    if (issue.blockedBy.isEmpty() && issue.blocks.isEmpty()) {
                        Text("Sin bloqueos ni dependencias.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (issue.blockedBy.isNotEmpty()) {
                                Text("Bloqueada por:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                                issue.blockedBy.forEach { ref ->
                                    DependencyRow(
                                        code = ref.code,
                                        title = ref.title,
                                        canRemove = uiState.isRemoteMode,
                                        onOpen = { onOpenIssue(ref.id) },
                                        onRemove = { onRemoveDependency(ref.id) }
                                    )
                                }
                            }
                            if (issue.blocks.isNotEmpty()) {
                                Text("Bloquea a:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                issue.blocks.forEach { ref ->
                                    DependencyRow(
                                        code = ref.code,
                                        title = ref.title,
                                        canRemove = uiState.isRemoteMode,
                                        onOpen = { onOpenIssue(ref.id) },
                                        onRemove = { onRemoveDependency(ref.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Attachments Section
                DetailCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DetailSectionTitle("ADJUNTOS (${issue.attachments.size})")
                        if (uiState.isRemoteMode) {
                            TextButton(
                                onClick = onPickAttachment,
                                enabled = !uiState.isUploadingAttachment
                            ) {
                                if (uiState.isUploadingAttachment) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Subir", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    if (issue.attachments.isEmpty()) {
                        Text("Sin archivos adjuntos (imágenes o videos).", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            issue.attachments.forEach { att ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                        .clickable { onOpenExternalUrl(att.url) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = att.filename,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${formatFileSize(att.sizeBytes)} • ${att.contentType}",
                                                fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (uiState.isRemoteMode) {
                                        IconButton(onClick = { onDeleteAttachment(att.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Eliminar adjunto", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Comments Section
                DetailCard {
                    DetailSectionTitle("COMENTARIOS (${uiState.comments.size})")
                    Spacer(modifier = Modifier.height(10.dp))

                    if (uiState.comments.isEmpty()) {
                        Text("Sé el primero en comentar en este issue.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            uiState.comments.forEach { comment ->
                                val authorColor = parseHexColorOrDefault(comment.authorColor, MaterialTheme.colorScheme.primary)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(authorColor.copy(alpha = 0.22f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(comment.authorInitials, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = authorColor)
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(comment.authorName, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                                if (comment.createdAt.isNotBlank()) {
                                                    Text(
                                                        text = comment.createdAt.take(16).replace("T", " "),
                                                        fontSize = 10.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                        if (uiState.isRemoteMode && comment.authorId == uiState.currentUserId) {
                                            IconButton(onClick = { onDeleteComment(comment.id) }, modifier = Modifier.size(24.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }

                                    MentionHighlightedText(
                                        text = comment.body,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 19.sp
                                    )

                                    // Reactions row
                                    if (uiState.isRemoteMode) {
                                        val quickEmojis = listOf("👍", "❤️", "🎉", "👀", "🚀")
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            comment.reactionGroups.forEach { group ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(
                                                            if (group.me) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                                            else MaterialTheme.colorScheme.surfaceVariant
                                                        )
                                                        .border(
                                                            1.dp,
                                                            if (group.me) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                            RoundedCornerShape(50)
                                                        )
                                                        .clickable { onToggleReaction(comment.id, group.emoji) }
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Text("${group.emoji} ${group.count}", fontSize = 11.sp)
                                                }
                                            }
                                            quickEmojis.filter { e -> comment.reactionGroups.none { it.emoji == e } }.take(3).forEach { emoji ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                                        .clickable { onToggleReaction(comment.id, emoji) }
                                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                                ) {
                                                    Text(emoji, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.isRemoteMode) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val commentMentionQuery = detectActiveMentionQuery(uiState.commentInput)
                        MentionSuggestionsStrip(
                            members = uiState.projectMembers,
                            query = commentMentionQuery,
                            onSelect = { user ->
                                onCommentInputChange(
                                    insertMentionAtEnd(uiState.commentInput, memberMentionHandle(user))
                                )
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = uiState.commentInput,
                                onValueChange = onCommentInputChange,
                                placeholder = { Text("Escribe un comentario… usa @ para mencionar", fontSize = 13.sp) },
                                maxLines = 4,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                trailingIcon = if (uiState.projectMembers.isNotEmpty()) {
                                    {
                                        TextButton(
                                            onClick = {
                                                onCommentInputChange(appendMentionTrigger(uiState.commentInput))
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
                            IconButton(
                                onClick = onSubmitComment,
                                enabled = uiState.commentInput.isNotBlank() && !uiState.isSubmittingComment
                            ) {
                                if (uiState.isSubmittingComment) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                // Activity Log Section (collapsible)
                if (issue.activity.isNotEmpty()) {
                    DetailCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activityExpanded = !activityExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DetailSectionTitle("ACTIVIDAD (${issue.activity.size})")
                            Icon(
                                imageVector = if (activityExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (activityExpanded) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                issue.activity.forEach { ev ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 4.dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${ev.actorName}: ${ev.text}",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (ev.createdAt.isNotBlank()) {
                                                Text(
                                                    text = ev.createdAt.take(16).replace("T", " "),
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Monospace,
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

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showStatusDialog && issue != null) {
        StatusSelectorDialog(
            currentStatus = issue.status,
            onStatusSelected = { newStatus ->
                showStatusDialog = false
                onUpdateStatus(newStatus)
            },
            onDismiss = { showStatusDialog = false }
        )
    }

    if (showPriorityDialog && issue != null) {
        PrioritySelectorDialog(
            currentPriority = issue.priority,
            onPrioritySelected = { newPrio ->
                showPriorityDialog = false
                onUpdatePriority(newPrio)
            },
            onDismiss = { showPriorityDialog = false }
        )
    }

    if (showAssigneeDialog && issue != null) {
        AssigneeSelectorDialog(
            members = uiState.projectMembers,
            currentAssigneeId = issue.assigneeId,
            currentUserId = uiState.currentUserId,
            onSelect = { selected ->
                showAssigneeDialog = false
                onUpdateAssignee(selected)
            },
            onDismiss = { showAssigneeDialog = false }
        )
    }

    if (showDatePicker && issue != null) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onUpdateDueDate(sdf.format(Date(millis)))
                        }
                        showDatePicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                Row {
                    if (issue.dueDate != null) {
                        TextButton(
                            onClick = {
                                onUpdateDueDate(null)
                                showDatePicker = false
                            }
                        ) { Text("Quitar") }
                    }
                    TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showReviewDialog && issue != null) {
        ReviewIssueDialog(
            initialReviewed = issue.reviewed,
            initialNotes = issue.reviewNotes,
            onSave = { rev, notes ->
                showReviewDialog = false
                onUpdateReview(rev, notes)
            },
            onDismiss = { showReviewDialog = false }
        )
    }

    if (showLabelsDialog && issue != null) {
        LabelsManagerDialog(
            projectLabels = uiState.projectLabels,
            attachedLabelIds = issue.labels.map { it.id }.toSet(),
            onToggleLabel = onToggleLabel,
            onCreateLabel = onCreateLabel,
            onDismiss = { showLabelsDialog = false }
        )
    }

    if (showDependencyDialog && issue != null) {
        val existingIds = (issue.blocks.map { it.id } + issue.blockedBy.map { it.id } + issue.id).toSet()
        AddDependencyDialog(
            candidates = uiState.projectIssues.filter { it.id !in existingIds },
            onAdd = onAddDependency,
            onDismiss = { showDependencyDialog = false }
        )
    }

    if (showVersionsDialog && issue != null) {
        IssueVersionsDialog(
            versions = uiState.versions,
            isLoading = uiState.isLoadingVersions,
            onRestore = onRestoreVersion,
            onDismiss = { showVersionsDialog = false }
        )
    }

    if (showDeleteDialog && issue != null) {
        ConfirmDeleteDialog(
            title = "Eliminar ${issue.code}",
            message = "¿Estás seguro de que deseas eliminar este issue? Esta acción no se puede deshacer.",
            onConfirm = {
                showDeleteDialog = false
                onDeleteIssue()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
private fun DetailCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        content()
    }
}

@Composable
private fun DetailSectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun MetaPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: androidx.compose.ui.graphics.Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(text = text, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun DependencyRow(
    code: String,
    title: String,
    canRemove: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(9.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = code,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (canRemove) {
            IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Quitar", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
