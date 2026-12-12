package com.apps.kinety_mobile.platform.db

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.execSQL
import kotlinx.atomicfu.locks.ReentrantLock
import kotlinx.atomicfu.locks.reentrantLock
import kotlinx.atomicfu.locks.withLock

/**
 * Subconjunto de la API de SQLite de Android (SQLiteOpenHelper, SQLiteDatabase, Cursor,
 * ContentValues) sobre `androidx.sqlite`, que funciona en Android e iOS.
 *
 * En Android se abre con el driver del sistema sobre el mismo archivo `kinety_mobile.db`,
 * así que quien actualiza la app conserva su caché local.
 */
class ContentValues {
    internal val values: LinkedHashMap<String, Any?> = LinkedHashMap()

    fun put(key: String, value: String?) { values[key] = value }
    fun put(key: String, value: Int?) { values[key] = value?.toLong() }
    fun put(key: String, value: Long?) { values[key] = value }
    fun put(key: String, value: Boolean?) { values[key] = value?.let { if (it) 1L else 0L } }
    fun put(key: String, value: Double?) { values[key] = value }
    fun put(key: String, value: Float?) { values[key] = value?.toDouble() }
    fun put(key: String, value: ByteArray?) { values[key] = value }
    fun putNull(key: String) { values[key] = null }
    fun size(): Int = values.size
    fun remove(key: String) { values.remove(key) }
    fun containsKey(key: String): Boolean = values.containsKey(key)
    fun get(key: String): Any? = values[key]
    fun getAsString(key: String): String? = values[key]?.toString()
}

/** Cursor ya leído en memoria: las consultas de la app devuelven pocas filas. */
class Cursor internal constructor(
    private val columns: List<String>,
    private val rows: List<Array<Any?>>
) : AutoCloseable {
    private var position = -1

    val count: Int get() = rows.size
    val columnCount: Int get() = columns.size

    fun moveToFirst(): Boolean {
        position = 0
        return rows.isNotEmpty()
    }

    fun moveToNext(): Boolean {
        if (position < rows.size) position++
        return position < rows.size
    }

    fun moveToPosition(index: Int): Boolean {
        position = index
        return index in rows.indices
    }

    fun getColumnIndex(name: String): Int = columns.indexOfFirst { it.equals(name, ignoreCase = true) }

    fun getColumnIndexOrThrow(name: String): Int {
        val index = getColumnIndex(name)
        require(index >= 0) { "column '$name' does not exist" }
        return index
    }

    fun getColumnName(index: Int): String = columns[index]

    private fun value(index: Int): Any? {
        check(position in rows.indices) { "Cursor fuera de rango" }
        return rows[position][index]
    }

    fun isNull(index: Int): Boolean = value(index) == null

    fun getString(index: Int): String? = when (val v = value(index)) {
        null -> null
        is ByteArray -> v.decodeToString()
        else -> v.toString()
    }

    fun getLong(index: Int): Long = when (val v = value(index)) {
        null -> 0L
        is Long -> v
        is Double -> v.toLong()
        is String -> v.toLongOrNull() ?: v.toDoubleOrNull()?.toLong() ?: 0L
        else -> 0L
    }

    fun getInt(index: Int): Int = getLong(index).toInt()

    fun getDouble(index: Int): Double = when (val v = value(index)) {
        null -> 0.0
        is Long -> v.toDouble()
        is Double -> v
        is String -> v.toDoubleOrNull() ?: 0.0
        else -> 0.0
    }

    fun getBlob(index: Int): ByteArray? = value(index) as? ByteArray

    override fun close() = Unit
}

class SQLiteDatabase internal constructor(private val connection: SQLiteConnection) {
    companion object {
        const val CONFLICT_NONE = 0
        const val CONFLICT_ROLLBACK = 1
        const val CONFLICT_ABORT = 2
        const val CONFLICT_FAIL = 3
        const val CONFLICT_IGNORE = 4
        const val CONFLICT_REPLACE = 5

        private val CONFLICT_SQL = arrayOf("", " OR ROLLBACK", " OR ABORT", " OR FAIL", " OR IGNORE", " OR REPLACE")

        private const val DATA_INTEGER = 1
        private const val DATA_FLOAT = 2
        private const val DATA_BLOB = 4
        private const val DATA_NULL = 5
    }

