package com.apps.kinety_mobile.data.model

import kotlin.time.Instant

/** Estados de un ticket tal como los guarda el backend. */
object TicketStatus {
    const val NEW = "new"
    const val TRIAGED = "triaged"
    const val IN_PROGRESS = "in_progress"
    const val WAITING = "waiting_on_reporter"
    const val RESOLVED = "resolved"
    const val CLOSED = "closed"
    const val REJECTED = "rejected"

    /** Estados que el equipo puede asignar; «Nuevo» solo existe al crear el ticket. */
    val assignable = listOf(TRIAGED, IN_PROGRESS, WAITING, RESOLVED, CLOSED, REJECTED)

    fun label(status: String, resolutionFeedback: String? = null, isBackend: Boolean = false): String = when (status) {
        NEW -> "Nuevo"
        TRIAGED -> "En revisión"
        IN_PROGRESS -> "En curso"
        WAITING -> "Esperando al cliente"
        RESOLVED -> when {
            isBackend -> "Resuelto"
            resolutionFeedback == "resolved" -> "Resuelto (confirmado)"
            resolutionFeedback == "unresolved" -> "No resuelto (reabierto)"
            else -> "Esperando confirmación"
        }
        CLOSED -> "Cerrado"
        REJECTED -> "Rechazado"
        else -> status
    }

    fun isOpen(status: String): Boolean = status != RESOLVED && status != CLOSED && status != REJECTED
}

object TicketSeverity {
    const val LOW = "low"
    const val MEDIUM = "medium"
    const val HIGH = "high"
    const val CRITICAL = "critical"
    val all = listOf(LOW, MEDIUM, HIGH, CRITICAL)

    fun label(severity: String): String = when (severity) {
        CRITICAL -> "Crítica"
        HIGH -> "Alta"
        MEDIUM -> "Media"
        LOW -> "Baja"
        else -> severity
    }

    fun rank(severity: String): Int = when (severity) {
        CRITICAL -> 0
        HIGH -> 1
        MEDIUM -> 2
        else -> 3
    }
}

/** Bandejas de Soporte; cada una abre la lista con los mismos filtros que la web. */
enum class TicketInbox(val label: String, val hint: String) {
    INBOX("Bandeja", "Todo lo que sigue abierto"),
    MINE("Asignados a mí", "Tickets que te tocan a ti"),
    NEW("Nuevos", "Tickets que nadie ha revisado"),
    WAITING("Esperando al cliente", "Esperan una respuesta del cliente"),
    CRITICAL("Críticos", "Los de severidad crítica"),
    BACKEND("Errores del backend", "Errores enviados por tus servidores"),
    RESOLVED("Resueltos", "Resueltos y cerrados");

    /** Parámetros equivalentes a `supportPresetFor` de la web. */
    fun toQuery(): TicketQuery = when (this) {
        INBOX -> TicketQuery(excludeStatus = TicketStatus.CLOSED)
        MINE -> TicketQuery(excludeStatus = TicketStatus.CLOSED, assignee = "me")
        NEW -> TicketQuery(status = TicketStatus.NEW)
        WAITING -> TicketQuery(status = TicketStatus.WAITING)
        CRITICAL -> TicketQuery(excludeStatus = TicketStatus.CLOSED, severity = TicketSeverity.CRITICAL)
        BACKEND -> TicketQuery(excludeStatus = TicketStatus.CLOSED, origin = "backend")
        RESOLVED -> TicketQuery(status = "${TicketStatus.RESOLVED},${TicketStatus.CLOSED}")
    }
}

