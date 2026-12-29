package com.apps.kinety_mobile.platform

import com.apps.kinety_mobile.ui.components.KinetyErrorKind
import com.apps.kinety_mobile.ui.components.classifyError
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelativeTimeAndSearchTest {
    private val utc = TimeZone.UTC
    private val now = parseIsoMillis("2026-12-13T15:00:00Z")!!
    private val minute = 60_000L
    private val hour = 60 * minute

    private fun rel(millisAgo: Long) = formatRelativeTime(now - millisAgo, now, utc)

    @Test
    fun relativeTimeBuckets() {
        assertEquals("ahora", rel(20_000))
        assertEquals("hace 5 min", rel(5 * minute))
        assertEquals("hace 3 h", rel(3 * hour))
        assertEquals("ayer", rel(20 * hour)) // 19:00 del día anterior
        assertEquals("hace 4 días", rel(4 * 24 * hour))
        assertEquals("1 dic", rel(12 * 24 * hour))
        assertEquals("1 dic 2025", formatRelativeTime(parseIsoMillis("2025-12-01T10:00:00Z")!!, now, utc))
    }

    @Test
    fun futureDatesShowTheDate() {
        assertEquals("20 dic", formatRelativeTime(now + 7 * 24 * hour, now, utc))
    }

    @Test
    fun parsesServerDates() {
        assertEquals(now, parseIsoMillis("2026-12-13 15:00:00"))
        assertNull(parseIsoMillis(""))
        assertNull(parseIsoMillis("null"))
        assertNull(parseIsoMillis("no es fecha"))
        assertEquals("", formatRelativeIso("basura", now))
    }

    @Test
    fun searchIgnoresCaseAndAccents() {
        assertEquals("accion rapida", normalizeForSearch("Acción Rápida"))
        assertTrue(matchesSearch("Acción rápida", "ACCION"))
        assertTrue(matchesSearch("Diseño", "diseno"))
        assertTrue(matchesSearch("cualquier cosa", "   "))
        assertFalse(matchesSearch("Login", "registro"))
    }

    @Test
    fun matchRangesPointAtOriginalText() {
        val text = "Él dijo él"
        assertEquals(listOf(0..1, 8..9), searchMatchRanges(text, "el"))
        assertTrue(searchMatchRanges(text, "").isEmpty())
    }

    @Test
    fun classifiesCommonErrors() {
        assertEquals(KinetyErrorKind.Offline, classifyError("Unable to resolve host api.kinety.app"))
        assertEquals(KinetyErrorKind.Timeout, classifyError("Request timed out"))
        assertEquals(KinetyErrorKind.Unauthorized, classifyError("HTTP 401"))
        assertEquals(KinetyErrorKind.Forbidden, classifyError("403 Forbidden"))
        assertEquals(KinetyErrorKind.NotFound, classifyError("issue not found"))
        assertEquals(KinetyErrorKind.Server, classifyError("HTTP 502"))
        assertEquals(KinetyErrorKind.Unknown, classifyError(null))
    }
}