    /** Una sola conexión: el candado serializa hilos y deja anidar transacciones en el mismo hilo. */
    internal val lock: ReentrantLock = reentrantLock()
    private var transactionDepth = 0
    private var transactionFailed = false
    private var currentLevelSuccessful = BooleanArray(16)

    private fun bind(statement: SQLiteStatement, args: Array<out Any?>?) {
        args?.forEachIndexed { i, arg ->
            val index = i + 1
            when (arg) {
                null -> statement.bindNull(index)
                is String -> statement.bindText(index, arg)
                is Long -> statement.bindLong(index, arg)
                is Int -> statement.bindLong(index, arg.toLong())
                is Short -> statement.bindLong(index, arg.toLong())
                is Byte -> statement.bindLong(index, arg.toLong())
                is Boolean -> statement.bindLong(index, if (arg) 1L else 0L)
                is Double -> statement.bindDouble(index, arg)
                is Float -> statement.bindDouble(index, arg.toDouble())
                is ByteArray -> statement.bindBlob(index, arg)
                else -> statement.bindText(index, arg.toString())
            }
        }
    }

    private fun <T> withStatement(sql: String, args: Array<out Any?>?, block: (SQLiteStatement) -> T): T =
        lock.withLock {
            val statement = connection.prepare(sql)
            try {
                bind(statement, args)
                block(statement)
            } finally {
                statement.close()
            }
        }

    private fun lastChanges(): Int = withStatement("SELECT changes()", null) { st ->
        if (st.step()) st.getLong(0).toInt() else 0
    }

    private fun lastInsertRowId(): Long = withStatement("SELECT last_insert_rowid()", null) { st ->
        if (st.step()) st.getLong(0) else -1L
    }

    fun execSQL(sql: String) {
        lock.withLock { connection.execSQL(sql) }
    }

    fun execSQL(sql: String, bindArgs: Array<out Any?>) {
        withStatement(sql, bindArgs) { st -> while (st.step()) Unit }
    }

    fun rawQuery(sql: String, selectionArgs: Array<out String?>?): Cursor =
        withStatement(sql, selectionArgs) { st ->
            val columnCount = st.getColumnCount()
            val columns = (0 until columnCount).map { st.getColumnName(it) }
            val rows = mutableListOf<Array<Any?>>()
            while (st.step()) {
                rows += Array(columnCount) { col ->
                    when (st.getColumnType(col)) {
                        DATA_NULL -> null
                        DATA_INTEGER -> st.getLong(col)
                        DATA_FLOAT -> st.getDouble(col)
                        DATA_BLOB -> st.getBlob(col)
                        else -> st.getText(col)
                    }
                }
            }
            Cursor(columns, rows)
        }

    fun insert(table: String, nullColumnHack: String?, values: ContentValues): Long =
        insertWithOnConflict(table, nullColumnHack, values, CONFLICT_NONE)

    /** Como en Android, un error de inserción devuelve -1 en lugar de lanzar. */
    fun insertWithOnConflict(table: String, nullColumnHack: String?, values: ContentValues, conflictAlgorithm: Int): Long =
        lock.withLock {
            try {
                val keys = values.values.keys.toList()
                val sql = if (keys.isEmpty()) {
                    "INSERT${CONFLICT_SQL[conflictAlgorithm]} INTO $table (${nullColumnHack ?: "rowid"}) VALUES (NULL)"
                } else {
                    "INSERT${CONFLICT_SQL[conflictAlgorithm]} INTO $table (${keys.joinToString(",")}) VALUES (${keys.joinToString(",") { "?" }})"
                }
                withStatement(sql, values.values.values.toTypedArray()) { st -> st.step() }
                lastInsertRowId()
            } catch (e: Exception) {
                -1L
            }
        }