/** Filtros del listado de una app (`GET /api/connected-apps/{id}/tickets`). */
data class TicketQuery(
    val status: String? = null,
    val excludeStatus: String? = null,
    val severity: String? = null,
    val origin: String? = null,
    val assignee: String? = null,
    val search: String? = null,
    val limit: Int = 50,
    val offset: Int = 0
) {
    /** Query string ya codificada; `exclude_source=review-session` igual que la web (las revisiones tienen su módulo). */
    fun toQueryString(encode: (String) -> String): String {
        val parts = mutableListOf("exclude_source=${encode("review-session")}")
        status?.let { parts += "status=${encode(it)}" }
        excludeStatus?.let { parts += "exclude_status=${encode(it)}" }
        severity?.let { parts += "severity=${encode(it)}" }
        origin?.let { parts += "origin=${encode(it)}" }
        assignee?.let { parts += "assignee_id=${encode(it)}" }
        search?.takeIf { it.isNotBlank() }?.let { parts += "q=${encode(it.trim())}" }
        parts += "limit=$limit"
        parts += "offset=$offset"
        return parts.joinToString("&")
    }
}

data class TicketApp(
    val id: String,
    val name: String,
    val projectId: String? = null,
    val isActive: Boolean = true
)

data class TicketMessage(
    val id: String,
    val senderType: String,
    val senderId: String?,
    val content: String,
    val createdAt: String
)

data class TicketAttachment(
    val id: String,
    val filename: String,
    val contentType: String,
    val sizeBytes: Long,
    val url: String
)

data class TicketPromotedIssue(
    val id: String,
    val code: String,
    val title: String,
    val status: String
)

data class Ticket(
    val id: String,
    val publicId: String,
    val appId: String,
    val appName: String = "",
    val title: String,
    val description: String = "",
    val status: String,
    val severity: String,
    val source: String = "",
    val reporterName: String? = null,
    val reporterEmail: String? = null,
    val pageUrl: String? = null,
    val userAgent: String? = null,
    val stacktrace: String? = null,
    val assigneeId: String? = null,
    val promotedIssueId: String? = null,
    val promotedIssue: TicketPromotedIssue? = null,
    val rejectionReason: String? = null,
    val resolutionFeedback: String? = null,
    val resolutionComment: String? = null,
    val occurrenceCount: Int = 1,
    val lastOccurredAt: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val isBackend: Boolean = false,
    val consoleErrors: List<String> = emptyList(),
    val serverLogs: List<String> = emptyList(),
    val messages: List<TicketMessage> = emptyList(),
    val attachments: List<TicketAttachment> = emptyList()
) {
    val statusLabel: String get() = TicketStatus.label(status, resolutionFeedback, isBackend)
    val severityLabel: String get() = TicketSeverity.label(severity)
    val isOpen: Boolean get() = TicketStatus.isOpen(status)
    val cleanTitle: String get() = TicketText.cleanTitle(title)
    val shortCode: String get() = TicketText.shortCode(title, publicId)
}

data class TicketPage(val tickets: List<Ticket>, val total: Int)

/** Utilidades de texto puras (probadas en el host JVM). */
object TicketText {
    private val bracketCode = Regex("^\\s*\\[([^\\]]+)]\\s*")
    private val trailingCount = Regex("\\s*\\((\\d+)\\s+incidencias?\\)\\s*$", RegexOption.IGNORE_CASE)
    val publicIdPattern = Regex("tkt_[0-9a-f]+")

    /** `[REV-9DE504] r6tr6e (2 incidencias)` -> `r6tr6e`. */
    fun cleanTitle(raw: String): String {
        val cleaned = raw.replace(bracketCode, "").replace(trailingCount, "").trim()
        return cleaned.ifBlank { raw.trim() }
    }

    /** Código entre corchetes del título; si no hay, un trozo corto del id público (`db0cea`). */
    fun shortCode(title: String, publicId: String): String {
        bracketCode.find(title)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return shortPublicId(publicId)
    }

    /** `tkt_db0ceaf8421c4c11a8a49211` -> `db0cea`. */
    fun shortPublicId(publicId: String): String =
        publicId.removePrefix("tkt_").take(6).ifBlank { publicId }

    /** Cantidad de incidencias del título («(2 incidencias)») si la trae. */
    fun incidentsInTitle(title: String): Int? =
        trailingCount.find(title)?.groupValues?.get(1)?.toIntOrNull()

    fun parseMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return runCatching { Instant.parse(iso.trim()).toEpochMilliseconds() }.getOrNull()
    }
}
