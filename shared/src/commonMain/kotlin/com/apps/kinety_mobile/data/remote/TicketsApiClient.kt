package com.apps.kinety_mobile.data.remote

import com.apps.kinety_mobile.data.model.Ticket
import com.apps.kinety_mobile.data.model.TicketApp
import com.apps.kinety_mobile.data.model.TicketAttachment
import com.apps.kinety_mobile.data.model.TicketMessage
import com.apps.kinety_mobile.data.model.TicketPage
import com.apps.kinety_mobile.data.model.TicketPromotedIssue
import com.apps.kinety_mobile.data.model.TicketQuery
import com.apps.kinety_mobile.platform.http.KinetyHttp
import com.apps.kinety_mobile.platform.http.urlEncode
import com.apps.kinety_mobile.platform.json.JSONArray
import com.apps.kinety_mobile.platform.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * Soporte: tickets de las apps conectadas. Los tickets viven dentro de una app
 * (`/api/connected-apps/{appId}/tickets`); `GET /api/tickets/{id}` resuelve uno solo con su id
 * (interno o `tkt_…`) para notificaciones y enlaces de Carion.
 */
object TicketsApiClient {

    suspend fun listApps(baseUrl: String, token: String, workspaceId: String): Result<List<TicketApp>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resp = request("GET", "${normalizeUrl(baseUrl)}/api/workspaces/$workspaceId/connected-apps", token, null)
                requireSuccess(resp)
                parseApps(resp.body)
            }
        }

    suspend fun listTickets(
        baseUrl: String,
        token: String,
        appId: String,
        query: TicketQuery
    ): Result<TicketPage> = withContext(Dispatchers.IO) {
        runCatching {
            val qs = query.toQueryString { urlEncode(it) }
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/connected-apps/$appId/tickets?$qs", token, null)
            requireSuccess(resp)
            parseTicketPage(resp.body)
        }
    }

    /** Detalle por app (con mensajes, adjuntos e issue promovida). */
    suspend fun getTicket(baseUrl: String, token: String, appId: String, ticketId: String): Result<Ticket> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resp = request("GET", "${normalizeUrl(baseUrl)}/api/connected-apps/$appId/tickets/${urlEncode(ticketId)}", token, null)
                requireSuccess(resp)
                parseTicket(JSONObject(resp.body))
            }
        }

    /** Detalle solo con el id (interno o público `tkt_…`). */
    suspend fun resolveTicket(baseUrl: String, token: String, ticketId: String): Result<Ticket> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resp = request("GET", "${normalizeUrl(baseUrl)}/api/tickets/${urlEncode(ticketId)}", token, null)
                requireSuccess(resp)
                parseTicket(JSONObject(resp.body))
            }
        }

    /** Cambia estado, severidad o responsable. `assigneeId = ""` deja el ticket sin asignar. */
    suspend fun updateTicket(
        baseUrl: String,
        token: String,
        appId: String,
        ticketId: String,
        status: String? = null,
        severity: String? = null,
        assigneeId: String? = null,
        rejectionReason: String? = null
    ): Result<Ticket> = withContext(Dispatchers.IO) {
        runCatching {
            val body = buildUpdateBody(status, severity, assigneeId, rejectionReason)
            val resp = request("PATCH", "${normalizeUrl(baseUrl)}/api/connected-apps/$appId/tickets/${urlEncode(ticketId)}", token, body)
            requireSuccess(resp)
            parseTicket(JSONObject(resp.body))
        }
    }

    suspend fun replyToTicket(
        baseUrl: String,
        token: String,
        appId: String,
        ticketId: String,
        content: String
    ): Result<TicketMessage> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().put("content", content.trim()).toString()
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/connected-apps/$appId/tickets/${urlEncode(ticketId)}/reply", token, body)
            requireSuccess(resp)
            parseMessage(JSONObject(resp.body))
        }
    }

    internal fun buildUpdateBody(
        status: String?,
        severity: String?,
        assigneeId: String?,
        rejectionReason: String?
    ): String = JSONObject().apply {
        if (!status.isNullOrBlank()) put("status", status)
        if (!severity.isNullOrBlank()) put("severity", severity)
        if (assigneeId != null) put("assignee_id", assigneeId)
        if (!rejectionReason.isNullOrBlank()) put("rejection_reason", rejectionReason)
    }.toString()

    // ---------------------------------------------------------------- parsing

    internal fun parseApps(body: String): List<TicketApp> {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || trimmed == "null") return emptyList()
        val arr = if (trimmed.startsWith("[")) JSONArray(trimmed)
        else JSONObject(trimmed).let { it.optJSONArray("apps") ?: it.optJSONArray("items") ?: JSONArray() }
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optCleanString("id") ?: continue
                add(
                    TicketApp(
                        id = id,
                        name = o.optCleanString("name") ?: id,
                        projectId = o.optCleanString("project_id"),
                        isActive = o.optBoolean("is_active", true)
                    )
                )
            }
        }
    }

    internal fun parseTicketPage(body: String): TicketPage {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || trimmed == "null") return TicketPage(emptyList(), 0)
        val root = JSONObject(trimmed)
        val arr = root.optJSONArray("tickets") ?: JSONArray()
        val tickets = buildList {
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { add(parseTicket(it)) }
        }
        return TicketPage(tickets, root.optInt("total", tickets.size))
    }

    internal fun parseTicket(o: JSONObject): Ticket {
        val meta = o.optJSONObject("client_metadata")
        val messages = o.optJSONArray("messages")?.let { arr ->
            buildList { for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { add(parseMessage(it)) } }
        } ?: emptyList()
        val attachments = o.optJSONArray("attachments")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val a = arr.optJSONObject(i) ?: continue
                    add(
                        TicketAttachment(
                            id = a.optString("id", ""),
                            filename = a.optString("filename", "archivo"),
                            contentType = a.optString("content_type", ""),
                            sizeBytes = a.optLong("size_bytes", 0L),
                            url = a.optString("url", "")
                        )
                    )
                }
            }
        } ?: emptyList()
        val promoted = o.optJSONObject("promoted_issue")?.let {
            TicketPromotedIssue(
                id = it.optString("id", ""),
                code = it.optString("code", ""),
                title = it.optString("title", ""),
                status = it.optString("status", "")
            )
        }
        val app = o.optJSONObject("app")
        val source = o.optString("source", "")
        val stacktrace = o.optCleanString("stacktrace")
        val reporterName = o.optCleanString("reporter_name")
        val reporterEmail = o.optCleanString("reporter_email")
        return Ticket(
            id = o.optString("id", ""),
            publicId = o.optString("public_id", ""),
            appId = o.optString("app_id", ""),
            appName = app?.optCleanString("name") ?: "",
            title = o.optString("title", "Sin asunto"),
            description = o.optCleanString("description") ?: "",
            status = o.optString("status", "new"),
            severity = o.optString("severity", "medium"),
            source = source,
            reporterName = reporterName,
            reporterEmail = reporterEmail,
            pageUrl = o.optCleanString("page_url"),
            userAgent = o.optCleanString("user_agent"),
            stacktrace = stacktrace,
            assigneeId = o.optCleanString("assignee_id"),
            promotedIssueId = o.optCleanString("promoted_issue_id"),
            promotedIssue = promoted,
            rejectionReason = o.optCleanString("rejection_reason"),
            resolutionFeedback = o.optCleanString("resolution_feedback"),
            resolutionComment = o.optCleanString("resolution_comment"),
            occurrenceCount = o.optInt("occurrence_count", 1).coerceAtLeast(1),
            lastOccurredAt = o.optCleanString("last_occurred_at"),
            createdAt = o.optString("created_at", ""),
            updatedAt = o.optString("updated_at", ""),
            isBackend = isBackendTicket(source, meta, stacktrace, reporterName, reporterEmail),
            consoleErrors = meta?.optJSONArray("console_errors").toDisplayLines(),
            serverLogs = (meta?.optJSONArray("recent_logs") ?: meta?.optJSONArray("logs")).toDisplayLines(),
            messages = messages,
            attachments = attachments
        )
    }

    internal fun parseMessage(o: JSONObject): TicketMessage = TicketMessage(
        id = o.optString("id", ""),
        senderType = o.optString("sender_type", "system"),
        senderId = o.optCleanString("sender_id"),
        content = o.optString("content", ""),
        createdAt = o.optString("created_at", "")
    )

    private val backendSources = setOf("api", "sdk", "backend", "server", "system", "cron", "worker")
    private val userSources = setOf("widget", "review-session", "frontend", "web")

    /** Mismo criterio que `getTicketOrigin` de la web (ticketMeta.tsx). */
    internal fun isBackendTicket(
        source: String,
        meta: JSONObject?,
        stacktrace: String?,
        reporterName: String?,
        reporterEmail: String?
    ): Boolean {
        val src = source.lowercase().trim()
        if (src in userSources) return false
        if (meta != null && (meta.has("marked_element") && !meta.isNull("marked_element") || meta.optBoolean("is_batch_review", false))) return false
        val origin = meta?.optCleanString("notification_origin")?.lowercase()?.trim().orEmpty()
        if (origin == "user") return false
        if (!stacktrace.isNullOrBlank()) return true
        if (!reporterName.isNullOrBlank() || !reporterEmail.isNullOrBlank()) return false
        return origin == "automatic" || src in backendSources
    }

    private fun JSONArray?.toDisplayLines(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val item = opt(i)
                val line = when (item) {
                    is JSONObject -> item.optCleanString("message") ?: item.optCleanString("msg") ?: item.toString()
                    null -> null
                    else -> item.toString()
                }
                if (!line.isNullOrBlank()) add(line)
            }
        }
    }

    // ---------------------------------------------------------------- http

    private fun JSONObject.optCleanString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key, "").takeIf { it.isNotBlank() && it != "null" }
    }

    private fun normalizeUrl(baseUrl: String): String {
        val clean = baseUrl.trim().removeSuffix("/")
        if (clean.isBlank()) throw IllegalStateException("URL de servidor Kinety no configurada")
        return clean
    }

    private data class HttpResp(val code: Int, val body: String)

    private fun requireSuccess(resp: HttpResp) {
        if (resp.code !in 200..299) {
            val errMsg = try {
                JSONObject(resp.body).optString("error").takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            } ?: "Error HTTP ${resp.code}"
            throw KinetyHttpException(resp.code, errMsg)
        }
    }

    private suspend fun request(method: String, url: String, token: String, body: String?): HttpResp {
        val resp = KinetyHttp.sendText(
            method = method,
            url = url,
            headers = mapOf(
                "Accept" to "application/json",
                "Authorization" to "Bearer ${token.trim()}"
            ),
            body = body,
            contentType = if (body != null) "application/json; charset=utf-8" else null,
            connectTimeoutMs = 10_000,
            readTimeoutMs = 20_000
        )
        return HttpResp(resp.code, resp.body)
    }
}
