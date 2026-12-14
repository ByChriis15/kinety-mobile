package com.apps.kinety_mobile.ui.screens.review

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ReviewSession
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.platform.formatRelativeIso
import com.apps.kinety_mobile.ui.components.FloatingBarScreenInsets
import com.apps.kinety_mobile.ui.components.KinetyBackdrop
import com.apps.kinety_mobile.ui.components.KinetyEmptyState
import com.apps.kinety_mobile.ui.components.KinetyErrorState
import com.apps.kinety_mobile.ui.components.KinetyIllustration
import com.apps.kinety_mobile.ui.components.KinetyInlineError
import com.apps.kinety_mobile.ui.components.KinetyOfflineBanner
import com.apps.kinety_mobile.ui.components.KinetySnackbarHost
import com.apps.kinety_mobile.ui.components.SkeletonList
import com.apps.kinety_mobile.ui.components.UpdatedAgoLabel
import com.apps.kinety_mobile.ui.components.floatingBarBottomPadding
import com.apps.kinety_mobile.ui.components.kinetyClickable
import com.apps.kinety_mobile.ui.theme.KinetyMono
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.theme.KinetySpacing
import com.apps.kinety_mobile.ui.theme.LocalKinetySemantic

@Composable
fun ReviewHubRoute(
    onOpenSession: (String) -> Unit,
    onOpenIssue: (String) -> Unit
) {
    val viewModel: ReviewHubViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ReviewHubEvent.OpenSession -> onOpenSession(event.sessionId)
                is ReviewHubEvent.OpenIssue -> onOpenIssue(event.issueId)
                is ReviewHubEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    ReviewHubScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onCodeChange = viewModel::onCodeChange,
        onJoinByCode = viewModel::joinByCode,
        onRefresh = viewModel::refresh,
        onOpenSession = onOpenSession,
        onPromoteSession = viewModel::promoteSessionTicket
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewHubScreen(
    uiState: ReviewHubUiState,
    snackbarHostState: SnackbarHostState,
    onCodeChange: (String) -> Unit,
    onJoinByCode: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSession: (String) -> Unit,
    onPromoteSession: (ReviewSession, String, String) -> Unit
) {
    var sessionToPromote by remember { mutableStateOf<ReviewSession?>(null) }

    KinetyBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { KinetySnackbarHost(snackbarHostState, bottomOffset = 76.dp) },
            contentWindowInsets = FloatingBarScreenInsets
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                KinetyOfflineBanner(isOffline = uiState.isOffline, lastUpdatedMillis = uiState.lastUpdatedMillis)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = KinetySpacing.screen, end = KinetySpacing.sm, top = KinetySpacing.md, bottom = KinetySpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Remote Review",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = if (uiState.workspaceName.isNotBlank()) {
                                "Sesiones en vivo · ${uiState.workspaceName}"
                            } else {
                                "Revisión colaborativa PC ↔ Móvil"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        UpdatedAgoLabel(uiState.lastUpdatedMillis)
                    }

                    IconButton(onClick = onRefresh, modifier = Modifier.size(KinetySpacing.touchTarget)) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Actualizar sesiones",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing && !uiState.isLoading,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = KinetySpacing.screen,
                            end = KinetySpacing.screen,
                            top = KinetySpacing.xs,
                            bottom = floatingBarBottomPadding()
                        ),
                        verticalArrangement = Arrangement.spacedBy(KinetySpacing.md)
                    ) {
                        item { JoinByCodeCard(uiState, onCodeChange, onJoinByCode) }

                        if (uiState.error != null && uiState.sessions.isNotEmpty()) {
                            item {
                                KinetyInlineError(message = uiState.error, onRetry = onRefresh)
                            }
                        }

                        if (uiState.isLoading && uiState.sessions.isEmpty()) {
                            item { SkeletonList(count = 3, lines = 2) }
                        } else if (uiState.sessions.isEmpty() && uiState.error != null) {
                            item { KinetyErrorState(message = uiState.error, onRetry = onRefresh) }
                        } else if (uiState.sessions.isEmpty()) {
                            item {
                                KinetyEmptyState(
                                    title = "Sin sesiones de revisión aún",
                                    message = "Cuando tú o un compañero inicien una sesión en vivo desde el widget web, aparecerá aquí lista para conectarte.",
                                    illustration = KinetyIllustration.EmptyList
                                )
                            }
                        } else {
                            if (uiState.activeSessions.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "SESIONES ACTIVAS (${uiState.activeSessions.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                }
                                items(uiState.activeSessions, key = { it.id }) { session ->
                                    ReviewSessionCard(
                                        session = session,
                                        onOpen = { onOpenSession(session.id) },
                                        onPromote = null
                                    )
                                }
                            }

                            if (uiState.finalizedSessions.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "LOTES FINALIZADOS (${uiState.finalizedSessions.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(top = KinetySpacing.xs)
                                            .semantics { heading() }
                                    )
                                }
                                items(uiState.finalizedSessions, key = { it.id }) { session ->
                                    ReviewSessionCard(
                                        session = session,
                                        onOpen = { onOpenSession(session.id) },
                                        onPromote = if (!session.consolidatedTicketId.isNullOrBlank()) {
                                            { sessionToPromote = session }
                                        } else null
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    sessionToPromote?.let { target ->
        PromoteTicketToIssueDialog(
            sessionCode = target.sessionCode,
            projects = uiState.projects,
            isPromoting = uiState.isPromoting,
            onDismiss = { if (!uiState.isPromoting) sessionToPromote = null },
            onConfirm = { projectId, priority ->
                onPromoteSession(target, projectId, priority)
                sessionToPromote = null
            }
        )
    }
}

@Composable
private fun JoinByCodeCard(
    uiState: ReviewHubUiState,
    onCodeChange: (String) -> Unit,
    onJoinByCode: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KinetyRadius.card)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, KinetyRadius.card)
            .padding(KinetySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(KinetySpacing.md)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
        ) {
            Icon(
                imageVector = Icons.Outlined.CastConnected,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Unirse a una sesión por código",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
        }
        Text(
            text = "Inicia una sesión en vivo desde el widget web de Kinety, pulsa «Transmitir» y entra aquí para ver la pantalla y marcar hallazgos en paralelo.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
        ) {
            OutlinedTextField(
                value = uiState.codeInput,
                onValueChange = onCodeChange,
                label = { Text("Código de sesión") },
                placeholder = { Text("REV-A1B2C3") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = KinetyMono),
                modifier = Modifier.weight(1f),
                shape = KinetyRadius.small
            )
            Button(
                onClick = onJoinByCode,
                enabled = !uiState.isJoiningCode && uiState.codeInput.isNotBlank(),
                shape = KinetyRadius.small,
                modifier = Modifier.heightIn(min = 56.dp)
            ) {
                if (uiState.isJoiningCode) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Unirse", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ReviewSessionCard(
    session: ReviewSession,
    onOpen: () -> Unit,
    onPromote: (() -> Unit)?
) {
    val semantic = LocalKinetySemantic.current
    val live = semantic.live
    val updated = formatRelativeIso(session.updatedAt.ifBlank { session.createdAt })
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KinetyRadius.card)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (session.screenSharing) live.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline,
                KinetyRadius.card
            )
            .kinetyClickable(onClickLabel = if (session.isActive) "Conectar" else "Ver lote", onClick = onOpen)
            .padding(KinetySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
    ) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) { },
            verticalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShapeSmall)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .padding(horizontal = KinetySpacing.sm, vertical = 3.dp)
                    ) {
                        Text(
                            text = session.sessionCode,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = KinetyMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    when {
                        // El estado en vivo va con texto y punto, no solo con color.
                        session.screenSharing -> Row(
                            modifier = Modifier
                                .clip(KinetyRadius.pill)
                                .background(live.copy(alpha = 0.16f))
                                .padding(horizontal = KinetySpacing.sm, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(live))
                            Text(
                                text = "En vivo",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        session.isActive -> Text(
                            text = "Activa",
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.info
                        )

                        else -> Text(
                            text = "Finalizada",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = "${session.items.size} hallazgo${if (session.items.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = session.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val subtitle = listOfNotNull(
                session.appName.takeIf { it.isNotBlank() },
                session.pageUrl.takeIf { it.isNotBlank() },
                updated.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onPromote != null) {
                TextButton(onClick = onPromote, modifier = Modifier.heightIn(min = KinetySpacing.touchTarget)) {
                    Icon(Icons.Outlined.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(KinetySpacing.xs))
                    Text("Promover a issue", style = MaterialTheme.typography.labelLarge)
                }
            }
            TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = KinetySpacing.touchTarget)) {
                Text(
                    text = if (session.isActive) "Conectar" else "Ver lote",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.width(KinetySpacing.xs))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

private val RoundedCornerShapeSmall = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)

@Composable
fun PromoteTicketToIssueDialog(
    sessionCode: String,
    projects: List<Project>,
    isPromoting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (projectId: String, priority: String) -> Unit
) {
    var selectedProjectId by remember(projects) { mutableStateOf(projects.firstOrNull()?.id.orEmpty()) }
    var selectedPriority by remember { mutableStateOf("high") }

    val priorities = listOf(
        "low" to "Baja",
        "medium" to "Media",
        "high" to "Alta",
        "urgent" to "Urgente"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Promover $sessionCode a issue", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(KinetySpacing.md)) {
                Text(
                    text = "Elige el proyecto donde se creará la issue con todos los hallazgos y capturas del lote.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (projects.isEmpty()) {
                    Text(
                        text = "No hay proyectos disponibles en este workspace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Proyecto", style = MaterialTheme.typography.labelMedium)
                        projects.take(6).forEach { proj ->
                            val selected = proj.id == selectedProjectId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = KinetySpacing.touchTarget)
                                    .clip(KinetyRadius.small)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        KinetyRadius.small
                                    )
                                    .clickable { selectedProjectId = proj.id }
                                    .padding(horizontal = KinetySpacing.md, vertical = KinetySpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = proj.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = proj.key,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = KinetyMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Prioridad", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        priorities.forEach { (key, label) ->
                            val selected = selectedPriority == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = KinetySpacing.touchTarget)
                                    .clip(KinetyRadius.small)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        KinetyRadius.small
                                    )
                                    .clickable { selectedPriority = key }
                                    .padding(vertical = KinetySpacing.sm),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedProjectId, selectedPriority) },
                enabled = selectedProjectId.isNotBlank() && !isPromoting
            ) {
                if (isPromoting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Promover")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isPromoting) {
                Text("Cancelar")
            }
        }
    )
}
