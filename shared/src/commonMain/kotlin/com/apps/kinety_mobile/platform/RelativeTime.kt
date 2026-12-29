package com.apps.kinety_mobile.platform

import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private val MONTHS_ES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sept", "oct", "nov", "dic")

/** Convierte una fecha ISO-8601 del servidor (`2026-12-12T18:04:05Z`) a milisegundos; null si no se entiende. */
fun parseIsoMillis(raw: String?): Long? {
    val clean = raw?.trim().orEmpty()
    if (clean.isEmpty() || clean == "null") return null
    return runCatching { Instant.parse(clean).toEpochMilliseconds() }.getOrNull()
        ?: runCatching { Instant.parse(clean.replace(' ', 'T') + if (clean.endsWith("Z")) "" else "Z").toEpochMilliseconds() }.getOrNull()
}

/**
 * Tiempo relativo en español: «ahora», «hace 5 min», «hace 3 h», «ayer», «hace 4 días»
 * y, desde una semana, la fecha («12 dic», o «12 dic 2025» si es de otro año).
 */
fun formatRelativeTime(
    epochMillis: Long,
    now: Long = nowMillis(),
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): String {
    val diff = now - epochMillis
    val minute = 60_000L
    val hour = 60 * minute
    val day = 24 * hour
    if (diff < 0) return formatShortDate(epochMillis, now, timeZone)
    if (diff < minute) return "ahora"
    if (diff < hour) return "hace ${diff / minute} min"

    val then = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone).date
    val today = Instant.fromEpochMilliseconds(now).toLocalDateTime(timeZone).date
    val days = today.toEpochDays() - then.toEpochDays()

    if (days == 0L && diff < day) return "hace ${diff / hour} h"
    if (days == 1L) return "ayer"
    if (days in 2..6) return "hace $days días"
    return formatShortDate(epochMillis, now, timeZone)
}

/** Igual que [formatRelativeTime] pero recibe la fecha ISO del servidor; vacío si no se entiende. */
fun formatRelativeIso(raw: String?, now: Long = nowMillis()): String =
    parseIsoMillis(raw)?.let { formatRelativeTime(it, now) }.orEmpty()

/** «12 dic» o «12 dic 2025» si no es del año en curso. */
fun formatShortDate(
    epochMillis: Long,
    now: Long = nowMillis(),
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): String {
    val date = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone).date
    val currentYear = Instant.fromEpochMilliseconds(now).toLocalDateTime(timeZone).date.year
    val base = "${date.day} ${MONTHS_ES[date.month.ordinal]}"
    return if (date.year == currentYear) base else "$base ${date.year}"
}
