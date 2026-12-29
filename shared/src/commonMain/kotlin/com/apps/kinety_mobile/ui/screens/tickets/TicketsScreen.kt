package com.apps.kinety_mobile.ui.screens.tickets

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.Ticket
import com.apps.kinety_mobile.data.model.TicketInbox
import com.apps.kinety_mobile.data.model.TicketText
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.platform.formatRelativeIso
import com.apps.kinety_mobile.ui.components.FloatingBarScreenInsets
import com.apps.kinety_mobile.ui.components.KinetyBackdrop
import com.apps.kinety_mobile.ui.components.KinetyEmptyState
import com.apps.kinety_mobile.ui.components.KinetyErrorState
import com.apps.kinety_mobile.ui.components.KinetyIllustration
import com.apps.kinety_mobile.ui.components.SkeletonList
import com.apps.kinety_mobile.ui.components.floatingBarBottomPadding
import com.apps.kinety_mobile.ui.screens.projects.WebCompactSearchField
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.theme.KinetySpacing

@Composable
fun TicketsRoute(onOpenTicket: (String) -> Unit) {
    val viewModel: TicketsViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    TicketsScreen(
        uiState = uiState,
        onSelectInbox = viewModel::selectInbox,
        onSearchChange = viewModel::onSearchChange,
        onClearSearch = viewModel::clearSearch,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onOpenTicket = onOpenTicket
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketsScreen(
    uiState: TicketsUiState,
    onSelectInbox: (TicketInbox) -> Unit,
    onSearchChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpenTicket: (String) -> Unit
) {
    var inboxMenuExpanded by remember { mutableStateOf(false) }

    KinetyBackdrop {
        Scaffold(containerColor = Color.Transparent, contentWindowInsets = FloatingBarScreenInsets) { innerPadding ->
            Column(Modifier.fillMaxSize().padding(innerPadding)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KinetySpacing.screen, vertical = KinetySpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Soporte",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = buildString {
                                if (!uiState.isLoading && uiState.error == null) append("${uiState.total} tickets")
                                if (uiState.workspaceName.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(uiState.workspaceName)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Select de bandeja / vista
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(KinetyRadius.md))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                    RoundedCornerShape(KinetyRadius.md)
                                )
                                .clickable(role = Role.DropdownList) { inboxMenuExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = uiState.inbox.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "Cambiar vista de soporte",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = inboxMenuExpanded,
                            onDismissRequest = { inboxMenuExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(KinetyRadius.md)
                        ) {
                            TicketInbox.entries.forEach { inbox ->
                                val selected = inbox == uiState.inbox
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = inbox.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    },
                                    trailingIcon = if (selected) {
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
                                        inboxMenuExpanded = false
                                        onSelectInbox(inbox)
                                    }
                                )
                            }
                        }
                    }
                }

                WebCompactSearchField(
                    value = uiState.search,
                    onValueChange = onSearchChange,
                    placeholder = "Buscar por asunto, código o cliente...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KinetySpacing.screen)
                        .padding(bottom = KinetySpacing.sm)
                )

                when {
                    uiState.isLoading -> SkeletonList(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = KinetySpacing.screen, vertical = KinetySpacing.sm),
                        count = 5,
                        lines = 2
                    )
                    uiState.error != null && uiState.tickets.isEmpty() -> KinetyErrorState(
                        message = uiState.error,
                        onRetry = onRetry
                    )
                    else -> PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (uiState.tickets.isEmpty()) {
                            LazyColumn(Modifier.fillMaxSize()) {
                                item {
                                    if (uiState.hasFilters) {
                                        KinetyEmptyState(
                                            title = "Sin resultados",
                                            message = "Ningún ticket de «${uiState.inbox.label}» coincide con tu búsqueda.",
                                            illustration = KinetyIllustration.NoResults,
                                            actionLabel = "Quitar búsqueda",
                                            onAction = onClearSearch
                                        )
                                    } else {
                                        KinetyEmptyState(
                                            title = "No hay tickets aquí",
                                            message = emptyMessage(uiState.inbox),
                                            illustration = KinetyIllustration.InboxZero
                                        )
                                    }
                                }
                            }
                        } else {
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
                                items(uiState.tickets, key = { it.id }) { ticket ->
                                    TicketCard(ticket = ticket, onClick = { onOpenTicket(ticket.id) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun emptyMessage(inbox: TicketInbox): String = when (inbox) {
    TicketInbox.INBOX -> "Cuando tus apps conectadas reciban reportes o errores, aparecerán aquí."
    TicketInbox.MINE -> "Todavía no tienes tickets asignados. Abre uno y toca «Asignarme»."
    TicketInbox.NEW -> "No hay tickets sin revisar. Buen trabajo."
    TicketInbox.WAITING -> "Ningún ticket espera respuesta del cliente."
    TicketInbox.CRITICAL -> "No hay tickets críticos abiertos."
    TicketInbox.BACKEND -> "Tus servidores no han reportado errores."
    TicketInbox.RESOLVED -> "Aquí verás los tickets resueltos y cerrados."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TicketCard(ticket: Ticket, onClick: () -> Unit) {
    val activity = formatRelativeIso(ticket.lastOccurredAt ?: ticket.updatedAt)
    val incidents = TicketText.incidentsInTitle(ticket.title)?.takeIf { it > 1 } ?: ticket.occurrenceCount.takeIf { it > 1 }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KinetyRadius.card)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, KinetyRadius.card)
            .clickable(onClick = onClick)
            .padding(KinetySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm)) {
            Text(
                text = ticket.shortCode,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = CodeFont),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (ticket.appName.isNotBlank()) {
                Text(
                    text = "· ${ticket.appName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
        Text(
            text = ticket.cleanTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm),
            verticalArrangement = Arrangement.spacedBy(KinetySpacing.xs)
        ) {
            TicketStatusChip(ticket)
            TicketSeverityChip(ticket)
            if (incidents != null) TicketChip(incidentsLabel(incidents), MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (activity.isNotBlank()) {
            Text(
                text = if (ticket.occurrenceCount > 1) "Última incidencia $activity" else "Actualizado $activity",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