    fun update(table: String, values: ContentValues, whereClause: String?, whereArgs: Array<out String?>?): Int =
        updateWithOnConflict(table, values, whereClause, whereArgs, CONFLICT_NONE)

    fun updateWithOnConflict(
        table: String,
        values: ContentValues,
        whereClause: String?,
        whereArgs: Array<out String?>?,
        conflictAlgorithm: Int
    ): Int = lock.withLock {
        require(values.size() > 0) { "Empty values" }
        val set = values.values.keys.joinToString(",") { "$it=?" }
        val where = if (whereClause.isNullOrEmpty()) "" else " WHERE $whereClause"
        val args = values.values.values.toList() + (whereArgs?.toList() ?: emptyList())
        withStatement("UPDATE${CONFLICT_SQL[conflictAlgorithm]} $table SET $set$where", args.toTypedArray()) { st -> st.step() }
        lastChanges()
    }

    fun delete(table: String, whereClause: String?, whereArgs: Array<out String?>?): Int = lock.withLock {
        val where = if (whereClause.isNullOrEmpty()) "" else " WHERE $whereClause"
        withStatement("DELETE FROM $table$where", whereArgs) { st -> st.step() }
        lastChanges()
    }

    fun beginTransaction() {
        lock.lock()
        if (transactionDepth == 0) {
            connection.execSQL("BEGIN IMMEDIATE TRANSACTION")
            transactionFailed = false
        }
        if (transactionDepth >= currentLevelSuccessful.size) {
            currentLevelSuccessful = currentLevelSuccessful.copyOf(currentLevelSuccessful.size * 2)
        }
        currentLevelSuccessful[transactionDepth] = false
        transactionDepth++
    }

    fun setTransactionSuccessful() {
        check(transactionDepth > 0) { "No hay transacción abierta" }
        currentLevelSuccessful[transactionDepth - 1] = true
    }

    fun endTransaction() {
        check(transactionDepth > 0) { "No hay transacción abierta" }
        try {
            transactionDepth--
            if (!currentLevelSuccessful[transactionDepth]) transactionFailed = true
            if (transactionDepth == 0) {
                if (transactionFailed) {
                    connection.execSQL("ROLLBACK TRANSACTION")
                } else {
                    connection.execSQL("END TRANSACTION")
                }
            }
        } finally {
            lock.unlock()
        }
    }

    fun inTransaction(): Boolean = transactionDepth > 0

    internal fun close() = lock.withLock { connection.close() }
}

/**
 * Equivalente a `SQLiteOpenHelper`: abre la base al primer uso y aplica [onCreate] u
 * [onUpgrade] según `PRAGMA user_version`, igual que Android.
 */
abstract class SQLiteOpenHelper(
    private val driver: SQLiteDriver,
    private val path: String,
    private val version: Int
) {
    private val openLock = reentrantLock()
    private var database: SQLiteDatabase? = null

    abstract fun onCreate(db: SQLiteDatabase)
    abstract fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int)
    open fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw IllegalStateException("No se puede bajar la base de $oldVersion a $newVersion")
    }

    val writableDatabase: SQLiteDatabase get() = open()
    val readableDatabase: SQLiteDatabase get() = open()

    private fun open(): SQLiteDatabase = openLock.withLock {
        database?.let { return@withLock it }
        val db = SQLiteDatabase(driver.open(path))
        val current = db.rawQuery("PRAGMA user_version", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        if (current != version) {
            db.beginTransaction()
            try {
                when {
                    current == 0 -> onCreate(db)
                    current < version -> onUpgrade(db, current, version)
                    else -> onDowngrade(db, current, version)
                }
                db.execSQL("PRAGMA user_version = $version")
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        database = db
        db
    }

    fun close() = openLock.withLock {
        database?.close()
        database = null
    }
}
