package com.apps.kinety_mobile.data.remote

import com.apps.kinety_mobile.data.model.AIAction
import com.apps.kinety_mobile.data.model.AgentChat
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueType
import com.apps.kinety_mobile.data.model.KinetyNotification
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.model.User
import com.apps.kinety_mobile.data.model.Workspace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * REST client for the real Kinety Go backend API.
 * Supports both Clerk JWT and Personal Access Tokens (kin_...) via Authorization Bearer.
 */
object KinetyApiClient {

    suspend fun checkHealth(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val clean = normalizeUrl(baseUrl)
            val resp = request("GET", "$clean/health", token = null, body = null)
            if (resp.code in 200..299) {
                Result.success("Servidor Kinety en línea")
            } else {
                Result.failure(Exception("Servidor respondió HTTP ${resp.code}"))
            }
        } catch (e: Exception) {
            Result.failure(Exception("No se pudo conectar: ${e.message}"))
        }
    }

    suspend fun getMe(baseUrl: String, token: String): Result<User> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/me", token, null)
            requireSuccess(resp)
            val obj = JSONObject(resp.body)
            User(
                id = obj.optString("id"),
                name = obj.optString("name", "Usuario Kinety"),
                email = obj.optString("email", ""),
                initials = obj.optString("initials", "K"),
                color = obj.optString("color", "#A33C59")
            )
        }
    }

    suspend fun listWorkspaces(baseUrl: String, token: String): Result<List<Workspace>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/workspaces", token, null)
            requireSuccess(resp)
            val arr = JSONArray(resp.body)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        Workspace(
                            id = o.optString("id"),
                            name = o.optString("name", "Workspace"),
                            slug = o.optString("slug", ""),
                            plan = o.optString("plan", "free")
                        )
                    )
                }
            }
        }
    }

    suspend fun listProjects(baseUrl: String, token: String, workspaceId: String?): Result<List<Project>> = withContext(Dispatchers.IO) {
        runCatching {
            val path = if (!workspaceId.isNullOrBlank()) {
                "/api/workspaces/$workspaceId/projects"
            } else {
                "/api/projects"
            }
            val resp = request("GET", "${normalizeUrl(baseUrl)}$path", token, null)
            requireSuccess(resp)
            val arr = JSONArray(resp.body)
            buildList {
                for (i in 0 until arr.length()) {
                    add(parseProject(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun createProject(
        baseUrl: String,
        token: String,
        workspaceId: String?,
        project: Project
    ): Result<Project> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                if (!workspaceId.isNullOrBlank()) put("workspace_id", workspaceId)
                put("name", project.name)
                put("key", project.key)
                put("description", project.description)
                put("color", project.color)
                put("icon", project.icon)
            }
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/projects", token, payload.toString())
            requireSuccess(resp)
            parseProject(JSONObject(resp.body))
        }
    }

    suspend fun updateProject(
        baseUrl: String,
        token: String,
        project: Project
    ): Result<Project> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", project.name)
                put("description", project.description)
                put("color", project.color)
                put("icon", project.icon)
            }
            val resp = request("PATCH", "${normalizeUrl(baseUrl)}/api/projects/${project.id}", token, payload.toString())
            requireSuccess(resp)
            parseProject(JSONObject(resp.body))
        }
    }

    suspend fun deleteProject(baseUrl: String, token: String, projectId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("DELETE", "${normalizeUrl(baseUrl)}/api/projects/$projectId", token, null)
            requireSuccess(resp)
        }
    }

    suspend fun listProjectMembers(baseUrl: String, token: String, projectId: String): Result<List<User>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/projects/$projectId/members", token, null)
            requireSuccess(resp)
            val arr = JSONArray(resp.body)
            val seen = mutableSetOf<String>()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val u = o.optJSONObject("user") ?: o
                    val id = u.optString("id").ifBlank { o.optString("user_id") }
                    if (id.isNotBlank() && seen.add(id)) {
                        val name = u.optString("name").ifBlank { u.optString("email", "Miembro") }
                        add(
                            User(
                                id = id,
                                name = name,
                                email = u.optString("email", ""),
                                initials = u.optString("initials").ifBlank {
                                    name.split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercase() }.joinToString("").ifEmpty { "U" }
                                },
                                color = u.optString("color", "#A33C59")
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun listProjectModules(baseUrl: String, token: String, projectId: String): Result<List<ProjectModule>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/projects/$projectId/modules", token, null)
            requireSuccess(resp)
            val arr = JSONArray(resp.body)
            buildList {
                for (i in 0 until arr.length()) {
                    add(parseProjectModule(arr.getJSONObject(i), projectId, i))
                }
            }
        }
    }

    suspend fun createProjectModule(
        baseUrl: String,
        token: String,
        module: ProjectModule
    ): Result<ProjectModule> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", module.name)
                put("description", module.description)
                put("color", module.color)
            }
            val resp = request(
                "POST",
                "${normalizeUrl(baseUrl)}/api/projects/${module.projectId}/modules",
                token,
                payload.toString()
            )
            requireSuccess(resp)
            parseProjectModule(JSONObject(resp.body), module.projectId, module.sortOrder)
        }
    }

    suspend fun updateProjectModule(
        baseUrl: String,
        token: String,
        module: ProjectModule
    ): Result<ProjectModule> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", module.name)
                put("description", module.description)
                put("color", module.color)
                put("sort_order", module.sortOrder)
            }
            val resp = request(
                "PATCH",
                "${normalizeUrl(baseUrl)}/api/projects/${module.projectId}/modules/${module.id}",
                token,
                payload.toString()
            )
            requireSuccess(resp)
            parseProjectModule(JSONObject(resp.body), module.projectId, module.sortOrder)
        }
    }

    suspend fun deleteProjectModule(
        baseUrl: String,
        token: String,
        projectId: String,
        moduleId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request(
                "DELETE",
                "${normalizeUrl(baseUrl)}/api/projects/$projectId/modules/$moduleId",
                token,
                null
            )
            requireSuccess(resp)
        }
    }

    suspend fun listMyIssues(baseUrl: String, token: String, workspaceId: String?): Result<List<Issue>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = if (!workspaceId.isNullOrBlank()) {
                "${normalizeUrl(baseUrl)}/api/me/issues?scope=personal&workspace_id=${URLEncoder.encode(workspaceId, "UTF-8")}"
            } else {
                "${normalizeUrl(baseUrl)}/api/me/issues"
            }
            val resp = request("GET", url, token, null)
            requireSuccess(resp)
            parseIssuesArray(resp.body)
        }
    }

    suspend fun listProjectIssues(baseUrl: String, token: String, projectId: String): Result<List<Issue>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/projects/$projectId/issues", token, null)
            requireSuccess(resp)
            parseIssuesArray(resp.body)
        }
    }

    suspend fun createIssue(baseUrl: String, token: String, issue: Issue): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("title", issue.title)
                put("description", issue.description)
                put("status", issue.status.rawValue)
                put("priority", issue.priority.rawValue)
                put("type", issue.type.rawValue)
                if (!issue.assigneeId.isNullOrBlank()) {
                    put("assignee_id", issue.assigneeId)
                }
                if (!issue.moduleId.isNullOrBlank()) {
                    put("module_ids", JSONArray().put(issue.moduleId))
                }
            }
            val resp = request(
                "POST",
                "${normalizeUrl(baseUrl)}/api/projects/${issue.projectId}/issues",
                token,
                payload.toString()
            )
            requireSuccess(resp)
            parseIssue(JSONObject(resp.body))
        }
    }

    suspend fun updateIssue(baseUrl: String, token: String, issue: Issue): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("title", issue.title)
                put("description", issue.description)
                put("status", issue.status.rawValue)
                put("priority", issue.priority.rawValue)
                put("type", issue.type.rawValue)
                if (!issue.assigneeId.isNullOrBlank()) {
                    put("assignee_id", issue.assigneeId)
                } else {
                    put("assignee_id", JSONObject.NULL)
                }
                put(
                    "module_ids",
                    if (!issue.moduleId.isNullOrBlank()) JSONArray().put(issue.moduleId) else JSONArray()
                )
            }
            val resp = request("PATCH", "${normalizeUrl(baseUrl)}/api/issues/${issue.id}", token, payload.toString())
            requireSuccess(resp)
            parseIssue(JSONObject(resp.body))
        }
    }

    suspend fun updateIssueStatus(baseUrl: String, token: String, issueId: String, status: IssueStatus): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("status", status.rawValue)
            val resp = request("PATCH", "${normalizeUrl(baseUrl)}/api/issues/$issueId", token, payload.toString())
            requireSuccess(resp)
        }
    }

    suspend fun deleteIssue(baseUrl: String, token: String, issueId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("DELETE", "${normalizeUrl(baseUrl)}/api/issues/$issueId", token, null)
            requireSuccess(resp)
        }
    }

    // ==========================================
    // NOTIFICATIONS (INBOX)
    // ==========================================
    suspend fun listNotifications(baseUrl: String, token: String): Result<List<KinetyNotification>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/notifications", token, null)
            requireSuccess(resp)
            val trimmed = resp.body.trim()
            val arr = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("items") ?: obj.optJSONArray("notifications") ?: JSONArray()
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        KinetyNotification(
                            id = o.optString("id"),
                            type = o.optString("type", "status"),
                            title = o.optString("title", "Notificación"),
                            detail = o.optString("detail", ""),
                            issueId = o.optString("issue_id").takeIf { it.isNotBlank() && it != "null" },
                            workspaceId = o.optString("workspace_id").takeIf { it.isNotBlank() && it != "null" },
                            read = o.optBoolean("read", false),
                            archived = o.optBoolean("archived", false),
                            createdAt = o.optString("created_at", "")
                        )
                    )
                }
            }
        }
    }

    suspend fun markNotificationRead(baseUrl: String, token: String, id: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/notifications/$id/read", token, "{}")
            requireSuccess(resp)
        }
    }

    suspend fun markAllNotificationsRead(baseUrl: String, token: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/notifications/read-all", token, "{}")
            requireSuccess(resp)
        }
    }

    suspend fun archiveNotification(baseUrl: String, token: String, id: String, archived: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("archived", archived).toString()
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/notifications/$id/archive", token, payload)
            requireSuccess(resp)
        }
    }

    // ==========================================
    // CARION AI AGENT
    // ==========================================
    suspend fun listAgentChats(baseUrl: String, token: String, workspaceId: String): Result<List<AgentChat>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request(
                "GET",
                "${normalizeUrl(baseUrl)}/api/agent/chats?workspace_id=${URLEncoder.encode(workspaceId, "UTF-8")}",
                token,
                null
            )
            requireSuccess(resp)
            val arr = JSONArray(resp.body)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        AgentChat(
                            id = o.optString("id"),
                            workspaceId = o.optString("workspace_id", workspaceId),
                            title = o.optString("title", "Chat con Carion"),
                            createdAt = o.optString("created_at", "")
                        )
                    )
                }
            }
        }
    }

    suspend fun createAgentChat(baseUrl: String, token: String, workspaceId: String, title: String = "Nuevo chat"): Result<AgentChat> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("workspace_id", workspaceId).put("title", title).toString()
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/agent/chats", token, payload)
            requireSuccess(resp)
            val o = JSONObject(resp.body)
            AgentChat(
                id = o.optString("id"),
                workspaceId = o.optString("workspace_id", workspaceId),
                title = o.optString("title", title),
                createdAt = o.optString("created_at", "")
            )
        }
    }

    suspend fun listChatActions(baseUrl: String, token: String, chatId: String): Result<List<AIAction>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/agent/chats/$chatId/actions", token, null)
            requireSuccess(resp)
            val arr = JSONArray(resp.body)
            buildList {
                for (i in 0 until arr.length()) {
                    add(parseAIAction(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun agentPreview(
        baseUrl: String,
        token: String,
        workspaceId: String,
        chatId: String?,
        prompt: String
    ): Result<AIAction> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("prompt", prompt)
                put("workspace_id", workspaceId)
                if (!chatId.isNullOrBlank()) put("chat_id", chatId)
            }
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/agent/preview", token, payload.toString(), readTimeoutMs = 45_000)
            requireSuccess(resp)
            parseAIAction(JSONObject(resp.body))
        }
    }

    suspend fun agentConfirm(baseUrl: String, token: String, actionId: String): Result<AIAction> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/agent/confirm/$actionId", token, "{}", readTimeoutMs = 30_000)
            requireSuccess(resp)
            parseAIAction(JSONObject(resp.body))
        }
    }

    suspend fun agentCancel(baseUrl: String, token: String, actionId: String): Result<AIAction> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/agent/cancel/$actionId", token, "{}")
            requireSuccess(resp)
            parseAIAction(JSONObject(resp.body))
        }
    }

    // ==========================================
    // PARSERS & HTTP CORE
    // ==========================================
    private fun parseProject(o: JSONObject): Project {
        return Project(
            id = o.optString("id"),
            name = o.optString("name", "Proyecto"),
            key = o.optString("key", "PRJ"),
            description = o.optString("description", ""),
            color = o.optString("color", "#A33C59"),
            icon = o.optString("icon", "folder")
        )
    }

    private fun parseProjectModule(o: JSONObject, fallbackProjectId: String, fallbackOrder: Int = 0): ProjectModule {
        return ProjectModule(
            id = o.optString("id"),
            projectId = o.optString("project_id", fallbackProjectId).ifBlank { fallbackProjectId },
            name = o.optString("name", ""),
            description = o.optString("description", ""),
            color = o.optString("color", "#A33C59"),
            sortOrder = o.optInt("sort_order", fallbackOrder)
        )
    }

    private fun parseIssuesArray(body: String): List<Issue> {
        val arr = JSONArray(body)
        return buildList {
            for (i in 0 until arr.length()) {
                add(parseIssue(arr.getJSONObject(i)))
            }
        }
    }

    private fun parseIssue(o: JSONObject): Issue {
        val assignee = o.optJSONObject("assignee")
        val modules = o.optJSONArray("modules")
        val firstModule = if (modules != null && modules.length() > 0) modules.optJSONObject(0) else null

        return Issue(
            id = o.optString("id"),
            projectId = o.optString("project_id"),
            moduleId = firstModule?.optString("id"),
            moduleName = firstModule?.optString("name"),
            code = o.optString("code", "KIN-0"),
            title = o.optString("title", "Sin título"),
            description = o.optString("description", ""),
            status = IssueStatus.fromRaw(o.optString("status", "todo")),
            priority = IssuePriority.fromRaw(o.optString("priority", "medium")),
            type = IssueType.fromRaw(o.optString("type", "issue")),
            assigneeId = o.optString("assignee_id").takeIf { it.isNotBlank() && it != "null" }
                ?: assignee?.optString("id")?.takeIf { it.isNotBlank() },
            assigneeName = assignee?.optString("name"),
            assigneeEmail = assignee?.optString("email"),
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun parseAIAction(o: JSONObject): AIAction {
        val fields = o.optJSONObject("fields") ?: JSONObject()
        val message = fields.optString("message")
            .ifBlank { fields.optString("reply") }
            .ifBlank { fields.optString("answer") }
            .ifBlank { fields.optString("summary") }
            .ifBlank { fields.optString("title") }
            .ifBlank { o.optString("action", "Respuesta de Carion") }

        val summary = fields.optString("summary")
            .ifBlank { fields.optString("title") }
            .ifBlank { o.optString("action") }

        return AIAction(
            id = o.optString("id"),
            chatId = o.optString("chat_id").takeIf { it.isNotBlank() && it != "null" },
            prompt = o.optString("prompt", ""),
            status = o.optString("status", "confirmed"),
            action = o.optString("action", "answer"),
            summary = summary,
            message = message,
            resultIssueId = o.optString("result_issue_id").takeIf { it.isNotBlank() && it != "null" },
            createdAt = o.optString("created_at", "")
        )
    }

    private data class HttpResp(val code: Int, val body: String)

    private fun normalizeUrl(baseUrl: String): String {
        val clean = baseUrl.trim().removeSuffix("/")
        if (clean.isBlank()) {
            throw IllegalStateException("Configura primero la URL de tu servidor Kinety")
        }
        return clean
    }

    private fun requireSuccess(resp: HttpResp) {
        if (resp.code !in 200..299) {
            val errMsg = try {
                JSONObject(resp.body).optString("error").takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            } ?: "Error HTTP ${resp.code}"
            throw Exception(errMsg)
        }
    }

    private fun request(
        method: String,
        urlStr: String,
        token: String?,
        body: String?,
        readTimeoutMs: Int = 15_000
    ): HttpResp {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", "application/json")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        if (body != null) {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return HttpResp(code, text)
    }
}
