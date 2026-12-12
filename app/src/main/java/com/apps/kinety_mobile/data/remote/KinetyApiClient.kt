package com.apps.kinety_mobile.data.remote

import com.apps.kinety_mobile.data.model.AIAction
import com.apps.kinety_mobile.data.model.AgentChat
import com.apps.kinety_mobile.data.model.AgentReadTrace
import com.apps.kinety_mobile.data.model.AgentRejectedAction
import com.apps.kinety_mobile.data.model.AgentToolCall
import com.apps.kinety_mobile.data.model.AgentToolResult
import com.apps.kinety_mobile.data.model.AgentUIContext
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssueAttachment
import com.apps.kinety_mobile.data.model.IssueComment
import com.apps.kinety_mobile.data.model.IssueEvent
import com.apps.kinety_mobile.data.model.IssueGoal
import com.apps.kinety_mobile.data.model.IssueLabel
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueReactionGroup
import com.apps.kinety_mobile.data.model.IssueRef
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueType
import com.apps.kinety_mobile.data.model.IssueVersion
import com.apps.kinety_mobile.data.model.KinetyNotification
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.model.User
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.data.model.WorkspaceInvitation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataOutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

class KinetyHttpException(val code: Int, message: String) : Exception(message)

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

    suspend fun createPersonalAccessToken(
        baseUrl: String,
        clerkJwt: String,
        name: String = "Kinety Mobile"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("name", name).toString()
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/me/tokens", clerkJwt, payload)
            requireSuccess(resp)
            val token = JSONObject(resp.body).optString("token", "")
            if (!token.startsWith("kin_")) {
                throw Exception("Token móvil inválido")
            }
            token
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

    suspend fun createWorkspace(
        baseUrl: String,
        token: String,
        name: String,
        slug: String? = null
    ): Result<Workspace> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", name.trim())
                if (!slug.isNullOrBlank()) {
                    put("slug", slug.trim())
                }
            }
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/workspaces", token, payload.toString())
            requireSuccess(resp)
            val o = JSONObject(resp.body)
            Workspace(
                id = o.optString("id"),
                name = o.optString("name", name.trim()),
                slug = o.optString("slug", slug.orEmpty()),
                plan = o.optString("plan", "free")
            )
        }
    }

    suspend fun listMyInvitations(baseUrl: String, token: String): Result<List<WorkspaceInvitation>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/me/invitations", token, null)
            requireSuccess(resp)
            val arr = JSONArray(resp.body)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val wsObj = o.optJSONObject("workspace")
                    val inviterObj = o.optJSONObject("invited_by_user")
                    add(
                        WorkspaceInvitation(
                            id = o.optString("id"),
                            workspaceId = o.optString("workspace_id"),
                            email = o.optString("email", ""),
                            role = o.optString("role", "Member"),
                            invitedBy = o.optString("invited_by", ""),
                            status = o.optString("status", "pending"),
                            workspaceName = wsObj?.optString("name", "").orEmpty(),
                            invitedByName = inviterObj?.optString("name", "").orEmpty(),
                            invitedByEmail = inviterObj?.optString("email", "").orEmpty(),
                            createdAt = o.optString("created_at", "")
                        )
                    )
                }
            }
        }
    }

    suspend fun acceptInvitation(baseUrl: String, token: String, invitationId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/invitations/$invitationId/accept", token, "{}")
            requireSuccess(resp)
        }
    }

    suspend fun rejectInvitation(baseUrl: String, token: String, invitationId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/invitations/$invitationId/reject", token, "{}")
            requireSuccess(resp)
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
            parseMembersArray(resp.body)
        }
    }

    suspend fun listWorkspaceMembers(baseUrl: String, token: String, workspaceId: String): Result<List<User>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/workspaces/$workspaceId/members", token, null)
            requireSuccess(resp)
            parseMembersArray(resp.body)
        }
    }

    private fun parseMembersArray(body: String): List<User> {
        val arr = JSONArray(body)
        val seen = mutableSetOf<String>()
        return buildList {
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
            val clean = normalizeUrl(baseUrl)
            val url = if (!workspaceId.isNullOrBlank()) {
                "$clean/api/me/issues?scope=personal&workspace_id=${URLEncoder.encode(workspaceId, "UTF-8")}"
            } else {
                "$clean/api/me/issues"
            }
            val resp = request("GET", url, token, null)
            requireSuccess(resp)
            parseIssuesArray(resp.body, clean)
        }
    }

    suspend fun listProjectIssues(baseUrl: String, token: String, projectId: String): Result<List<Issue>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val resp = request("GET", "$clean/api/projects/$projectId/issues", token, null)
            requireSuccess(resp)
            parseIssuesArray(resp.body, clean)
        }
    }

    suspend fun getIssue(baseUrl: String, token: String, issueId: String): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val resp = request("GET", "$clean/api/issues/$issueId", token, null)
            requireSuccess(resp)
            parseIssue(JSONObject(resp.body), clean)
        }
    }

    suspend fun createIssue(baseUrl: String, token: String, issue: Issue): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val payload = JSONObject().apply {
                put("title", issue.title)
                put("description", issue.description)
                put("status", issue.status.rawValue)
                put("priority", issue.priority.rawValue)
                put("type", issue.type.rawValue)
                if (!issue.assigneeId.isNullOrBlank()) {
                    put("assignee_id", issue.assigneeId)
                }
                if (!issue.dueDate.isNullOrBlank()) {
                    put("due_date", issue.dueDate)
                }
                if (!issue.goalId.isNullOrBlank()) {
                    put("goal_id", issue.goalId)
                }
                val modIds = issue.modules.map { it.id }.ifEmpty {
                    listOfNotNull(issue.moduleId?.takeIf { it.isNotBlank() })
                }
                if (modIds.isNotEmpty()) {
                    put("module_ids", JSONArray(modIds))
                }
            }
            val resp = request(
                "POST",
                "$clean/api/projects/${issue.projectId}/issues",
                token,
                payload.toString()
            )
            requireSuccess(resp)
            parseIssue(JSONObject(resp.body), clean)
        }
    }

    suspend fun updateIssue(baseUrl: String, token: String, issue: Issue): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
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
                if (!issue.dueDate.isNullOrBlank()) {
                    put("due_date", issue.dueDate)
                } else {
                    put("due_date", JSONObject.NULL)
                }
                if (!issue.goalId.isNullOrBlank()) {
                    put("goal_id", issue.goalId)
                } else {
                    put("goal_id", JSONObject.NULL)
                }
                put("reviewed", issue.reviewed)
                put("review_notes", issue.reviewNotes)
                val modIds = issue.modules.map { it.id }.ifEmpty {
                    listOfNotNull(issue.moduleId?.takeIf { it.isNotBlank() })
                }
                put("module_ids", JSONArray(modIds))
            }
            val resp = request("PATCH", "$clean/api/issues/${issue.id}", token, payload.toString())
            requireSuccess(resp)
            parseIssue(JSONObject(resp.body), clean)
        }
    }

    suspend fun updateIssueStatus(baseUrl: String, token: String, issueId: String, status: IssueStatus): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("status", status.rawValue)
            val resp = request("PATCH", "${normalizeUrl(baseUrl)}/api/issues/$issueId", token, payload.toString())
            requireSuccess(resp)
        }
    }

    suspend fun patchIssueFields(baseUrl: String, token: String, issueId: String, payload: JSONObject): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val resp = request("PATCH", "$clean/api/issues/$issueId", token, payload.toString())
            requireSuccess(resp)
            parseIssue(JSONObject(resp.body), clean)
        }
    }

    suspend fun deleteIssue(baseUrl: String, token: String, issueId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("DELETE", "${normalizeUrl(baseUrl)}/api/issues/$issueId", token, null)
            requireSuccess(resp)
        }
    }

    // ==========================================
    // GOALS, LABELS, SUBTASKS, DEPENDENCIES, COMMENTS, ATTACHMENTS, VERSIONS
    // ==========================================
    suspend fun listProjectGoals(baseUrl: String, token: String, projectId: String): Result<List<IssueGoal>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/projects/$projectId/goals", token, null)
            requireSuccess(resp)
            val arr = JSONArray(resp.body)
            buildList {
                for (i in 0 until arr.length()) {
                    add(parseGoal(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun createGoal(
        baseUrl: String,
        token: String,
        projectId: String,
        name: String,
        description: String,
        color: String,
        status: String,
        targetDate: String?
    ): Result<IssueGoal> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", name.trim())
                put("description", description.trim())
                put("color", color)
                put("status", status)
                if (!targetDate.isNullOrBlank()) {
                    put("target_date", targetDate.trim())
                }
            }
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/projects/$projectId/goals", token, payload.toString())
            requireSuccess(resp)
            parseGoal(JSONObject(resp.body))
        }
    }

    suspend fun updateGoal(
        baseUrl: String,
        token: String,
        goalId: String,
        name: String,
        description: String,
        color: String,
        status: String,
        targetDate: String?
    ): Result<IssueGoal> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", name.trim())
                put("description", description.trim())
                put("color", color)
                put("status", status)
                if (targetDate.isNullOrBlank()) {
                    put("target_date", JSONObject.NULL)
                } else {
                    put("target_date", targetDate.trim())
                }
            }
            val resp = request("PATCH", "${normalizeUrl(baseUrl)}/api/goals/$goalId", token, payload.toString())
            requireSuccess(resp)
            parseGoal(JSONObject(resp.body))
        }
    }

    suspend fun deleteGoal(baseUrl: String, token: String, goalId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("DELETE", "${normalizeUrl(baseUrl)}/api/goals/$goalId", token, null)
            requireSuccess(resp)
        }
    }

    suspend fun listProjectLabels(baseUrl: String, token: String, projectId: String): Result<List<IssueLabel>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/projects/$projectId/labels", token, null)
            requireSuccess(resp)
            val arr = JSONArray(resp.body)
            buildList {
                for (i in 0 until arr.length()) {
                    add(parseLabel(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun createProjectLabel(
        baseUrl: String,
        token: String,
        projectId: String,
        name: String,
        color: String
    ): Result<IssueLabel> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("name", name).put("color", color)
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/projects/$projectId/labels", token, payload.toString())
            requireSuccess(resp)
            parseLabel(JSONObject(resp.body))
        }
    }

    suspend fun setIssueLabels(
        baseUrl: String,
        token: String,
        issueId: String,
        labelIds: List<String>
    ): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val payload = JSONObject().put("label_ids", JSONArray(labelIds))
            val resp = request("PUT", "$clean/api/issues/$issueId/labels", token, payload.toString())
            requireSuccess(resp)
            parseIssue(JSONObject(resp.body), clean)
        }
    }

    suspend fun createSubtask(
        baseUrl: String,
        token: String,
        parentIssueId: String,
        title: String
    ): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val payload = JSONObject().put("title", title)
            val resp = request("POST", "$clean/api/issues/$parentIssueId/subtasks", token, payload.toString())
            requireSuccess(resp)
            parseIssue(JSONObject(resp.body), clean)
        }
    }

    suspend fun setIssueParent(
        baseUrl: String,
        token: String,
        issueId: String,
        parentId: String?
    ): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val payload = JSONObject().apply {
                if (!parentId.isNullOrBlank()) put("parent_id", parentId) else put("parent_id", JSONObject.NULL)
            }
            val resp = request("PUT", "$clean/api/issues/$issueId/parent", token, payload.toString())
            requireSuccess(resp)
            parseIssue(JSONObject(resp.body), clean)
        }
    }

    suspend fun addIssueDependency(
        baseUrl: String,
        token: String,
        issueId: String,
        otherIssueId: String,
        relation: String // "blocks" or "blocked_by"
    ): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val payload = JSONObject().put("issue_id", otherIssueId).put("relation", relation)
            val resp = request("POST", "$clean/api/issues/$issueId/dependencies", token, payload.toString())
            requireSuccess(resp)
            val root = JSONObject(resp.body)
            parseIssue(root.optJSONObject("issue") ?: root, clean)
        }
    }

    suspend fun removeIssueDependency(
        baseUrl: String,
        token: String,
        issueId: String,
        otherIssueId: String
    ): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val resp = request("DELETE", "$clean/api/issues/$issueId/dependencies/$otherIssueId", token, null)
            requireSuccess(resp)
            val root = JSONObject(resp.body)
            parseIssue(root.optJSONObject("issue") ?: root, clean)
        }
    }

    suspend fun listIssueComments(baseUrl: String, token: String, issueId: String): Result<List<IssueComment>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/issues/$issueId/comments", token, null)
            requireSuccess(resp)
            val trimmed = resp.body.trim()
            val arr = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                JSONObject(trimmed).optJSONArray("comments") ?: JSONArray()
            }
            buildList {
                for (i in 0 until arr.length()) {
                    add(parseComment(arr.getJSONObject(i)))
                }
            }
        }
    }

    suspend fun createIssueComment(
        baseUrl: String,
        token: String,
        issueId: String,
        body: String
    ): Result<IssueComment> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("body", body)
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/issues/$issueId/comments", token, payload.toString())
            requireSuccess(resp)
            parseComment(JSONObject(resp.body))
        }
    }

    suspend fun deleteIssueComment(baseUrl: String, token: String, commentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("DELETE", "${normalizeUrl(baseUrl)}/api/issue-comments/$commentId", token, null)
            requireSuccess(resp)
        }
    }

    suspend fun toggleIssueCommentReaction(
        baseUrl: String,
        token: String,
        issueId: String,
        commentId: String,
        emoji: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("emoji", emoji)
            val resp = request(
                "POST",
                "${normalizeUrl(baseUrl)}/api/issues/$issueId/comments/$commentId/reactions",
                token,
                payload.toString()
            )
            requireSuccess(resp)
        }
    }

    suspend fun uploadIssueAttachment(
        baseUrl: String,
        token: String,
        issueId: String,
        filename: String,
        contentType: String,
        bytes: ByteArray
    ): Result<IssueAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val resp = uploadMultipartFile(
                urlStr = "$clean/api/issues/$issueId/attachments",
                token = token,
                fieldName = "file",
                filename = filename,
                contentType = contentType,
                bytes = bytes
            )
            requireSuccess(resp)
            parseAttachment(JSONObject(resp.body), clean)
        }
    }

    suspend fun deleteAttachment(baseUrl: String, token: String, attachmentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("DELETE", "${normalizeUrl(baseUrl)}/api/attachments/$attachmentId", token, null)
            requireSuccess(resp)
        }
    }

    suspend fun listIssueVersions(baseUrl: String, token: String, issueId: String): Result<List<IssueVersion>> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/issues/$issueId/versions", token, null)
            requireSuccess(resp)
            val arr = JSONArray(resp.body)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        IssueVersion(
                            id = o.optString("id"),
                            issueId = o.optString("issue_id", issueId),
                            title = o.optString("title", ""),
                            description = o.optString("description", ""),
                            createdAt = o.optString("created_at", ""),
                            updatedAt = o.optString("updated_at", "")
                        )
                    )
                }
            }
        }
    }

    suspend fun restoreIssueVersion(
        baseUrl: String,
        token: String,
        issueId: String,
        versionId: String
    ): Result<Issue> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeUrl(baseUrl)
            val resp = request("POST", "$clean/api/issues/$issueId/versions/$versionId/restore", token, "{}")
            requireSuccess(resp)
            parseIssue(JSONObject(resp.body), clean)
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
                    val meta = o.optJSONObject("metadata")
                    val appName = meta?.optString("app_name")?.takeIf { it.isNotBlank() && it != "null" }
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
                            createdAt = o.optString("created_at", ""),
                            appName = appName,
                            occurrences = o.optInt("occurrences", 1).coerceAtLeast(1)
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

    /**
     * Connects to the Kinety SSE notification stream (/api/notifications/stream).
     * Calls [onEvent] for every server-pushed event (ignoring heartbeats and initial 'connected').
     */
    suspend fun streamNotifications(
        baseUrl: String,
        token: String,
        onEvent: suspend (eventType: String, data: String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${normalizeUrl(baseUrl)}/api/notifications/stream"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 45_000 // Server sends ": ping" every 20s
                setRequestProperty("Accept", "text/event-stream")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    val errText = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw KinetyHttpException(code, errText.ifBlank { "SSE HTTP $code" })
                }
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    var currentEvent = "message"
                    val dataBuilder = StringBuilder()
                    while (currentCoroutineContext().isActive) {
                        val line = reader.readLine() ?: break
                        when {
                            line.startsWith(":") -> {
                                // Heartbeat ping, keep alive
                            }
                            line.startsWith("event:") -> {
                                currentEvent = line.removePrefix("event:").trim()
                            }
                            line.startsWith("data:") -> {
                                if (dataBuilder.isNotEmpty()) dataBuilder.append('\n')
                                dataBuilder.append(line.removePrefix("data:").trim())
                            }
                            line.isEmpty() -> {
                                val data = dataBuilder.toString()
                                if (data.isNotEmpty() && currentEvent != "connected") {
                                    onEvent(currentEvent, data)
                                }
                                currentEvent = "message"
                                dataBuilder.clear()
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    // ==========================================
    // CARION AI AGENT
    // ==========================================
    suspend fun getAgentAutoMode(baseUrl: String, token: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("GET", "${normalizeUrl(baseUrl)}/api/agent/preferences", token, null)
            requireSuccess(resp)
            JSONObject(resp.body).optBoolean("auto_mode", false)
        }
    }

    suspend fun setAgentAutoMode(baseUrl: String, token: String, autoMode: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("auto_mode", autoMode).toString()
            val resp = request("PUT", "${normalizeUrl(baseUrl)}/api/agent/preferences", token, payload)
            requireSuccess(resp)
            JSONObject(resp.body).optBoolean("auto_mode", autoMode)
        }
    }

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

    suspend fun deleteAgentChat(baseUrl: String, token: String, chatId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("DELETE", "${normalizeUrl(baseUrl)}/api/agent/chats/$chatId", token, null)
            requireSuccess(resp)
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
        prompt: String,
        imagesData: List<String> = emptyList(),
        uiContext: AgentUIContext? = null
    ): Result<AIAction> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("prompt", prompt)
                put("workspace_id", workspaceId)
                if (!chatId.isNullOrBlank()) put("chat_id", chatId)
                if (imagesData.isNotEmpty()) {
                    put("images_data", JSONArray(imagesData.take(3)))
                }
                if (uiContext != null) {
                    val uiObj = JSONObject().apply {
                        if (uiContext.view.isNotBlank()) put("view", uiContext.view)
                        if (!uiContext.projectId.isNullOrBlank()) put("project_id", uiContext.projectId)
                        if (!uiContext.issueId.isNullOrBlank()) put("issue_id", uiContext.issueId)
                    }
                    put("ui_context", uiObj)
                }
            }
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/agent/preview", token, payload.toString(), readTimeoutMs = 60_000)
            requireSuccess(resp)
            parseAIAction(JSONObject(resp.body))
        }
    }

    suspend fun agentConfirm(baseUrl: String, token: String, actionId: String): Result<AIAction> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/agent/confirm/$actionId", token, "{}", readTimeoutMs = 45_000)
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

    suspend fun agentRestore(baseUrl: String, token: String, actionId: String): Result<AIAction> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = request("POST", "${normalizeUrl(baseUrl)}/api/agent/actions/$actionId/restore", token, "{}", readTimeoutMs = 30_000)
            requireSuccess(resp)
            parseAIAction(JSONObject(resp.body))
        }
    }

    suspend fun rateAgentAction(baseUrl: String, token: String, actionId: String, rating: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("rating", rating).toString()
            val resp = request("PUT", "${normalizeUrl(baseUrl)}/api/agent/actions/$actionId/rating", token, payload)
            requireSuccess(resp)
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

    private fun parseIssuesArray(body: String, baseUrl: String = ""): List<Issue> {
        val arr = JSONArray(body)
        return buildList {
            for (i in 0 until arr.length()) {
                add(parseIssue(arr.getJSONObject(i), baseUrl))
            }
        }
    }

    private fun parseGoal(o: JSONObject): IssueGoal {
        val tagsArr = o.optJSONArray("tags")
        val tags = buildList {
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    val t = tagsArr.optString(i).trim()
                    if (t.isNotEmpty()) add(t)
                }
            }
        }
        return IssueGoal(
            id = o.optString("id"),
            projectId = o.optString("project_id", ""),
            name = o.optString("name", "Meta"),
            description = o.optString("description", ""),
            status = o.optString("status", "in_progress"),
            color = o.optString("color", "#A33C59"),
            targetDate = normalizeDateOnly(o.optCleanString("target_date")),
            issuesCount = o.optInt("issues_count", 0),
            doneCount = o.optInt("done_count", 0),
            progressPercent = o.optInt("progress_percent", 0),
            tags = tags
        )
    }

    private fun parseLabel(o: JSONObject): IssueLabel {
        return IssueLabel(
            id = o.optString("id"),
            projectId = o.optString("project_id", ""),
            name = o.optString("name", ""),
            color = o.optString("color", "#A33C59")
        )
    }

    private fun parseIssueRef(o: JSONObject): IssueRef {
        return IssueRef(
            id = o.optString("id"),
            code = o.optString("code", ""),
            title = o.optString("title", ""),
            status = IssueStatus.fromRaw(o.optString("status", "todo"))
        )
    }

    private fun parseAttachment(o: JSONObject, baseUrl: String): IssueAttachment {
        val rawUrl = o.optString("url", "")
        val resolvedUrl = when {
            rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
            rawUrl.startsWith("/") && baseUrl.isNotBlank() -> "$baseUrl$rawUrl"
            else -> rawUrl
        }
        return IssueAttachment(
            id = o.optString("id"),
            issueId = o.optString("issue_id", ""),
            filename = o.optString("filename", "archivo"),
            contentType = o.optString("content_type", "application/octet-stream"),
            sizeBytes = o.optLong("size_bytes", 0L),
            url = resolvedUrl,
            createdAt = o.optString("created_at", "")
        )
    }

    private fun parseComment(o: JSONObject): IssueComment {
        val author = o.optJSONObject("author")
        val authorName = author?.optString("name")?.takeIf { it.isNotBlank() } ?: "Usuario"
        val groupsArr = o.optJSONArray("reaction_groups")
        val groups = buildList {
            if (groupsArr != null) {
                for (i in 0 until groupsArr.length()) {
                    val g = groupsArr.optJSONObject(i) ?: continue
                    add(
                        IssueReactionGroup(
                            emoji = g.optString("emoji"),
                            count = g.optInt("count", 0),
                            me = g.optBoolean("me", false)
                        )
                    )
                }
            }
        }
        return IssueComment(
            id = o.optString("id"),
            issueId = o.optString("issue_id", ""),
            parentId = o.optCleanString("parent_id"),
            authorId = o.optString("author_id", ""),
            authorName = authorName,
            authorInitials = author?.optString("initials")?.takeIf { it.isNotBlank() }
                ?: authorName.take(2).uppercase(),
            authorColor = author?.optString("color")?.takeIf { it.isNotBlank() } ?: "#A33C59",
            body = o.optString("body", ""),
            createdAt = o.optString("created_at", ""),
            reactionGroups = groups
        )
    }

    private fun parseIssue(o: JSONObject, baseUrl: String = ""): Issue {
        val projectId = o.optString("project_id")
        val assignee = o.optJSONObject("assignee")
        val creator = o.optJSONObject("creator")
        val goalObj = o.optJSONObject("goal")
        val modulesArr = o.optJSONArray("modules")
        val parsedModules = buildList {
            if (modulesArr != null) {
                for (i in 0 until modulesArr.length()) {
                    val m = modulesArr.optJSONObject(i) ?: continue
                    add(parseProjectModule(m, projectId, i))
                }
            }
        }
        val firstModule = parsedModules.firstOrNull()

        val labelsArr = o.optJSONArray("labels")
        val labels = buildList {
            if (labelsArr != null) {
                for (i in 0 until labelsArr.length()) {
                    labelsArr.optJSONObject(i)?.let { add(parseLabel(it)) }
                }
            }
        }

        val blocksArr = o.optJSONArray("blocks")
        val blocks = buildList {
            if (blocksArr != null) {
                for (i in 0 until blocksArr.length()) {
                    blocksArr.optJSONObject(i)?.let { add(parseIssueRef(it)) }
                }
            }
        }

        val blockedByArr = o.optJSONArray("blocked_by")
        val blockedBy = buildList {
            if (blockedByArr != null) {
                for (i in 0 until blockedByArr.length()) {
                    blockedByArr.optJSONObject(i)?.let { add(parseIssueRef(it)) }
                }
            }
        }

        val attachmentsArr = o.optJSONArray("attachments")
        val attachments = buildList {
            if (attachmentsArr != null) {
                for (i in 0 until attachmentsArr.length()) {
                    attachmentsArr.optJSONObject(i)?.let { add(parseAttachment(it, baseUrl)) }
                }
            }
        }

        val activityArr = o.optJSONArray("activity")
        val activity = buildList {
            if (activityArr != null) {
                for (i in 0 until activityArr.length()) {
                    val ev = activityArr.optJSONObject(i) ?: continue
                    val actor = ev.optJSONObject("actor")
                    val actorName = actor?.optString("name")?.takeIf { it.isNotBlank() }
                        ?: if (ev.optBoolean("ai", false)) "Carion AI" else "Sistema"
                    add(
                        IssueEvent(
                            id = ev.optString("id"),
                            issueId = ev.optString("issue_id", o.optString("id")),
                            actorName = actorName,
                            actorInitials = actor?.optString("initials")?.takeIf { it.isNotBlank() }
                                ?: actorName.take(2).uppercase(),
                            actorColor = actor?.optString("color")?.takeIf { it.isNotBlank() } ?: "#A33C59",
                            text = ev.optString("text", ""),
                            ai = ev.optBoolean("ai", false),
                            createdAt = ev.optString("created_at", "")
                        )
                    )
                }
            }
        }

        val parsedGoal = goalObj?.let { parseGoal(it) }

        return Issue(
            id = o.optString("id"),
            projectId = projectId,
            moduleId = firstModule?.id,
            moduleName = firstModule?.name,
            modules = parsedModules,
            code = o.optString("code", "KIN-0"),
            title = o.optString("title", "Sin título"),
            description = o.optString("description", ""),
            status = IssueStatus.fromRaw(o.optString("status", "todo")),
            priority = IssuePriority.fromRaw(o.optString("priority", "medium")),
            type = IssueType.fromRaw(o.optString("type", "issue")),
            assigneeId = o.optCleanString("assignee_id") ?: assignee?.optCleanString("id"),
            assigneeName = assignee?.optCleanString("name"),
            assigneeEmail = assignee?.optCleanString("email"),
            creatorName = creator?.optCleanString("name"),
            aiGenerated = o.optBoolean("ai_generated", false),
            dueDate = normalizeDateOnly(o.optCleanString("due_date")),
            reviewed = o.optBoolean("reviewed", false),
            reviewedAt = o.optCleanString("reviewed_at"),
            reviewNotes = o.optString("review_notes", ""),
            goalId = o.optCleanString("goal_id") ?: parsedGoal?.id,
            goalName = parsedGoal?.name,
            goal = parsedGoal,
            parentId = o.optCleanString("parent_id"),
            parentCode = o.optCleanString("parent_code"),
            subtasksTotal = o.optInt("subtasks_total", 0),
            subtasksDone = o.optInt("subtasks_done", 0),
            commentsCount = o.optInt("comments_count", 0),
            labels = labels,
            blocks = blocks,
            blockedBy = blockedBy,
            attachments = attachments,
            activity = activity,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun JSONObject.optCleanString(key: String): String? {
        if (isNull(key)) return null
        return optString(key, "").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    }

    private fun normalizeDateOnly(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return raw.trim().take(10).takeIf { it.length == 10 && it[4] == '-' && it[7] == '-' }
    }

    private fun agentToolLabel(name: String): String = when (name) {
        "search_issues" -> "Buscó issues"
        "get_issue_details" -> "Revisó una issue"
        "search_tickets" -> "Buscó tickets"
        "get_ticket_details" -> "Revisó un ticket"
        "list_goals" -> "Consultó metas"
        "get_project_summary" -> "Consultó el proyecto"
        "get_project_economics" -> "Consultó costos"
        "search_documents" -> "Buscó documentos"
        "get_document_details" -> "Consultó un documento"
        "list_workspace_members" -> "Consultó miembros"
        "create_issue" -> "Crear issue"
        "update_issue" -> "Actualizar issue"
        "move_issue" -> "Mover issue de proyecto"
        "assign_issue" -> "Asignar issue"
        "assign_to_goal" -> "Asignar issues a meta"
        "set_issue_status" -> "Cambiar estado de issue"
        "delete_issue" -> "Eliminar issue"
        "delete_issues_by_status" -> "Eliminar issues por estado"
        "restore_issue" -> "Restaurar issue"
        "add_issue_comment" -> "Agregar comentario"
        "attach_issue_image" -> "Adjuntar imagen a issue"
        "create_project" -> "Crear proyecto"
        "update_project" -> "Actualizar proyecto"
        "add_project_member" -> "Agregar miembro a proyecto"
        "remove_project_member" -> "Quitar miembro de proyecto"
        "create_goal" -> "Crear meta / hito"
        "update_goal" -> "Actualizar meta"
        "delete_goal" -> "Eliminar meta"
        "remove_goal_issue" -> "Quitar issue de meta"
        "create_project_module" -> "Crear módulo"
        "update_project_module" -> "Actualizar módulo"
        "archive_project_module" -> "Archivar módulo"
        "create_document" -> "Crear documento"
        "update_document" -> "Actualizar documento"
        "delete_document" -> "Eliminar documento"
        "invite_workspace_member" -> "Invitar miembro al workspace"
        "log_project_expense" -> "Registrar gasto"
        "mark_notifications_read" -> "Marcar notificaciones leídas"
        "promote_ticket_to_issue" -> "Convertir ticket en issue"
        "reply_ticket" -> "Responder ticket"
        "set_ticket_status" -> "Cambiar estado de ticket"
        "set_ticket_severity" -> "Cambiar severidad de ticket"
        "assign_ticket" -> "Asignar ticket"
        else -> name.replace("_", " ").replaceFirstChar { it.uppercase() }
    }

    private fun parseToolResult(r: JSONObject): AgentToolResult {
        val trashArr = r.optJSONArray("trash_ids")
        val trashIds = buildList {
            if (trashArr != null) {
                for (i in 0 until trashArr.length()) {
                    val v = trashArr.optString(i)
                    if (v.isNotBlank()) add(v)
                }
            }
        }
        return AgentToolResult(
            toolCallId = r.optString("tool_call_id", ""),
            name = r.optString("name", ""),
            ok = r.optBoolean("ok", true),
            message = r.optString("message", ""),
            issueId = r.optCleanString("issue_id"),
            issueCode = r.optCleanString("issue_code"),
            restorable = r.optBoolean("restorable", false),
            trashIds = trashIds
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

        val toolCallsArr = fields.optJSONArray("tool_calls")
        val toolCalls = buildList {
            if (toolCallsArr != null) {
                for (i in 0 until toolCallsArr.length()) {
                    val tc = toolCallsArr.optJSONObject(i) ?: continue
                    val name = tc.optString("name", "")
                    val args = tc.optJSONObject("arguments") ?: JSONObject()
                    val resolved = tc.optJSONObject("resolved")
                    val detailParts = buildList {
                        val title = args.optCleanString("title") ?: args.optCleanString("name")
                        val code = resolved?.optCleanString("issue_code") ?: args.optCleanString("issue_code")
                        val projName = resolved?.optCleanString("project_name") ?: args.optCleanString("project_name")
                        val status = args.optCleanString("status")
                        val priority = args.optCleanString("priority")
                        val body = args.optCleanString("body")
                        if (code != null) add(code)
                        if (title != null) add(title)
                        if (projName != null) add("en $projName")
                        if (status != null) add("→ $status")
                        if (priority != null) add("($priority)")
                        if (body != null) add("\"${body.take(60)}\"")
                    }
                    add(
                        AgentToolCall(
                            id = tc.optString("id", "tc-$i"),
                            name = name,
                            label = agentToolLabel(name),
                            detail = detailParts.joinToString(" · "),
                            isDeletion = name.startsWith("delete_") || name == "remove_project_member" || name == "archive_project_module"
                        )
                    )
                }
            }
        }

        val resultsArr = fields.optJSONArray("results")
        val results = buildList {
            if (resultsArr != null) {
                for (i in 0 until resultsArr.length()) {
                    resultsArr.optJSONObject(i)?.let { add(parseToolResult(it)) }
                }
            }
        }

        val restorationsArr = fields.optJSONArray("restorations")
        val restorations = buildList {
            if (restorationsArr != null) {
                for (i in 0 until restorationsArr.length()) {
                    restorationsArr.optJSONObject(i)?.let { add(parseToolResult(it)) }
                }
            }
        }

        val readTraceArr = fields.optJSONArray("read_trace")
        val readTrace = buildList {
            if (readTraceArr != null) {
                for (i in 0 until readTraceArr.length()) {
                    val rt = readTraceArr.optJSONObject(i) ?: continue
                    val name = rt.optString("name", "")
                    add(
                        AgentReadTrace(
                            name = name,
                            label = agentToolLabel(name),
                            ok = rt.optBoolean("ok", true),
                            error = rt.optString("error", "")
                        )
                    )
                }
            }
        }

        val rejectedArr = fields.optJSONArray("rejected")
        val rejected = buildList {
            if (rejectedArr != null) {
                for (i in 0 until rejectedArr.length()) {
                    val rej = rejectedArr.optJSONObject(i) ?: continue
                    add(
                        AgentRejectedAction(
                            name = rej.optString("name", ""),
                            description = rej.optString("description", ""),
                            reason = rej.optString("reason", "Permiso denegado")
                        )
                    )
                }
            }
        }

        val clarifArr = fields.optJSONArray("clarification_options")
        val clarifications = buildList {
            if (clarifArr != null) {
                for (i in 0 until clarifArr.length()) {
                    val opt = clarifArr.optString(i)
                    if (opt.isNotBlank()) add(opt)
                }
            }
        }

        val imgsCount = fields.optJSONArray("images_data")?.length()
            ?: if (!fields.optCleanString("image_data").isNullOrBlank()) 1 else 0

        return AIAction(
            id = o.optString("id"),
            chatId = o.optCleanString("chat_id"),
            prompt = o.optString("prompt", ""),
            status = o.optString("status", "confirmed"),
            action = o.optString("action", "answer"),
            summary = summary,
            message = message,
            resultIssueId = o.optCleanString("result_issue_id")
                ?: results.firstNotNullOfOrNull { it.issueId },
            toolCalls = toolCalls,
            results = results,
            readTrace = readTrace,
            rejected = rejected,
            clarificationOptions = clarifications,
            restorations = restorations,
            autoNote = fields.optString("auto_note", ""),
            error = fields.optString("error", ""),
            attachedImagesCount = imgsCount,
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
            throw KinetyHttpException(resp.code, errMsg)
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

    private fun uploadMultipartFile(
        urlStr: String,
        token: String?,
        fieldName: String,
        filename: String,
        contentType: String,
        bytes: ByteArray
    ): HttpResp {
        val boundary = "KinetyBoundary-${UUID.randomUUID()}"
        val lineEnd = "\r\n"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
            }
        }
        DataOutputStream(conn.outputStream).use { out ->
            out.writeBytes("--$boundary$lineEnd")
            out.writeBytes("Content-Disposition: form-data; name=\"$fieldName\"; filename=\"$filename\"$lineEnd")
            out.writeBytes("Content-Type: $contentType$lineEnd$lineEnd")
            out.write(bytes)
            out.writeBytes("$lineEnd--$boundary--$lineEnd")
            out.flush()
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return HttpResp(code, text)
    }
}
