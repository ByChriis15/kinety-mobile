package com.apps.kinety_mobile.data.remote

import com.apps.kinety_mobile.data.model.ReviewFinalizeResult
import com.apps.kinety_mobile.data.model.ReviewIceServerConfig
import com.apps.kinety_mobile.data.model.ReviewSession
import com.apps.kinety_mobile.data.model.ReviewSessionItem
import com.apps.kinety_mobile.data.model.ReviewSeverity
import com.apps.kinety_mobile.data.model.ReviewSignalEnvelope
import com.apps.kinety_mobile.data.model.ReviewSignalResponse
import com.apps.kinety_mobile.data.model.ReviewStreamEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

/**
 * REST + SSE client for Kinety Remote Review sessions and ticket promotion.
 * All operations explicitly execute on [Dispatchers.IO].
 */
object RemoteReviewApiClient {

    suspend fun listWorkspaceReviewSessions(
        baseUrl: String,
        token: String,
        workspaceId: String
    ): Result<List<ReviewSession>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val resp = request("GET", "$clean/api/workspaces/$workspaceId/review-sessions", token, null)
            requireSuccess(resp)
            val body = resp.body.trim()
            if (body.isEmpty() || body == "null") return@runCatching emptyList()
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(parseSession(it)) }
                }
            }
        }
    }

    suspend fun getWorkspaceReviewSession(
        baseUrl: String,
        token: String,
        workspaceId: String,
        idOrCode: String
    ): Result<ReviewSession> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val encoded = URLEncoder.encode(idOrCode.trim(), "UTF-8")
            val resp = request("GET", "$clean/api/workspaces/$workspaceId/review-sessions/$encoded", token, null)
            requireSuccess(resp)
            parseSession(JSONObject(resp.body))
        }
    }

    suspend fun addReviewSessionItem(
        baseUrl: String,
        token: String,
        workspaceId: String,
        sessionId: String,
        tag: String,
        selector: String,
        text: String,
        htmlSnippet: String,
        note: String,
        severity: ReviewSeverity,
        boundsJson: String? = null,
        authorName: String = "",
        screenshotPngBytes: ByteArray? = null
    ): Result<ReviewSessionItem> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val url = "$clean/api/workspaces/$workspaceId/review-sessions/$sessionId/items"
            val clientMeta = JSONObject().apply {
                put("source", "mobile")
                if (authorName.isNotBlank()) put("author_name", authorName)
            }.toString()

            val resp = if (screenshotPngBytes != null && screenshotPngBytes.isNotEmpty()) {
                val fields = linkedMapOf(
                    "tag" to tag.ifBlank { "area" },
                    "selector" to selector,
                    "text" to text,
                    "html_snippet" to htmlSnippet,
                    "note" to note.ifBlank { "Hallazgo desde Kinety Mobile" },
                    "severity" to severity.apiValue,
                    "client_metadata" to clientMeta
                )
                if (!boundsJson.isNullOrBlank()) {
                    fields["bounds"] = boundsJson
                }
                uploadMultipartWithFields(
                    urlStr = url,
                    token = token,
                    fields = fields,
                    fileFieldName = "screenshot",
                    filename = "mobile_review_${System.currentTimeMillis()}.png",
                    contentType = "image/png",
                    bytes = screenshotPngBytes
                )
            } else {
                val payload = JSONObject().apply {
                    put("tag", tag.ifBlank { "area" })
                    put("selector", selector)
                    put("text", text)
                    put("html_snippet", htmlSnippet)
                    put("note", note.ifBlank { "Hallazgo desde Kinety Mobile" })
                    put("severity", severity.apiValue)
                    put("client_metadata", JSONObject(clientMeta))
                    if (!boundsJson.isNullOrBlank()) {
                        runCatching { JSONObject(boundsJson) }.getOrNull()?.let { put("bounds", it) }
                    }
                }.toString()
                request("POST", url, token, payload)
            }

            requireSuccess(resp)
            val root = JSONObject(resp.body)
            val itemObj = root.optJSONObject("item") ?: root
            parseItem(itemObj)
        }
    }

    suspend fun removeReviewSessionItem(
        baseUrl: String,
        token: String,
        workspaceId: String,
        sessionId: String,
        itemId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val resp = request(
                "DELETE",
                "$clean/api/workspaces/$workspaceId/review-sessions/$sessionId/items/$itemId",
                token,
                null
            )
            requireSuccess(resp)
            Unit
        }
    }

    suspend fun finalizeReviewSession(
        baseUrl: String,
        token: String,
        workspaceId: String,
        sessionId: String
    ): Result<ReviewFinalizeResult> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val resp = request(
                "POST",
                "$clean/api/workspaces/$workspaceId/review-sessions/$sessionId/finalize",
                token,
                "{}"
            )
            requireSuccess(resp)
            val o = JSONObject(resp.body)
            ReviewFinalizeResult(
                sessionId = o.optString("session_id", sessionId),
                sessionCode = o.optString("session_code", ""),
                appId = o.optString("app_id", ""),
                ticketId = o.optString("ticket_id", ""),
                publicId = o.optString("public_id", ""),
                itemCount = o.optInt("item_count", 0)
            )
        }
    }

    suspend fun sendReviewSignal(
        baseUrl: String,
        token: String,
        workspaceId: String,
        sessionId: String,
        type: String,
        senderId: String,
        targetId: String? = null,
        name: String? = null,
        payload: JSONObject? = null
    ): Result<ReviewSignalResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val body = JSONObject().apply {
                put("type", type)
                put("sender_id", senderId)
                put("role", "viewer")
                if (!targetId.isNullOrBlank()) put("target_id", targetId)
                if (!name.isNullOrBlank()) put("name", name)
                put("payload", payload ?: JSONObject())
            }.toString()

            val resp = request(
                "POST",
                "$clean/api/workspaces/$workspaceId/review-sessions/$sessionId/signal",
                token,
                body
            )
            requireSuccess(resp)
            val o = JSONObject(resp.body)
            ReviewSignalResponse(
                hostActive = o.optBoolean("host_active", false),
                hostPeerId = o.optCleanString("host_peer_id") ?: "",
                viewportWidth = o.optInt("viewport_width", 0),
                viewportHeight = o.optInt("viewport_height", 0),
                activeViewers = o.optInt("active_viewers", 0),
                iceServers = parseIceServers(o.optJSONArray("ice_servers"))
            )
        }
    }

    suspend fun downloadItemScreenshot(
        baseUrl: String,
        token: String,
        workspaceId: String,
        sessionId: String,
        itemId: String
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val url = "$clean/api/workspaces/$workspaceId/review-sessions/$sessionId/items/$itemId/screenshot"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw KinetyHttpException(code, "No se pudo descargar captura (HTTP $code)")
                }
                conn.inputStream.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun promoteTicketToIssue(
        baseUrl: String,
        token: String,
        appId: String,
        ticketId: String,
        projectId: String,
        priority: String? = null,
        assigneeId: String? = null
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val body = JSONObject().apply {
                put("project_id", projectId)
                if (!priority.isNullOrBlank()) put("priority", priority)
                if (!assigneeId.isNullOrBlank()) put("assignee_id", assigneeId)
            }.toString()

            val resp = request(
                "POST",
                "$clean/api/connected-apps/$appId/tickets/$ticketId/promote",
                token,
                body
            )
            requireSuccess(resp)
            val root = JSONObject(resp.body)
            val issueObj = root.optJSONObject("issue") ?: root
            val issueId = issueObj.optString("id", root.optString("issue_id", ""))
            val issueCode = issueObj.optString("code", root.optString("issue_code", ""))
            issueId to issueCode
        }
    }

    suspend fun streamReviewSession(
        baseUrl: String,
        token: String,
        workspaceId: String,
        sessionId: String,
        peerId: String,
        onEvent: (ReviewStreamEvent) -> Unit
    ) = withContext(Dispatchers.IO) {
        val clean = normalizeUrl(baseUrl)
        val encodedPeer = URLEncoder.encode(peerId, "UTF-8")
        val urlStr = "$clean/api/workspaces/$workspaceId/review-sessions/$sessionId/stream?peer_id=$encodedPeer&role=viewer"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 45_000
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("Authorization", "Bearer ${token.trim()}")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                throw KinetyHttpException(code, errBody.ifBlank { "Error SSE HTTP $code" })
            }
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                var eventType = ""
                val dataBuf = StringBuilder()
                while (currentCoroutineContext().isActive) {
                    val line = reader.readLine() ?: break
                    when {
                        line.startsWith("event:") -> {
                            eventType = line.removePrefix("event:").trim()
                        }
                        line.startsWith("data:") -> {
                            if (dataBuf.isNotEmpty()) dataBuf.append('\n')
                            dataBuf.append(line.removePrefix("data:").trim())
                        }
                        line.isBlank() -> {
                            if (dataBuf.isNotEmpty()) {
                                val raw = dataBuf.toString()
                                dataBuf.clear()
                                val ev = parseSseEvent(eventType, raw)
                                if (ev != null) onEvent(ev)
                                eventType = ""
                            }
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun parseSseEvent(eventName: String, rawJson: String): ReviewStreamEvent? {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val type = eventName.ifBlank { root.optString("type", "") }
        val payload = root.optJSONObject("payload") ?: root

        return when {
            type == "session.connected" -> ReviewStreamEvent.Connected(
                hostActive = payload.optBoolean("host_active", false),
                hostPeerId = payload.optCleanString("host_peer_id") ?: "",
                viewportWidth = payload.optInt("viewport_width", 0),
                viewportHeight = payload.optInt("viewport_height", 0),
                activeViewers = payload.optInt("active_viewers", 0),
                iceServers = parseIceServers(payload.optJSONArray("ice_servers"))
            )
            type == "item.added" -> ReviewStreamEvent.ItemAdded(parseItem(payload))
            type == "item.removed" -> {
                val id = payload.optCleanString("item_id") ?: return null
                ReviewStreamEvent.ItemRemoved(id)
            }
            type == "session.finalized" -> ReviewStreamEvent.SessionFinalized(
                ticketId = payload.optString("ticket_id", ""),
                publicId = payload.optString("public_id", ""),
                sessionCode = payload.optString("session_code", "")
            )
            type.startsWith("rtc.") -> {
                val sigType = payload.optCleanString("type") ?: type.removePrefix("rtc.")
                val innerPayload = payload.optJSONObject("payload")?.toString() ?: "{}"
                ReviewStreamEvent.Signal(
                    ReviewSignalEnvelope(
                        type = sigType,
                        senderId = payload.optCleanString("sender_id") ?: "",
                        targetId = payload.optCleanString("target_id") ?: "",
                        role = payload.optCleanString("role") ?: "",
                        name = payload.optCleanString("name") ?: "",
                        payloadJson = innerPayload,
                        activeViewers = payload.optInt("active_viewers", 0)
                    )
                )
            }
            else -> null
        }
    }

    private fun parseSession(o: JSONObject): ReviewSession {
        val appObj = o.optJSONObject("app")
        val itemsArr = o.optJSONArray("items")
        val items = buildList {
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    itemsArr.optJSONObject(i)?.let { add(parseItem(it)) }
                }
            }
        }
        return ReviewSession(
            id = o.optString("id", ""),
            sessionCode = o.optString("session_code", ""),
            appId = o.optString("app_id", appObj?.optString("id", "") ?: ""),
            appName = appObj?.optCleanString("name") ?: "",
            workspaceId = appObj?.optCleanString("workspace_id") ?: "",
            title = o.optCleanString("title") ?: "Sesión de Revisión en Vivo",
            status = o.optString("status", "active"),
            reporterName = o.optCleanString("reporter_name") ?: "",
            pageUrl = o.optCleanString("page_url") ?: "",
            items = items,
            consolidatedTicketId = o.optCleanString("consolidated_ticket_id"),
            screenSharing = o.optBoolean("screen_sharing", false),
            activeViewers = o.optInt("active_viewers", 0),
            createdAt = o.optString("created_at", ""),
            updatedAt = o.optString("updated_at", "")
        )
    }

    private fun parseItem(o: JSONObject): ReviewSessionItem {
        val meta = o.optJSONObject("client_metadata")
        return ReviewSessionItem(
            id = o.optString("id", ""),
            tag = o.optCleanString("tag") ?: "elem",
            selector = o.optCleanString("selector") ?: "",
            text = o.optCleanString("text") ?: "",
            htmlSnippet = o.optCleanString("html_snippet") ?: "",
            note = o.optCleanString("note") ?: "",
            severity = ReviewSeverity.fromApi(o.optCleanString("severity")),
            screenshotUrl = o.optCleanString("screenshot_url") ?: "",
            source = meta?.optCleanString("source") ?: "web",
            createdAt = o.optString("created_at", "")
        )
    }

    private fun parseIceServers(arr: JSONArray?): List<ReviewIceServerConfig> {
        if (arr == null || arr.length() == 0) {
            return listOf(
                ReviewIceServerConfig(
                    urls = listOf("stun:stun.l.google.com:19302", "stun:stun1.l.google.com:19302")
                )
            )
        }
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val urlsList = mutableListOf<String>()
                val urlsArr = obj.optJSONArray("urls")
                if (urlsArr != null) {
                    for (j in 0 until urlsArr.length()) {
                        urlsArr.optString(j).takeIf { it.isNotBlank() }?.let { urlsList.add(it) }
                    }
                } else {
                    obj.optCleanString("urls")?.let { urlsList.add(it) }
                }
                if (urlsList.isNotEmpty()) {
                    add(
                        ReviewIceServerConfig(
                            urls = urlsList,
                            username = obj.optCleanString("username"),
                            credential = obj.optCleanString("credential")
                        )
                    )
                }
            }
        }
    }

    private fun JSONObject.optCleanString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key, "").takeIf { it.isNotBlank() && it != "null" }
    }

    private data class HttpResp(val code: Int, val body: String)

    private fun normalizeUrl(baseUrl: String): String {
        val clean = baseUrl.trim().removeSuffix("/")
        if (clean.isBlank()) throw IllegalStateException("URL de servidor Kinety no configurada")
        return clean
    }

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

    private fun request(method: String, urlStr: String, token: String, body: String?): HttpResp {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer ${token.trim()}")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return HttpResp(code, text)
        } finally {
            conn.disconnect()
        }
    }

    private fun uploadMultipartWithFields(
        urlStr: String,
        token: String,
        fields: Map<String, String>,
        fileFieldName: String,
        filename: String,
        contentType: String,
        bytes: ByteArray
    ): HttpResp {
        val boundary = "KinetyReviewBoundary-${UUID.randomUUID()}"
        val lineEnd = "\r\n"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setRequestProperty("Authorization", "Bearer ${token.trim()}")
        }
        try {
            DataOutputStream(conn.outputStream).use { out ->
                fields.forEach { (k, v) ->
                    out.write("--$boundary$lineEnd".toByteArray(Charsets.UTF_8))
                    out.write("Content-Disposition: form-data; name=\"$k\"$lineEnd$lineEnd".toByteArray(Charsets.UTF_8))
                    out.write(v.toByteArray(Charsets.UTF_8))
                    out.write(lineEnd.toByteArray(Charsets.UTF_8))
                }
                out.write("--$boundary$lineEnd".toByteArray(Charsets.UTF_8))
                out.write(
                    "Content-Disposition: form-data; name=\"$fileFieldName\"; filename=\"$filename\"$lineEnd"
                        .toByteArray(Charsets.UTF_8)
                )
                out.write("Content-Type: $contentType$lineEnd$lineEnd".toByteArray(Charsets.UTF_8))
                out.write(bytes)
                out.write("$lineEnd--$boundary--$lineEnd".toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return HttpResp(code, text)
        } finally {
            conn.disconnect()
        }
    }
}
