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

data class KinetyNotification(
    val id: String,
    val type: String,
    val title: String,
    val detail: String,
    val issueId: String? = null,
    val workspaceId: String? = null,
    val read: Boolean = false,
    val archived: Boolean = false,
    val createdAt: String = ""
)

data class AgentChat(
    val id: String,
    val workspaceId: String,
    val title: String,
    val createdAt: String = ""
)

data class AIAction(
    val id: String,
    val chatId: String? = null,
    val prompt: String,
    val status: String, // preview, confirmed, cancelled, error
    val action: String, // answer, create_issue, update_issue, etc.
    val summary: String = "",
    val message: String = "",
    val resultIssueId: String? = null,
    val createdAt: String = ""
)
