package com.apps.kinety_mobile.data.model

import com.apps.kinety_mobile.platform.nowMillis
import androidx.compose.ui.graphics.Color
import com.apps.kinety_mobile.ui.theme.PriorityHigh
import com.apps.kinety_mobile.ui.theme.PriorityLow
import com.apps.kinety_mobile.ui.theme.PriorityMedium
import com.apps.kinety_mobile.ui.theme.PriorityNone
import com.apps.kinety_mobile.ui.theme.PriorityUrgent
import com.apps.kinety_mobile.ui.theme.StatusBacklog
import com.apps.kinety_mobile.ui.theme.StatusCancelled
import com.apps.kinety_mobile.ui.theme.StatusDone
import com.apps.kinety_mobile.ui.theme.StatusInProgress
import com.apps.kinety_mobile.ui.theme.StatusTodo

enum class IssueStatus(val rawValue: String, val displayName: String, val color: Color) {
    BACKLOG("backlog", "Backlog", StatusBacklog),
    TODO("todo", "Por hacer", StatusTodo),
    IN_PROGRESS("in_progress", "En progreso", StatusInProgress),
    DONE("done", "Hecho", StatusDone),
    CANCELLED("cancelled", "Cancelado", StatusCancelled);

    companion object {
        fun fromRaw(raw: String?): IssueStatus {
            return entries.firstOrNull { it.rawValue.equals(raw, ignoreCase = true) } ?: TODO
        }
    }
}

enum class IssuePriority(val rawValue: String, val displayName: String, val color: Color) {
    URGENT("urgent", "Urgente", PriorityUrgent),
    HIGH("high", "Alta", PriorityHigh),
    MEDIUM("medium", "Media", PriorityMedium),
    LOW("low", "Baja", PriorityLow),
    NONE("none", "Ninguna", PriorityNone);

    companion object {
        fun fromRaw(raw: String?): IssuePriority {
            return entries.firstOrNull { it.rawValue.equals(raw, ignoreCase = true) } ?: MEDIUM
        }
    }
}

enum class IssueType(val rawValue: String, val displayName: String) {
    ISSUE("issue", "Bug / Issue"),
    FEATURE("feature", "Mejora / Feature");

    companion object {
        fun fromRaw(raw: String?): IssueType {
            return entries.firstOrNull { it.rawValue.equals(raw, ignoreCase = true) } ?: ISSUE
        }
    }
}

data class IssueGoal(
    val id: String,
    val projectId: String = "",
    val name: String,
    val description: String = "",
    val status: String = "in_progress",
    val color: String = "#A33C59",
    val targetDate: String? = null,
    val issuesCount: Int = 0,
    val doneCount: Int = 0,
    val progressPercent: Int = 0,
    val tags: List<String> = emptyList()
)

data class IssueLabel(
    val id: String,
    val projectId: String = "",
    val name: String,
    val color: String = "#A33C59"
)

data class IssueRef(
    val id: String,
    val code: String,
    val title: String,
    val status: IssueStatus = IssueStatus.TODO
)

data class IssueAttachment(
    val id: String,
    val issueId: String,
    val filename: String,
    val contentType: String,
    val sizeBytes: Long = 0L,
    val url: String = "",
    val createdAt: String = ""
)

data class IssueEvent(
    val id: String,
    val issueId: String = "",
    val actorName: String = "Sistema",
    val actorInitials: String = "K",
    val actorColor: String = "#A33C59",
    val text: String,
    val ai: Boolean = false,
    val createdAt: String = ""
)

data class IssueVersion(
    val id: String,
    val issueId: String,
    val title: String,
    val description: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class IssueReactionGroup(
    val emoji: String,
    val count: Int,
    val me: Boolean = false
)

data class IssueComment(
    val id: String,
    val issueId: String,
    val parentId: String? = null,
    val authorId: String = "",
    val authorName: String = "Usuario",
    val authorInitials: String = "U",
    val authorColor: String = "#A33C59",
    val body: String,
    val createdAt: String = "",
    val reactionGroups: List<IssueReactionGroup> = emptyList()
)

data class Issue(
    val id: String,
    val projectId: String,
    val projectName: String = "",
    val projectKey: String = "",
    val moduleId: String? = null,
    val moduleName: String? = null,
    val modules: List<ProjectModule> = emptyList(),
    val code: String, // e.g. "KIN-101"
    val title: String,
    val description: String = "",
    val status: IssueStatus = IssueStatus.TODO,
    val priority: IssuePriority = IssuePriority.MEDIUM,
    val type: IssueType = IssueType.ISSUE,
    val assigneeId: String? = null,
    val assigneeName: String? = null,
    val assigneeEmail: String? = null,
    val creatorName: String? = null,
    val aiGenerated: Boolean = false,
    val dueDate: String? = null, // YYYY-MM-DD
    val reviewed: Boolean = false,
    val reviewedAt: String? = null,
    val reviewNotes: String = "",
    val goalId: String? = null,
    val goalName: String? = null,
    val goal: IssueGoal? = null,
    val parentId: String? = null,
    val parentCode: String? = null,
    val subtasksTotal: Int = 0,
    val subtasksDone: Int = 0,
    val commentsCount: Int = 0,
    val labels: List<IssueLabel> = emptyList(),
    val blocks: List<IssueRef> = emptyList(),
    val blockedBy: List<IssueRef> = emptyList(),
    val attachments: List<IssueAttachment> = emptyList(),
    val activity: List<IssueEvent> = emptyList(),
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = nowMillis()
)
