package com.apps.kinety_mobile.platform

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToLong
import kotlin.time.Instant

private val SHORT_MONTHS_ES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sept", "oct", "nov", "dic")

private fun Int.pad2(): String = toString().padStart(2, '0')

/** `yyyy-MM-dd` en UTC, como el `SimpleDateFormat` que usaba el selector de fechas. */
fun formatUtcDate(millis: Long): String {
    val dt = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.UTC)
    return "${dt.year}-${dt.month.ordinal.plus(1).pad2()}-${dt.day.pad2()}"
}

/** `dd MMM yyyy, HH:mm` en la zona del teléfono, con meses en español. */
fun formatLocalDateTime(millis: Long): String {
    val dt = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${dt.day.pad2()} ${SHORT_MONTHS_ES[dt.month.ordinal]} ${dt.year}, ${dt.hour.pad2()}:${dt.minute.pad2()}"
}

/** Número con un decimal y punto, como `String.format(Locale.US, "%.1f", value)`. */
fun formatOneDecimal(value: Double): String {
    val scaled = (value * 10).roundToLong()
    val sign = if (scaled < 0) "-" else ""
    val abs = kotlin.math.abs(scaled)
    return "$sign${abs / 10}.${abs % 10}"
}
