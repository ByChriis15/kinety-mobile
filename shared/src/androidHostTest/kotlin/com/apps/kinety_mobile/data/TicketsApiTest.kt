package com.apps.kinety_mobile.data

import com.apps.kinety_mobile.data.model.TicketInbox
import com.apps.kinety_mobile.data.model.TicketStatus
import com.apps.kinety_mobile.data.model.TicketText
import com.apps.kinety_mobile.data.remote.TicketsApiClient
import com.apps.kinety_mobile.platform.formatRelativeIso
import com.apps.kinety_mobile.platform.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fixtures con la forma exacta de las respuestas del backend (domain.ExternalTicket y handlers de tickets.go). */
class TicketsApiTest {

    private val listBody = """
        {"tickets":[
          {"id":"0b6c1f1e-1111-4a2b-9c3d-aaaaaaaaaaaa","public_id":"tkt_db0ceaf8421c4c11a8a49211","app_id":"app-1",
           "title":"[REV-9DE504] r6tr6e (2 incidencias)","description":"Botón no responde","status":"new","severity":"critical",
           "source":"review-session","reporter_name":"Ana","client_metadata":{"is_batch_review":true},
           "occurrence_count":2,"last_occurred_at":"2026-12-13T10:00:00.123456Z","created_at":"2026-12-13T09:00:00Z","updated_at":"2026-12-13T10:00:00Z",
           "assignee_id":null},
          {"id":"0b6c1f1e-2222-4a2b-9c3d-bbbbbbbbbbbb","public_id":"tkt_aa11","app_id":"app-1","title":"panic: nil pointer","description":"",
           "status":"in_progress","severity":"high","source":"api","stacktrace":"goroutine 1 [running]",
           "client_metadata":{"console_errors":[{"message":"boom"},"plain"],"recent_logs":["l1"]},
           "occurrence_count":5,"created_at":"2026-12-12T09:00:00Z","updated_at":"2026-12-12T10:00:00Z","assignee_id":"user_1"}
        ],"total":7,"limit":50,"offset":0}
    """.trimIndent()

    @Test
    fun parsesTicketListPage() {
        val page = TicketsApiClient.parseTicketPage(listBody)
        assertEquals(7, page.total)
        assertEquals(2, page.tickets.size)
        val first = page.tickets[0]
        assertEquals("tkt_db0ceaf8421c4c11a8a49211", first.publicId)
        assertEquals("r6tr6e", first.cleanTitle)
        assertEquals("REV-9DE504", first.shortCode)
        assertNull(first.assigneeId)
        assertFalse(first.isBackend)
        assertEquals("Nuevo", first.statusLabel)
        assertEquals("Crítica", first.severityLabel)
        assertEquals(2, first.occurrenceCount)
        val second = page.tickets[1]
        assertTrue(second.isBackend)
        assertEquals("user_1", second.assigneeId)
        assertEquals("En curso", second.statusLabel)
        assertEquals(listOf("boom", "plain"), second.consoleErrors)
        assertEquals(listOf("l1"), second.serverLogs)
        assertEquals("aa11", second.shortCode)
    }

    @Test
    fun parsesDetailWithMessagesAndPromotedIssue() {
        val body = """
            {"id":"t-1","public_id":"tkt_0123abcd","app_id":"app-1","title":"Login falla","description":"No entra",
             "status":"resolved","severity":"medium","source":"widget","reporter_email":"a@b.com","resolution_feedback":"resolved",
             "promoted_issue_id":"iss-1","promoted_issue":{"id":"iss-1","code":"KIN-12","title":"Login","status":"todo"},
             "app":{"id":"app-1","name":"Tienda"},
             "messages":[{"id":"m1","ticket_id":"t-1","sender_type":"end_user","content":"Hola","attachments":[],"created_at":"2026-12-13T09:00:00Z"},
                         {"id":"m2","ticket_id":"t-1","sender_type":"system","sender_id":null,"content":"Resuelto","attachments":[],"created_at":"2026-12-13T09:05:00Z"}],
             "attachments":[{"id":"a1","ticket_id":"t-1","filename":"cap.png","content_type":"image/png","size_bytes":2048,"url":"https://x/cap.png","created_at":"2026-12-13T09:00:00Z"}],
             "created_at":"2026-12-13T09:00:00Z","updated_at":"2026-12-13T09:05:00Z"}
        """.trimIndent()
        val t = TicketsApiClient.parseTicket(JSONObject(body))
        assertEquals("Tienda", t.appName)
        assertEquals("KIN-12", t.promotedIssue?.code)
        assertEquals(2, t.messages.size)
        assertNull(t.messages[1].senderId)
        assertEquals("system", t.messages[1].senderType)
        assertEquals(1, t.attachments.size)
        assertEquals(2048L, t.attachments[0].sizeBytes)
        assertEquals("Resuelto (confirmado)", t.statusLabel)
        assertFalse(t.isBackend)
        assertEquals(1, t.occurrenceCount)
    }

