package com.apps.kinety_mobile.ui.screens.tickets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.Ticket
import com.apps.kinety_mobile.data.model.TicketMessage
import com.apps.kinety_mobile.data.model.TicketSeverity
import com.apps.kinety_mobile.data.model.TicketStatus
import com.apps.kinety_mobile.data.model.TicketText
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.platform.formatRelativeIso
import com.apps.kinety_mobile.ui.components.KinetyBackdrop
import com.apps.kinety_mobile.ui.components.KinetyErrorState
import com.apps.kinety_mobile.ui.components.SkeletonList
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.theme.KinetySpacing

@Composable
fun TicketDetailRoute(
    onBack: () -> Unit,
    onOpenIssue: (String) -> Unit
) {
    val viewModel: TicketDetailViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is TicketDetailEvent.Message -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    TicketDetailScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onReplyChange = viewModel::onReplyChange,
        onSendReply = viewModel::sendReply,
        onSetStatus = viewModel::setStatus,
        onSetSeverity = viewModel::setSeverity,
        onAssignToMe = viewModel::assignToMe,
        onUnassign = viewModel::unassign,
        onPromote = viewModel::promote,
        onOpenIssue = onOpenIssue
    )
}

private enum class TicketDialog { Status, Severity, Reject, Promote }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TicketDetailScreen(
    uiState: TicketDetailUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onReplyChange: (String) -> Unit,
    onSendReply: () -> Unit,
    onSetStatus: (String, String?) -> Unit,
    onSetSeverity: (String) -> Unit,
    onAssignToMe: () -> Unit,
    onUnassign: () -> Unit,
    onPromote: (String) -> Unit,
    onOpenIssue: (String) -> Unit
) {
    var dialog by remember { mutableStateOf<TicketDialog?>(null) }
    val ticket = uiState.ticket

    KinetyBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = KinetySpacing.sm, vertical = KinetySpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(KinetySpacing.touchTarget)) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver")
                    }
                    Text(
                        text = ticket?.shortCode ?: "Ticket",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = CodeFont),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            bottomBar = {
                if (ticket != null) ReplyBar(uiState, onReplyChange, onSendReply)
            }
        ) { innerPadding ->
            when {
                uiState.isLoading -> SkeletonList(
                    modifier = Modifier.padding(innerPadding).padding(KinetySpacing.screen),
                    count = 3,
                    lines = 3
                )
                ticket == null -> KinetyErrorState(
                    modifier = Modifier.padding(innerPadding),
                    message = uiState.error,
                    onRetry = onRetry
                )
                else -> PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize().padding(innerPadding)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = KinetySpacing.screen, vertical = KinetySpacing.md),
                        verticalArrangement = Arrangement.spacedBy(KinetySpacing.lg)
                    ) {
                        item { Header(ticket) }
                        item {
                            Actions(
                                uiState = uiState,
                                onAssignToMe = onAssignToMe,
                                onUnassign = onUnassign,
                                onOpenDialog = { dialog = it },
                                onOpenIssue = onOpenIssue
                            )
                        }
                        item { Details(ticket, uiState) }
                        if (ticket.description.isNotBlank()) {
                            item { Section("Descripción") { SelectionContainer { Body(ticket.description) } } }
                        }
                        if (ticket.stacktrace != null || ticket.consoleErrors.isNotEmpty() || ticket.serverLogs.isNotEmpty()) {
                            item { Diagnostics(ticket) }
                        }
                        if (ticket.attachments.isNotEmpty()) {
                            item {
                                Section("Adjuntos (${ticket.attachments.size})") {
                                    ticket.attachments.forEach { a ->
                                        Text(
                                            "${a.filename} · ${formatSize(a.sizeBytes)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        item { Section("Conversación") { Conversation(ticket) } }
                    }
                }
            }
        }
    }

    if (ticket != null) {
        when (dialog) {
            TicketDialog.Status -> OptionDialog(
                title = "Cambiar estado",
                options = TicketStatus.assignable.map { it to TicketStatus.label(it, null, ticket.isBackend) },
                selected = ticket.status,
                onSelect = { value ->
                    dialog = null
                    if (value == TicketStatus.REJECTED) dialog = TicketDialog.Reject else onSetStatus(value, null)
                },
                onDismiss = { dialog = null }
            )
            TicketDialog.Severity -> OptionDialog(
                title = "Cambiar severidad",
                options = TicketSeverity.all.reversed().map { it to TicketSeverity.label(it) },
                selected = ticket.severity,
                onSelect = { dialog = null; onSetSeverity(it) },
                onDismiss = { dialog = null }
            )
            TicketDialog.Reject -> RejectDialog(
                onConfirm = { reason -> dialog = null; onSetStatus(TicketStatus.REJECTED, reason) },
                onDismiss = { dialog = null }
            )
            TicketDialog.Promote -> ProjectDialog(
                projects = uiState.projects,
                onSelect = { dialog = null; onPromote(it.id) },
                onDismiss = { dialog = null }
            )
            null -> Unit
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(ticket: Ticket) {
    Column(verticalArrangement = Arrangement.spacedBy(KinetySpacing.md)) {
        Text(
            text = ticket.cleanTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm),
            verticalArrangement = Arrangement.spacedBy(KinetySpacing.xs)
        ) {
            TicketStatusChip(ticket)
            TicketSeverityChip(ticket)
            TicketChip(
                if (ticket.isBackend) "Error del backend" else "Reporte de usuario",
                MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (ticket.occurrenceCount > 1) {
                TicketChip(incidentsLabel(ticket.occurrenceCount), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Actions(
    uiState: TicketDetailUiState,
    onAssignToMe: () -> Unit,
    onUnassign: () -> Unit,
    onOpenDialog: (TicketDialog) -> Unit,
    onOpenIssue: (String) -> Unit
) {
    val ticket = uiState.ticket ?: return
    val busy = uiState.isBusy
    Column(verticalArrangement = Arrangement.spacedBy(KinetySpacing.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm), modifier = Modifier.fillMaxWidth()) {
            if (uiState.assignedToMe) {
                OutlinedButton(
                    onClick = onUnassign, enabled = !busy, shape = KinetyRadius.pill,
                    modifier = Modifier.weight(1f).heightIn(min = KinetySpacing.touchTarget)
                ) { Text("Quitar asignación", style = MaterialTheme.typography.labelLarge) }
            } else {
                Button(
                    onClick = onAssignToMe, enabled = !busy, shape = KinetyRadius.pill,
                    modifier = Modifier.weight(1f).heightIn(min = KinetySpacing.touchTarget)
                ) { Text("Asignarme", style = MaterialTheme.typography.labelLarge) }
            }
            OutlinedButton(
                onClick = { onOpenDialog(TicketDialog.Status) }, enabled = !busy, shape = KinetyRadius.pill,
                modifier = Modifier.weight(1f).heightIn(min = KinetySpacing.touchTarget)
            ) { Text("Estado", style = MaterialTheme.typography.labelLarge) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onOpenDialog(TicketDialog.Severity) }, enabled = !busy, shape = KinetyRadius.pill,
                modifier = Modifier.weight(1f).heightIn(min = KinetySpacing.touchTarget)
            ) { Text("Severidad", style = MaterialTheme.typography.labelLarge) }
            val promoted = ticket.promotedIssue
            if (promoted != null && promoted.id.isNotBlank()) {
                OutlinedButton(
                    onClick = { onOpenIssue(promoted.id) }, shape = KinetyRadius.pill,
                    modifier = Modifier.weight(1f).heightIn(min = KinetySpacing.touchTarget)
                ) { Text("Ver issue ${promoted.code}".trim(), style = MaterialTheme.typography.labelLarge, maxLines = 1) }
            } else if (!ticket.promotedIssueId.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { onOpenIssue(ticket.promotedIssueId) }, shape = KinetyRadius.pill,
                    modifier = Modifier.weight(1f).heightIn(min = KinetySpacing.touchTarget)
                ) { Text("Ver issue", style = MaterialTheme.typography.labelLarge) }
            } else {
                OutlinedButton(
                    onClick = { onOpenDialog(TicketDialog.Promote) }, enabled = !busy, shape = KinetyRadius.pill,
                    modifier = Modifier.weight(1f).heightIn(min = KinetySpacing.touchTarget)
                ) { Text("Crear issue", style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun Details(ticket: Ticket, uiState: TicketDetailUiState) {
    val assignee = when {
        ticket.assigneeId == null -> "Sin asignar"
        uiState.assignedToMe -> "Tú"
        else -> "Otro miembro del equipo"
    }
    val reporter = listOfNotNull(ticket.reporterName, ticket.reporterEmail).joinToString(" · ")
    Section("Detalles") {
        DetailRow("App", ticket.appName.ifBlank { "—" })
        DetailRow("Responsable", assignee)
        if (reporter.isNotBlank()) DetailRow("Reportó", reporter)
        ticket.pageUrl?.let { DetailRow("Página", it) }
        DetailRow("Creado", formatRelativeIso(ticket.createdAt).ifBlank { "—" })
        val last = formatRelativeIso(ticket.lastOccurredAt ?: ticket.updatedAt)
        if (last.isNotBlank()) DetailRow(if (ticket.occurrenceCount > 1) "Última incidencia" else "Actualizado", last)
        ticket.rejectionReason?.let { DetailRow("Motivo del rechazo", it) }
        ticket.resolutionComment?.let { DetailRow("Comentario del cliente", it) }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KinetySpacing.md)) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.62f)
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(KinetyRadius.card)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, KinetyRadius.card)
            .padding(KinetySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun Diagnostics(ticket: Ticket) {
    Section("Diagnóstico") {
        ticket.stacktrace?.let { CodeBlock("Stacktrace", it) }
        if (ticket.consoleErrors.isNotEmpty()) {
            CodeBlock("Errores de consola (${ticket.consoleErrors.size})", ticket.consoleErrors.take(10).joinToString("\n"))
        }
        if (ticket.serverLogs.isNotEmpty()) {
            CodeBlock("Logs del servidor (${ticket.serverLogs.size})", ticket.serverLogs.take(20).joinToString("\n"))
        }
    }
}

@Composable
private fun CodeBlock(label: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(KinetySpacing.xs)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer {
            Text(
                text = text.take(4000),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = CodeFont),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KinetyRadius.small)
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f))
                    .horizontalScroll(rememberScrollState())
                    .padding(KinetySpacing.md)
            )
        }
    }
}

@Composable
private fun Conversation(ticket: Ticket) {
    if (ticket.messages.isEmpty()) {
        Text(
            "Todavía no hay mensajes. Escribe una respuesta abajo para contactar al cliente.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    ticket.messages.forEachIndexed { index, m ->
        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        MessageItem(m)
    }
}

@Composable
private fun MessageItem(m: TicketMessage) {
    val who = when (m.senderType) {
        "agent" -> "Equipo"
        "end_user" -> "Cliente"
        else -> "Sistema"
    }
    val whenText = formatRelativeIso(m.createdAt)
    Column(verticalArrangement = Arrangement.spacedBy(KinetySpacing.xxs)) {
        Text(
            text = if (whenText.isBlank()) who else "$who · $whenText",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SelectionContainer { Body(m.content) }
    }
}

@Composable
private fun ReplyBar(uiState: TicketDetailUiState, onChange: (String) -> Unit, onSend: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Row(
            Modifier.padding(horizontal = KinetySpacing.lg, vertical = KinetySpacing.sm),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
        ) {
            OutlinedTextField(
                value = uiState.reply,
                onValueChange = onChange,
                placeholder = { Text("Responder al cliente") },
                maxLines = 4,
                shape = KinetyRadius.card,
                modifier = Modifier.weight(1f)
            )
            val canSend = uiState.reply.isNotBlank() && !uiState.isSending
            IconButton(
                onClick = onSend,
                enabled = canSend,
                modifier = Modifier.size(KinetySpacing.touchTarget)
            ) {
                if (uiState.isSending) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Enviar respuesta")
                }
            }
        }
    }
}

@Composable
private fun OptionDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = KinetySpacing.touchTarget)
                            .clickable { onSelect(value) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        if (value == selected) {
                            Icon(Icons.Outlined.Check, contentDescription = "Seleccionado", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun RejectDialog(onConfirm: (String?) -> Unit, onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rechazar ticket") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(KinetySpacing.sm)) {
                Text(
                    "El cliente verá el motivo en la conversación.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    placeholder = { Text("Motivo (opcional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason.trim().ifBlank { null }) }) { Text("Rechazar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun ProjectDialog(projects: List<Project>, onSelect: (Project) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crear issue en…") },
        text = {
            if (projects.isEmpty()) {
                Text(
                    "Todavía no tienes proyectos. Crea uno para convertir el ticket en issue.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Column {
                    projects.forEach { p ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = KinetySpacing.touchTarget).clickable { onSelect(p) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(p.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(p.key, style = MaterialTheme.typography.labelMedium.copy(fontFamily = CodeFont), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1_048_576 -> "${bytes / 1_048_576} MB"
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}
