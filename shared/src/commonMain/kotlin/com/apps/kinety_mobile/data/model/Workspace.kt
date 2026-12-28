package com.apps.kinety_mobile.data.model

enum class AuthMode {
    CLERK,
    PAT,
    LOCAL;

    companion object {
        fun fromName(raw: String?): AuthMode = entries.firstOrNull { it.name == raw } ?: LOCAL
    }
}

data class Workspace(
    val id: String,
    val name: String,
    val slug: String = "",
    val plan: String = "free"
)

data class WorkspaceInvitation(
    val id: String,
    val workspaceId: String,
    val email: String = "",
    val role: String = "Member",
    val invitedBy: String = "",
    val status: String = "pending",
    val workspaceName: String = "",
    val invitedByName: String = "",
    val invitedByEmail: String = "",
    val createdAt: String = ""
)

data class KinetyNotification(
    val id: String,
    val type: String,
    val title: String,
    val detail: String,
    val issueId: String? = null,
    val workspaceId: String? = null,
    val read: Boolean = false,
    val archived: Boolean = false,
    val createdAt: String = "",
    val ticketId: String? = null,
    val appId: String? = null,
    val appName: String? = null,
    val occurrences: Int = 1
)

data class AgentChat(
    val id: String,
    val workspaceId: String,
    val title: String,
    val createdAt: String = ""
)

data class AgentUIContext(
    val view: String = "feed",
    val projectId: String? = null,
    val issueId: String? = null
)

data class AgentToolCall(
    val id: String,
    val name: String,
    val label: String,
    val detail: String = "",
    val isDeletion: Boolean = false
)

data class AgentToolResult(
    val toolCallId: String = "",
    val name: String,
    val ok: Boolean,
    val message: String,
    val issueId: String? = null,
    val issueCode: String? = null,
    val restorable: Boolean = false,
    val trashIds: List<String> = emptyList()
)

data class AgentReadTrace(
    val name: String,
    val label: String,
    val ok: Boolean,
    val error: String = ""
)

data class AgentRejectedAction(
    val name: String,
    val description: String,
    val reason: String
)

data class AIAction(
    val id: String,
    val chatId: String? = null,
    val prompt: String,
    val status: String, // preview, confirmed, cancelled, error
    val action: String, // answer, multi_tool, create_issue, update_issue, etc.
    val summary: String = "",
    val message: String = "",
    val resultIssueId: String? = null,
    val toolCalls: List<AgentToolCall> = emptyList(),
    val results: List<AgentToolResult> = emptyList(),
    val readTrace: List<AgentReadTrace> = emptyList(),
    val rejected: List<AgentRejectedAction> = emptyList(),
    val clarificationOptions: List<String> = emptyList(),
    val restorations: List<AgentToolResult> = emptyList(),
    val autoNote: String = "",
    val error: String = "",
    val attachedImagesCount: Int = 0,
    val userRating: Int = 0, // 1 = up, -1 = down, 0 = none
    val createdAt: String = ""
) {
    val hasDeletionTool: Boolean
        get() = toolCalls.any { it.isDeletion }

    val hasRestorableDeletions: Boolean
        get() = results.any { it.restorable || it.trashIds.isNotEmpty() }
}
