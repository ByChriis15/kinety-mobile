package com.apps.kinety_mobile.ui.screens.tickets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.apps.kinety_mobile.data.model.Ticket
import com.apps.kinety_mobile.data.model.TicketSeverity
import com.apps.kinety_mobile.data.model.TicketStatus
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.theme.KinetySpacing
import com.apps.kinety_mobile.ui.theme.LocalKinetySemantic

/** Chip de solo texto: el significado va en la palabra, el color solo la refuerza. */
@Composable
fun TicketChip(text: String, tint: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(KinetyRadius.pill)
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = KinetySpacing.sm + KinetySpacing.xxs, vertical = KinetySpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
fun ticketStatusTint(status: String): Color {
    val semantic = LocalKinetySemantic.current
    return when (status) {
        TicketStatus.NEW -> MaterialTheme.colorScheme.primary
        TicketStatus.IN_PROGRESS, TicketStatus.TRIAGED -> semantic.info
        TicketStatus.WAITING -> semantic.warning
        TicketStatus.RESOLVED -> semantic.success
        TicketStatus.REJECTED -> semantic.danger
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
fun ticketSeverityTint(severity: String): Color {
    val semantic = LocalKinetySemantic.current
    return when (severity) {
        TicketSeverity.CRITICAL -> semantic.danger
        TicketSeverity.HIGH -> semantic.warning
        TicketSeverity.MEDIUM -> semantic.info
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
fun TicketStatusChip(ticket: Ticket) = TicketChip(ticket.statusLabel, ticketStatusTint(ticket.status))

@Composable
fun TicketSeverityChip(ticket: Ticket) =
    TicketChip("Severidad ${ticket.severityLabel.lowercase()}", ticketSeverityTint(ticket.severity))

/** Texto del número de incidencias: «1 incidencia» / «3 incidencias». */
fun incidentsLabel(count: Int): String = if (count == 1) "1 incidencia" else "$count incidencias"

val CodeFont = FontFamily.Monospace
