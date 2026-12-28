package com.apps.kinety_mobile.data.local

import com.apps.kinety_mobile.platform.nowMillis
import androidx.sqlite.SQLiteDriver
import com.apps.kinety_mobile.platform.Sha256
import com.apps.kinety_mobile.platform.db.ContentValues
import com.apps.kinety_mobile.platform.db.Cursor
import com.apps.kinety_mobile.platform.db.SQLiteDatabase
import com.apps.kinety_mobile.platform.db.SQLiteOpenHelper
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueType
import com.apps.kinety_mobile.data.model.KinetyNotification
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ProjectModule
import com.apps.kinety_mobile.data.model.User

data class PendingSyncOp(
    val id: Long,
    val opType: String,
    val entityId: String,
    val payloadJson: String,
    val createdAt: Long,
    val retries: Int
)

class KinetyDatabaseHelper(driver: SQLiteDriver, path: String) : SQLiteOpenHelper(driver, path, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "kinety_mobile.db"
        const val DATABASE_VERSION = 4

        private const val TABLE_USERS = "users"
        private const val TABLE_PROJECTS = "projects"
        private const val TABLE_MODULES = "modules"
        private const val TABLE_ISSUES = "issues"
        private const val TABLE_NOTIFICATIONS = "notifications"
        private const val TABLE_PENDING_OPS = "pending_ops"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_USERS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                email TEXT NOT NULL UNIQUE,
                password_hash TEXT NOT NULL,
                initials TEXT,
                color TEXT,
                created_at INTEGER
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_PROJECTS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                key TEXT NOT NULL,
                description TEXT,
                color TEXT,
                icon TEXT,
                created_at INTEGER
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_MODULES (
                id TEXT PRIMARY KEY,
                project_id TEXT NOT NULL,
                name TEXT NOT NULL,
                description TEXT,
                color TEXT,
                sort_order INTEGER,
                FOREIGN KEY (project_id) REFERENCES $TABLE_PROJECTS(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_ISSUES (
                id TEXT PRIMARY KEY,
                project_id TEXT NOT NULL,
                module_id TEXT,
                code TEXT NOT NULL,
                title TEXT NOT NULL,
                description TEXT,
                status TEXT NOT NULL,
                priority TEXT NOT NULL,
                type TEXT NOT NULL,
                assignee_id TEXT,
                assignee_name TEXT,
                creator_name TEXT,
                ai_generated INTEGER DEFAULT 0,
                due_date TEXT,
                reviewed INTEGER DEFAULT 0,
                review_notes TEXT,
                goal_id TEXT,
                goal_name TEXT,
                parent_id TEXT,
                parent_code TEXT,
                subtasks_total INTEGER DEFAULT 0,
                subtasks_done INTEGER DEFAULT 0,
                comments_count INTEGER DEFAULT 0,
                created_at INTEGER,
                updated_at INTEGER,
                FOREIGN KEY (project_id) REFERENCES $TABLE_PROJECTS(id) ON DELETE CASCADE,
                FOREIGN KEY (module_id) REFERENCES $TABLE_MODULES(id) ON DELETE SET NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_NOTIFICATIONS (
                id TEXT PRIMARY KEY,
                type TEXT NOT NULL,
                title TEXT NOT NULL,
                detail TEXT,
                issue_id TEXT,
                workspace_id TEXT,
                read INTEGER DEFAULT 0,
                archived INTEGER DEFAULT 0,
                created_at TEXT,
                ticket_id TEXT,
                app_id TEXT
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_PENDING_OPS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                op_type TEXT NOT NULL,
                entity_id TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                retries INTEGER DEFAULT 0
            )
            """.trimIndent()
        )

        populateSeedData(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion == 3) {
            // v4 solo añade a la caché de notificaciones el ticket y la app; no se pierde nada más.
            db.execSQL("ALTER TABLE $TABLE_NOTIFICATIONS ADD COLUMN ticket_id TEXT")
            db.execSQL("ALTER TABLE $TABLE_NOTIFICATIONS ADD COLUMN app_id TEXT")
            return
        }
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PENDING_OPS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NOTIFICATIONS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_ISSUES")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_MODULES")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PROJECTS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
        onCreate(db)
    }

    private fun hashPassword(password: String): String {
        return Sha256.hex(password)
    }

    private fun populateSeedData(db: SQLiteDatabase) {
        // Default User: Kevin Alonso
        val userValues = ContentValues().apply {
            put("id", "usr-kevin")
            put("name", "Kevin Alonso")
            put("email", "kevin@kinety.io")
            put("password_hash", hashPassword("123456"))
            put("initials", "KA")
            put("color", "#A33C59")
            put("created_at", nowMillis())
        }
        db.insert(TABLE_USERS, null, userValues)

        // Seed Projects
        SeedData.sampleProjects.forEach { proj ->
            val cv = ContentValues().apply {
                put("id", proj.id)
                put("name", proj.name)
                put("key", proj.key)
                put("description", proj.description)
                put("color", proj.color)
                put("icon", proj.icon)
                put("created_at", proj.createdAt)
            }
            db.insert(TABLE_PROJECTS, null, cv)
        }

        // Seed Modules
        SeedData.sampleModules.forEach { mod ->
            val cv = ContentValues().apply {
                put("id", mod.id)
                put("project_id", mod.projectId)
                put("name", mod.name)
                put("description", mod.description)
                put("color", mod.color)
                put("sort_order", mod.sortOrder)
            }
            db.insert(TABLE_MODULES, null, cv)
        }

        // Seed Issues
        SeedData.sampleIssues.forEach { iss ->
            val cv = ContentValues().apply {
                put("id", iss.id)
                put("project_id", iss.projectId)
                put("module_id", iss.moduleId)
                put("code", iss.code)
                put("title", iss.title)
                put("description", iss.description)
                put("status", iss.status.rawValue)
                put("priority", iss.priority.rawValue)
                put("type", iss.type.rawValue)
                put("assignee_name", iss.assigneeName)
                put("created_at", iss.createdAt)
                put("updated_at", iss.updatedAt)
            }
            db.insert(TABLE_ISSUES, null, cv)
        }
    }

    fun replaceProjectsForWorkspace(projects: List<Project>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val validIds = projects.map { it.id }.toSet()
            // Remove projects (and cascade their modules/issues) that are not in the active workspace
            val existingProjects = getProjects()
            existingProjects.forEach { existing ->
                if (existing.id !in validIds) {
                    db.delete(TABLE_ISSUES, "project_id = ?", arrayOf(existing.id))
                    db.delete(TABLE_MODULES, "project_id = ?", arrayOf(existing.id))
                    db.delete(TABLE_PROJECTS, "id = ?", arrayOf(existing.id))
                }
            }
            projects.forEach { proj ->
                val cv = ContentValues().apply {
                    put("id", proj.id)
                    put("name", proj.name)
                    put("key", proj.key.uppercase())
                    put("description", proj.description)
                    put("color", proj.color)
                    put("icon", proj.icon)
                    put("created_at", proj.createdAt)
                }
                db.insertWithOnConflict(TABLE_PROJECTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun issueToContentValues(iss: Issue, resolvedCode: String = iss.code): ContentValues {
        return ContentValues().apply {
            put("id", iss.id)
            put("project_id", iss.projectId)
            put("module_id", iss.moduleId)
            put("code", resolvedCode)
            put("title", iss.title)
            put("description", iss.description)
            put("status", iss.status.rawValue)
            put("priority", iss.priority.rawValue)
            put("type", iss.type.rawValue)
            put("assignee_id", iss.assigneeId)
            put("assignee_name", iss.assigneeName)
            put("creator_name", iss.creatorName)
            put("ai_generated", if (iss.aiGenerated) 1 else 0)
            put("due_date", iss.dueDate)
            put("reviewed", if (iss.reviewed) 1 else 0)
            put("review_notes", iss.reviewNotes)
            put("goal_id", iss.goalId)
            put("goal_name", iss.goalName ?: iss.goal?.name)
            put("parent_id", iss.parentId)
            put("parent_code", iss.parentCode)
            put("subtasks_total", iss.subtasksTotal)
            put("subtasks_done", iss.subtasksDone)
            put("comments_count", iss.commentsCount)
            put("created_at", iss.createdAt)
            put("updated_at", iss.updatedAt)
        }
    }

    fun deleteLocalOrphanIssues() {
        writableDatabase.execSQL(
            """
            DELETE FROM $TABLE_ISSUES
            WHERE id LIKE 'iss-%'
              AND id NOT IN (SELECT entity_id FROM $TABLE_PENDING_OPS WHERE op_type = 'CREATE_ISSUE')
            """.trimIndent()
        )
    }

    fun replaceIssueId(oldId: String, newIssue: Issue) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_ISSUES, "id = ?", arrayOf(oldId))
            db.insertWithOnConflict(TABLE_ISSUES, null, issueToContentValues(newIssue), SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ==========================================
    // OFFLINE OUTBOX (PENDING SYNC OPS)
    // ==========================================
    fun enqueuePendingOp(opType: String, entityId: String, payloadJson: String): Long {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("op_type", opType)
            put("entity_id", entityId)
            put("payload_json", payloadJson)
            put("created_at", nowMillis())
            put("retries", 0)
        }
        return db.insert(TABLE_PENDING_OPS, null, cv)
    }

    fun getPendingOps(): List<PendingSyncOp> {
        val list = mutableListOf<PendingSyncOp>()
        val cursor = readableDatabase.rawQuery(
            "SELECT id, op_type, entity_id, payload_json, created_at, retries FROM $TABLE_PENDING_OPS ORDER BY id ASC",
            null
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    PendingSyncOp(
                        id = it.getLong(0),
                        opType = it.getString(1).orEmpty(),
                        entityId = it.getString(2).orEmpty(),
                        payloadJson = it.getString(3).orEmpty(),
                        createdAt = it.getLong(4),
                        retries = it.getInt(5)
                    )
                )
            }
        }
        return list
    }

    fun getPendingOpsCount(): Int {
        val cursor = readableDatabase.rawQuery("SELECT COUNT(id) FROM $TABLE_PENDING_OPS", null)
        return cursor.use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    fun deletePendingOp(id: Long) {
        writableDatabase.delete(TABLE_PENDING_OPS, "id = ?", arrayOf(id.toString()))
    }

    fun incrementPendingOpRetries(id: Long) {
        writableDatabase.execSQL(
            "UPDATE $TABLE_PENDING_OPS SET retries = retries + 1 WHERE id = ?",
            arrayOf(id.toString())
        )
    }

    fun clearPendingOps() {
        writableDatabase.delete(TABLE_PENDING_OPS, null, null)
    }

    // ==========================================
    // NOTIFICATIONS LOCAL CACHE
    // ==========================================
    fun replaceNotifications(list: List<KinetyNotification>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_NOTIFICATIONS, null, null)
            list.forEach { n ->
                val cv = ContentValues().apply {
                    put("id", n.id)
                    put("type", n.type)
                    put("title", n.title)
                    put("detail", n.detail)
                    put("issue_id", n.issueId)
                    put("workspace_id", n.workspaceId)
                    put("read", if (n.read) 1 else 0)
                    put("archived", if (n.archived) 1 else 0)
                    put("created_at", n.createdAt)
                    put("ticket_id", n.ticketId)
                    put("app_id", n.appId)
                }
                db.insertWithOnConflict(TABLE_NOTIFICATIONS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getNotifications(): List<KinetyNotification> {
        val list = mutableListOf<KinetyNotification>()
        val cursor = readableDatabase.rawQuery(
            "SELECT id, type, title, detail, issue_id, workspace_id, read, archived, created_at, ticket_id, app_id FROM $TABLE_NOTIFICATIONS ORDER BY created_at DESC",
            null
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    KinetyNotification(
                        id = it.getString(0).orEmpty(),
                        type = it.getString(1).orEmpty(),
                        title = it.getString(2).orEmpty(),
                        detail = it.getString(3) ?: "",
                        issueId = it.getString(4),
                        workspaceId = it.getString(5),
                        read = it.getInt(6) == 1,
                        archived = it.getInt(7) == 1,
                        createdAt = it.getString(8) ?: "",
                        ticketId = it.getString(9),
                        appId = it.getString(10)
                    )
                )
            }
        }
        return list
    }

    fun clearNotifications() {
        writableDatabase.delete(TABLE_NOTIFICATIONS, null, null)
    }

    fun replaceIssuesForProject(projectId: String, issues: List<Issue>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(
                TABLE_ISSUES,
                "project_id = ? AND id NOT IN (SELECT entity_id FROM $TABLE_PENDING_OPS WHERE op_type = 'CREATE_ISSUE')",
                arrayOf(projectId)
            )
            issues.forEach { iss ->
                db.insertWithOnConflict(TABLE_ISSUES, null, issueToContentValues(iss), SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertIssues(issues: List<Issue>) {
        if (issues.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            issues.forEach { iss ->
                db.insertWithOnConflict(TABLE_ISSUES, null, issueToContentValues(iss), SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearWorkspaceData() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_ISSUES, null, null)
            db.delete(TABLE_MODULES, null, null)
            db.delete(TABLE_PROJECTS, null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun replaceWorkspaceCache(
        projects: List<Project>,
        modules: List<ProjectModule>,
        issues: List<Issue>
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_ISSUES, null, null)
            db.delete(TABLE_MODULES, null, null)
            db.delete(TABLE_PROJECTS, null, null)

            projects.forEach { proj ->
                val cv = ContentValues().apply {
                    put("id", proj.id)
                    put("name", proj.name)
                    put("key", proj.key.uppercase())
                    put("description", proj.description)
                    put("color", proj.color)
                    put("icon", proj.icon)
                    put("created_at", proj.createdAt)
                }
                db.insertWithOnConflict(TABLE_PROJECTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            modules.forEach { mod ->
                val cv = ContentValues().apply {
                    put("id", mod.id)
                    put("project_id", mod.projectId)
                    put("name", mod.name)
                    put("description", mod.description)
                    put("color", mod.color)
                    put("sort_order", mod.sortOrder)
                }
                db.insertWithOnConflict(TABLE_MODULES, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            issues.forEach { iss ->
                val cv = ContentValues().apply {
                    put("id", iss.id)
                    put("project_id", iss.projectId)
                    put("module_id", iss.moduleId)
                    put("code", iss.code)
                    put("title", iss.title)
                    put("description", iss.description)
                    put("status", iss.status.rawValue)
                    put("priority", iss.priority.rawValue)
                    put("type", iss.type.rawValue)
                    put("assignee_name", iss.assigneeName)
                    put("created_at", iss.createdAt)
                    put("updated_at", iss.updatedAt)
                }
                db.insertWithOnConflict(TABLE_ISSUES, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun resetToSeedData() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_ISSUES, null, null)
            db.delete(TABLE_MODULES, null, null)
            db.delete(TABLE_PROJECTS, null, null)
            db.delete(TABLE_USERS, null, null)
            populateSeedData(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ==========================================
    // USER AUTHENTICATION
    // ==========================================
    fun registerUser(name: String, email: String, password: String):Result<User> {
        val db = writableDatabase
        val existing = db.rawQuery("SELECT id FROM $TABLE_USERS WHERE email = ?", arrayOf(email.trim().lowercase()))
        if (existing.count > 0) {
            existing.close()
            return Result.failure(Exception("El correo ya se encuentra registrado"))
        }
        existing.close()

        val id = "usr-" + nowMillis()
        val initials = name.split(" ")
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercase() }
            .joinToString("")
            .ifEmpty { "K" }

        val values = ContentValues().apply {
            put("id", id)
            put("name", name.trim())
            put("email", email.trim().lowercase())
            put("password_hash", hashPassword(password))
            put("initials", initials)
            put("color", "#A33C59")
            put("created_at", nowMillis())
        }

        val rowId = db.insert(TABLE_USERS, null, values)
        return if (rowId != -1L) {
            Result.success(User(id = id, name = name, email = email, initials = initials))
        } else {
            Result.failure(Exception("Error al registrar el usuario en base de datos local"))
        }
    }

    fun loginUser(email: String, password: String): User? {
        val db = readableDatabase
        val hash = hashPassword(password)
        val cursor = db.rawQuery(
            "SELECT id, name, email, initials, color FROM $TABLE_USERS WHERE email = ? AND password_hash = ?",
            arrayOf(email.trim().lowercase(), hash)
        )
        return cursor.use {
            if (it.moveToFirst()) {
                User(
                    id = it.getString(0).orEmpty(),
                    name = it.getString(1).orEmpty(),
                    email = it.getString(2).orEmpty(),
                    initials = it.getString(3) ?: "",
                    color = it.getString(4) ?: "#A33C59"
                )
            } else null
        }
    }

    fun getUserById(id: String): User? {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT id, name, email, initials, color FROM $TABLE_USERS WHERE id = ?", arrayOf(id))
        return cursor.use {
            if (it.moveToFirst()) {
                User(
                    id = it.getString(0).orEmpty(),
                    name = it.getString(1).orEmpty(),
                    email = it.getString(2).orEmpty(),
                    initials = it.getString(3) ?: "",
                    color = it.getString(4) ?: "#A33C59"
                )
            } else null
        }
    }

    // ==========================================
    // PROJECTS CRUD
    // ==========================================
    fun getProjects(): List<Project> {
        val list = mutableListOf<Project>()
        val db = readableDatabase
        val query = """
            SELECT p.id, p.name, p.key, p.description, p.color, p.icon, p.created_at,
                   COUNT(i.id) as total_issues,
                   SUM(CASE WHEN i.status = 'done' THEN 1 ELSE 0 END) as done_issues
            FROM $TABLE_PROJECTS p
            LEFT JOIN $TABLE_ISSUES i ON p.id = i.project_id
            GROUP BY p.id
            ORDER BY p.name ASC
        """.trimIndent()

        val cursor = db.rawQuery(query, null)
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    Project(
                        id = it.getString(0).orEmpty(),
                        name = it.getString(1).orEmpty(),
                        key = it.getString(2).orEmpty(),
                        description = it.getString(3) ?: "",
                        color = it.getString(4) ?: "#A33C59",
                        icon = it.getString(5) ?: "folder",
                        createdAt = it.getLong(6),
                        issueCount = it.getInt(7),
                        doneCount = it.getInt(8)
                    )
                )
            }
        }
        return list
    }

    fun getProjectById(id: String): Project? {
        val db = readableDatabase
        val cursor = db.rawQuery(
            """
            SELECT p.id, p.name, p.key, p.description, p.color, p.icon, p.created_at,
                   COUNT(i.id) as total_issues,
                   SUM(CASE WHEN i.status = 'done' THEN 1 ELSE 0 END) as done_issues
            FROM $TABLE_PROJECTS p
            LEFT JOIN $TABLE_ISSUES i ON p.id = i.project_id
            WHERE p.id = ?
            GROUP BY p.id
            """.trimIndent(),
            arrayOf(id)
        )
        return cursor.use {
            if (it.moveToFirst()) {
                Project(
                    id = it.getString(0).orEmpty(),
                    name = it.getString(1).orEmpty(),
                    key = it.getString(2).orEmpty(),
                    description = it.getString(3) ?: "",
                    color = it.getString(4) ?: "#A33C59",
                    icon = it.getString(5) ?: "folder",
                    createdAt = it.getLong(6),
                    issueCount = it.getInt(7),
                    doneCount = it.getInt(8)
                )
            } else null
        }
    }

    fun insertProject(project: Project): Boolean {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("id", project.id)
            put("name", project.name)
            put("key", project.key.uppercase())
            put("description", project.description)
            put("color", project.color)
            put("icon", project.icon)
            put("created_at", project.createdAt)
        }
        return db.insert(TABLE_PROJECTS, null, values) != -1L
    }

    fun updateProject(project: Project): Boolean {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("name", project.name)
            put("key", project.key.uppercase())
            put("description", project.description)
            put("color", project.color)
            put("icon", project.icon)
        }
        return db.update(TABLE_PROJECTS, values, "id = ?", arrayOf(project.id)) > 0
    }

    fun deleteProject(id: String): Boolean {
        val db = writableDatabase
        db.delete(TABLE_ISSUES, "project_id = ?", arrayOf(id))
        db.delete(TABLE_MODULES, "project_id = ?", arrayOf(id))
        return db.delete(TABLE_PROJECTS, "id = ?", arrayOf(id)) > 0
    }

    // ==========================================
    // MODULES CRUD
    // ==========================================
    fun getModulesByProject(projectId: String): List<ProjectModule> {
        val list = mutableListOf<ProjectModule>()
        val db = readableDatabase
        val cursor = db.rawQuery(
            """
            SELECT m.id, m.project_id, m.name, m.description, m.color, m.sort_order,
                   COUNT(i.id) as issue_count
            FROM $TABLE_MODULES m
            LEFT JOIN $TABLE_ISSUES i ON m.id = i.module_id
            WHERE m.project_id = ?
            GROUP BY m.id
            ORDER BY m.sort_order ASC, m.name ASC
            """.trimIndent(),
            arrayOf(projectId)
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    ProjectModule(
                        id = it.getString(0).orEmpty(),
                        projectId = it.getString(1).orEmpty(),
                        name = it.getString(2).orEmpty(),
                        description = it.getString(3) ?: "",
                        color = it.getString(4) ?: "#6F2439",
                        sortOrder = it.getInt(5),
                        issueCount = it.getInt(6)
                    )
                )
            }
        }
        return list
    }

    fun getAllModules(): List<ProjectModule> {
        val list = mutableListOf<ProjectModule>()
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT id, project_id, name, description, color, sort_order FROM $TABLE_MODULES ORDER BY name ASC",
            null
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    ProjectModule(
                        id = it.getString(0).orEmpty(),
                        projectId = it.getString(1).orEmpty(),
                        name = it.getString(2).orEmpty(),
                        description = it.getString(3) ?: "",
                        color = it.getString(4) ?: "#6F2439",
                        sortOrder = it.getInt(5)
                    )
                )
            }
        }
        return list
    }

    fun getModuleById(id: String): ProjectModule? {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM $TABLE_MODULES WHERE id = ?", arrayOf(id))
        var mod: ProjectModule? = null
        cursor.use {
            if (it.moveToFirst()) {
                mod = ProjectModule(
                    id = it.getString(it.getColumnIndexOrThrow("id")).orEmpty(),
                    projectId = it.getString(it.getColumnIndexOrThrow("project_id")).orEmpty(),
                    name = it.getString(it.getColumnIndexOrThrow("name")).orEmpty(),
                    description = it.getString(it.getColumnIndexOrThrow("description")) ?: "",
                    color = it.getString(it.getColumnIndexOrThrow("color")) ?: "#A33C59",
                    sortOrder = it.getInt(it.getColumnIndexOrThrow("sort_order"))
                )
            }
        }
        return mod
    }

    fun replaceModulesForProject(projectId: String, modules: List<ProjectModule>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_MODULES, "project_id = ?", arrayOf(projectId))
            for (module in modules) {
                val values = ContentValues().apply {
                    put("id", module.id)
                    put("project_id", module.projectId.ifBlank { projectId })
                    put("name", module.name)
                    put("description", module.description)
                    put("color", module.color)
                    put("sort_order", module.sortOrder)
                }
                db.insertWithOnConflict(TABLE_MODULES, null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun insertModule(module: ProjectModule): Boolean {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("id", module.id)
            put("project_id", module.projectId)
            put("name", module.name)
            put("description", module.description)
            put("color", module.color)
            put("sort_order", module.sortOrder)
        }
        return db.insertWithOnConflict(TABLE_MODULES, null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L
    }

    fun updateModule(module: ProjectModule): Boolean {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("name", module.name)
            put("description", module.description)
            put("color", module.color)
            put("sort_order", module.sortOrder)
        }
        return db.update(TABLE_MODULES, values, "id = ?", arrayOf(module.id)) > 0
    }

    fun deleteModule(id: String): Boolean {
        val db = writableDatabase
        db.execSQL("UPDATE $TABLE_ISSUES SET module_id = NULL WHERE module_id = ?", arrayOf(id))
        return db.delete(TABLE_MODULES, "id = ?", arrayOf(id)) > 0
    }

    // ==========================================
    // ISSUES CRUD & FILTERING
    // ==========================================
    fun getIssues(
        statusFilter: String? = null,
        projectIdFilter: String? = null,
        searchQuery: String? = null
    ): List<Issue> {
        val list = mutableListOf<Issue>()
        val db = readableDatabase

        val whereClauses = mutableListOf<String>()
        val args = mutableListOf<String>()

        if (!statusFilter.isNullOrBlank() && statusFilter != "all") {
            whereClauses.add("i.status = ?")
            args.add(statusFilter)
        }
        if (!projectIdFilter.isNullOrBlank() && projectIdFilter != "all") {
            whereClauses.add("i.project_id = ?")
            args.add(projectIdFilter)
        }
        if (!searchQuery.isNullOrBlank()) {
            whereClauses.add("(i.title LIKE ? OR i.code LIKE ? OR i.description LIKE ?)")
            val param = "%${searchQuery.trim()}%"
            args.add(param)
            args.add(param)
            args.add(param)
        }

        val whereSql = if (whereClauses.isNotEmpty()) "WHERE " + whereClauses.joinToString(" AND ") else ""

        val query = """
            SELECT i.id, i.project_id, p.name as project_name, p.key as project_key,
                   i.module_id, m.name as module_name,
                   i.code, i.title, i.description, i.status, i.priority, i.type,
                   i.assignee_id, i.assignee_name, i.creator_name, i.ai_generated,
                   i.due_date, i.reviewed, i.review_notes, i.goal_id, i.goal_name,
                   i.parent_id, i.parent_code, i.subtasks_total, i.subtasks_done,
                   i.comments_count, i.created_at, i.updated_at
            FROM $TABLE_ISSUES i
            LEFT JOIN $TABLE_PROJECTS p ON i.project_id = p.id
            LEFT JOIN $TABLE_MODULES m ON i.module_id = m.id
            $whereSql
            ORDER BY 
                CASE i.priority
                    WHEN 'urgent' THEN 1
                    WHEN 'high' THEN 2
                    WHEN 'medium' THEN 3
                    WHEN 'low' THEN 4
                    ELSE 5
                END ASC,
                i.updated_at DESC
        """.trimIndent()

        val cursor = db.rawQuery(query, if (args.isEmpty()) null else args.toTypedArray())
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToIssue(it))
            }
        }
        return list
    }

    fun getIssueById(id: String): Issue? {
        val db = readableDatabase
        val query = """
            SELECT i.id, i.project_id, p.name as project_name, p.key as project_key,
                   i.module_id, m.name as module_name,
                   i.code, i.title, i.description, i.status, i.priority, i.type,
                   i.assignee_id, i.assignee_name, i.creator_name, i.ai_generated,
                   i.due_date, i.reviewed, i.review_notes, i.goal_id, i.goal_name,
                   i.parent_id, i.parent_code, i.subtasks_total, i.subtasks_done,
                   i.comments_count, i.created_at, i.updated_at
            FROM $TABLE_ISSUES i
            LEFT JOIN $TABLE_PROJECTS p ON i.project_id = p.id
            LEFT JOIN $TABLE_MODULES m ON i.module_id = m.id
            WHERE i.id = ?
        """.trimIndent()

        val cursor = db.rawQuery(query, arrayOf(id))
        return cursor.use {
            if (it.moveToFirst()) cursorToIssue(it) else null
        }
    }

    private fun cursorToIssue(cursor: Cursor): Issue {
        return Issue(
            id = cursor.getString(0).orEmpty(),
            projectId = cursor.getString(1).orEmpty(),
            projectName = cursor.getString(2) ?: "",
            projectKey = cursor.getString(3) ?: "",
            moduleId = cursor.getString(4),
            moduleName = cursor.getString(5),
            code = cursor.getString(6).orEmpty(),
            title = cursor.getString(7).orEmpty(),
            description = cursor.getString(8) ?: "",
            status = IssueStatus.fromRaw(cursor.getString(9)),
            priority = IssuePriority.fromRaw(cursor.getString(10)),
            type = IssueType.fromRaw(cursor.getString(11)),
            assigneeId = cursor.getString(12),
            assigneeName = cursor.getString(13),
            creatorName = cursor.getString(14),
            aiGenerated = cursor.getInt(15) == 1,
            dueDate = cursor.getString(16),
            reviewed = cursor.getInt(17) == 1,
            reviewNotes = cursor.getString(18) ?: "",
            goalId = cursor.getString(19),
            goalName = cursor.getString(20),
            parentId = cursor.getString(21),
            parentCode = cursor.getString(22),
            subtasksTotal = cursor.getInt(23),
            subtasksDone = cursor.getInt(24),
            commentsCount = cursor.getInt(25),
            createdAt = cursor.getLong(26),
            updatedAt = cursor.getLong(27)
        )
    }

    fun getNextIssueCode(projectId: String): String {
        val db = readableDatabase
        val proj = getProjectById(projectId)
        val prefix = proj?.key ?: "KIN"
        val cursor = db.rawQuery(
            "SELECT COUNT(id) FROM $TABLE_ISSUES WHERE project_id = ?",
            arrayOf(projectId)
        )
        val count = cursor.use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        return "$prefix-${count + 101}"
    }

    fun insertIssue(issue: Issue): Boolean {
        val db = writableDatabase
        val code = if (issue.code.isBlank()) getNextIssueCode(issue.projectId) else issue.code
        val values = issueToContentValues(issue.copy(updatedAt = nowMillis()), resolvedCode = code)
        return db.insertWithOnConflict(TABLE_ISSUES, null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L
    }

    fun updateIssue(issue: Issue): Boolean {
        val db = writableDatabase
        val values = issueToContentValues(issue.copy(updatedAt = nowMillis()))
        values.remove("id")
        values.remove("created_at")
        if (issue.code.isBlank()) values.remove("code")
        return db.update(TABLE_ISSUES, values, "id = ?", arrayOf(issue.id)) > 0
    }

    fun updateIssueStatus(issueId: String, newStatus: IssueStatus): Boolean {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("status", newStatus.rawValue)
            put("updated_at", nowMillis())
        }
        return db.update(TABLE_ISSUES, values, "id = ?", arrayOf(issueId)) > 0
    }

    fun deleteIssue(id: String): Boolean {
        val db = writableDatabase
        return db.delete(TABLE_ISSUES, "id = ?", arrayOf(id)) > 0
    }
}