    @Test
    fun parsesConnectedApps() {
        val apps = TicketsApiClient.parseApps(
            """[{"id":"app-1","workspace_id":"w","project_id":null,"name":"Tienda","slug":"tienda","description":"","allowed_origins":[],"webhook_url":"","is_active":true,"created_at":"2026-12-01T00:00:00Z","updated_at":"2026-12-01T00:00:00Z"}]"""
        )
        assertEquals(1, apps.size)
        assertEquals("Tienda", apps[0].name)
        assertNull(apps[0].projectId)
        assertTrue(TicketsApiClient.parseApps("null").isEmpty())
    }

    @Test
    fun inboxFiltersMatchTheWeb() {
        val enc: (String) -> String = { it.replace(",", "%2C") }
        assertEquals(
            "exclude_source=review-session&exclude_status=closed&limit=50&offset=0",
            TicketInbox.INBOX.toQuery().toQueryString(enc)
        )
        assertEquals("assignee_id=me", TicketInbox.MINE.toQuery().toQueryString(enc).split("&").first { it.startsWith("assignee") })
        assertEquals("new", TicketInbox.NEW.toQuery().status)
        assertEquals(TicketStatus.WAITING, TicketInbox.WAITING.toQuery().status)
        assertEquals("critical", TicketInbox.CRITICAL.toQuery().severity)
        assertEquals("backend", TicketInbox.BACKEND.toQuery().origin)
        val resolved = TicketInbox.RESOLVED.toQuery().toQueryString(enc)
        assertTrue(resolved.contains("status=resolved%2Cclosed"))
        assertFalse(resolved.contains("exclude_status"))
        assertTrue(TicketInbox.INBOX.toQuery().copy(search = " error 500 ").toQueryString(enc).contains("q=error 500"))
    }

    @Test
    fun updateBodyOnlyIncludesChangedFields() {
        assertEquals("""{"status":"resolved"}""", TicketsApiClient.buildUpdateBody("resolved", null, null, null))
        assertEquals("""{"assignee_id":""}""", TicketsApiClient.buildUpdateBody(null, null, "", null))
        val rejected = JSONObject(TicketsApiClient.buildUpdateBody("rejected", "low", null, "spam"))
        assertEquals("rejected", rejected.getString("status"))
        assertEquals("spam", rejected.getString("rejection_reason"))
    }

    @Test
    fun titleAndCodeHelpers() {
        assertEquals("Sin código", TicketText.cleanTitle("Sin código"))
        assertEquals("r6tr6e", TicketText.cleanTitle("[REV-9DE504] r6tr6e (1 incidencia)"))
        assertEquals("[X]", TicketText.cleanTitle("[X]"))
        assertEquals(2, TicketText.incidentsInTitle("a (2 incidencias)"))
        assertEquals("db0cea", TicketText.shortPublicId("tkt_db0ceaf8421c4c11a8a49211"))
        assertTrue(TicketText.publicIdPattern.matches("tkt_db0ceaf8421c4c11a8a49211"))
        assertFalse(TicketText.publicIdPattern.matches("tkt_xyz"))
    }

    @Test
    fun relativeTimesAreReadable() {
        val now = TicketText.parseMillis("2026-12-13T12:00:00Z")!!
        assertEquals("hace 5 min", formatRelativeIso("2026-12-13T11:55:00Z", now))
        assertEquals("hace 2 h", formatRelativeIso("2026-12-13T09:00:30Z", now))
        assertEquals("", formatRelativeIso("no-es-fecha", now))
    }

    @Test
    fun originFollowsWebRules() {
        assertTrue(TicketsApiClient.isBackendTicket("sdk", null, null, null, null))
        assertFalse(TicketsApiClient.isBackendTicket("widget", null, "trace", null, null))
        assertFalse(TicketsApiClient.isBackendTicket("api", JSONObject("""{"notification_origin":"user"}"""), "trace", null, null))
        assertFalse(TicketsApiClient.isBackendTicket("api", null, null, "Ana", null))
        assertFalse(TicketsApiClient.isBackendTicket("", null, null, null, null))
    }
}
