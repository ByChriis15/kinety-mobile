package com.apps.kinety_mobile.ui.screens.inbox

/**
 * Lo que se muestra de una notificación una vez separado el código del título.
 * «[REV-9DE504] r6tr6e (2 incidencias)» pasa a code = REV-9DE504, title = r6tr6e, countLabel = «2 incidencias».
 */
data class NotificationDisplay(
    val code: String?,
    val title: String,
    val countLabel: String?,
    val typeLabel: String,
    val detail: String
)

private val CODE_PREFIX = Regex("""^\s*\[([^\]]{1,40})]\s*""")
private val COUNT_SUFFIX = Regex("""\s*\((\d+)\s+([^)]{1,30})\)\s*$""")
private val NEW_TICKET_PREFIX = Regex("""^\s*nuevo ticket\s*[:\-–—]?\s*""", RegexOption.IGNORE_CASE)

fun notificationTypeLabel(type: String): String {
    val key = type.trim().lowercase()
    return when (key) {
        "" -> "Notificación"
        "ticket", "new_ticket", "ticket_created" -> "Ticket"
        "mention", "mentioned" -> "Mención"
        "assigned", "assignment", "assign" -> "Asignación"
        "comment", "comment_added" -> "Comentario"
        "status", "status_changed" -> "Cambio de estado"
        "review", "remote_review" -> "Revisión"
        else -> key.replace('_', ' ').replace('-', ' ').replaceFirstChar { it.uppercase() }
    }
}

fun buildNotificationDisplay(type: String, title: String, detail: String): NotificationDisplay {
    var rest = title.trim()
    val code = CODE_PREFIX.find(rest)?.let { match ->
        rest = rest.removeRange(match.range).trim()
        match.groupValues[1].trim()
    }
    val countLabel = COUNT_SUFFIX.find(rest)?.let { match ->
        val label = "${match.groupValues[1]} ${match.groupValues[2].trim()}"
        rest = rest.removeRange(match.range).trim()
        label
    }
    val typeLabel = notificationTypeLabel(type)
    // «Nuevo ticket» ya lo dice la etiqueta de tipo: no se repite al inicio del título.
    if (typeLabel == "Ticket") {
        val stripped = NEW_TICKET_PREFIX.replaceFirst(rest, "").trim()
        if (stripped.isNotEmpty()) rest = stripped
    }
    if (rest.isEmpty()) rest = title.trim()
    val cleanDetail = detail.trim().let { d ->
        when {
            d.isEmpty() -> ""
            d.equals(title.trim(), ignoreCase = true) || d.equals(rest, ignoreCase = true) -> ""
            d.equals("Nuevo ticket", ignoreCase = true) || d.equals(typeLabel, ignoreCase = true) -> ""
            else -> d
        }
    }
    return NotificationDisplay(code, rest, countLabel, typeLabel, cleanDetail)
}
