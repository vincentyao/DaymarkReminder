package com.daymark.reminder.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.daymark.reminder.domain.ReminderTask
import com.daymark.reminder.domain.setCompletionAt
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** All reminder data is stored in a private SQLite database on this device. */
class ReminderDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION,
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE reminders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                due_date TEXT NOT NULL,
                due_time TEXT NOT NULL,
                completed_at TEXT
            )""".trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_reminders_due_date ON reminders(due_date)")
        db.execSQL("CREATE INDEX idx_reminders_category ON reminders(category)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is the first released schema. Future schema changes should use migrations.
    }

    @Synchronized
    fun allTasks(): List<ReminderTask> = readableDatabase.query(
        TABLE,
        COLUMNS,
        null,
        null,
        null,
        null,
        "due_date DESC, due_time ASC, id DESC",
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(cursor.toTask())
        }
    }

    @Synchronized
    fun findTask(id: Long): ReminderTask? = readableDatabase.query(
        TABLE,
        COLUMNS,
        "id = ?",
        arrayOf(id.toString()),
        null,
        null,
        null,
        "1",
    ).use { cursor -> if (cursor.moveToFirst()) cursor.toTask() else null }

    @Synchronized
    fun save(task: ReminderTask): ReminderTask {
        val values = task.toValues()
        return if (task.id == 0L) {
            task.copy(id = writableDatabase.insertOrThrow(TABLE, null, values))
        } else {
            writableDatabase.update(TABLE, values, "id = ?", arrayOf(task.id.toString()))
            task
        }
    }

    @Synchronized
    fun delete(id: Long) {
        writableDatabase.delete(TABLE, "id = ?", arrayOf(id.toString()))
    }

    @Synchronized
    fun setCompletion(id: Long, completed: Boolean, now: LocalDateTime): ReminderTask? {
        val current = findTask(id) ?: return null
        val updated = current.setCompletionAt(completed, now) ?: return null
        writableDatabase.update(
            TABLE,
            updated.toValues(),
            "id = ?",
            arrayOf(id.toString()),
        )
        return updated
    }

    @Synchronized
    fun exportJson(): String {
        val items = JSONArray()
        allTasks().forEach { task ->
            items.put(
                JSONObject().apply {
                    put("id", task.id)
                    put("title", task.title)
                    put("category", task.category)
                    put("dueDate", task.dueDate.toString())
                    put("dueTime", task.dueTime.toString())
                    put("completedAt", task.completedAt?.toString())
                },
            )
        }
        return JSONObject().put("format", "daymark-reminder-backup-v1").put("tasks", items).toString(2)
    }

    @Synchronized
    fun importJson(json: String): Int {
        val root = JSONObject(json)
        require(root.optString("format") == "daymark-reminder-backup-v1") { "不支持的备份文件格式" }
        val items = root.getJSONArray("tasks")
        val parsed = ArrayList<ReminderTask>(items.length())
        for (index in 0 until items.length()) {
            val item = items.getJSONObject(index)
            val title = item.getString("title").trim()
            val category = item.optString("category", "未分类").trim().ifEmpty { "未分类" }
            require(title.isNotEmpty()) { "备份中存在空白事项名称" }
            val dueDate = LocalDate.parse(item.getString("dueDate"))
            val completedAt = item.optString("completedAt")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let(LocalDateTime::parse)
            require(completedAt == null || completedAt.toLocalDate() == dueDate) {
                "备份中存在跨日期完成的事项：$title"
            }
            parsed += ReminderTask(
                id = item.optLong("id", 0L),
                title = title,
                category = category,
                dueDate = dueDate,
                dueTime = LocalTime.parse(item.getString("dueTime")),
                completedAt = completedAt,
            )
        }

        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE, null, null)
            parsed.forEach { task ->
                db.insertOrThrow(TABLE, null, task.toValues())
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return parsed.size
    }

    private fun ReminderTask.toValues() = ContentValues().apply {
        put("title", title.trim())
        put("category", category.trim().ifEmpty { "未分类" })
        put("due_date", dueDate.toString())
        put("due_time", dueTime.toString())
        if (completedAt == null) putNull("completed_at") else put("completed_at", completedAt.toString())
    }

    private fun android.database.Cursor.toTask() = ReminderTask(
        id = getLong(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        category = getString(getColumnIndexOrThrow("category")),
        dueDate = LocalDate.parse(getString(getColumnIndexOrThrow("due_date"))),
        dueTime = LocalTime.parse(getString(getColumnIndexOrThrow("due_time"))),
        completedAt = getString(getColumnIndexOrThrow("completed_at"))?.let(LocalDateTime::parse),
    )

    companion object {
        private const val DATABASE_NAME = "daymark_reminder.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE = "reminders"
        private val COLUMNS = arrayOf("id", "title", "category", "due_date", "due_time", "completed_at")
    }
}
