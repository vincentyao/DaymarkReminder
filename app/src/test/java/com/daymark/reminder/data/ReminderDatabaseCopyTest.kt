package com.daymark.reminder.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.daymark.reminder.domain.ReminderTask
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderDatabaseCopyTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val today = LocalDate.of(2026, 12, 29)
    private lateinit var database: ReminderDatabase

    @Before
    fun setUp() {
        context.deleteDatabase("daymark_reminder.db")
        database = ReminderDatabase(context)
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase("daymark_reminder.db")
    }

    @Test
    fun copiesAllYesterdayTasksWithNewIdsAndPendingStatusOnlyOnce() {
        val yesterday = today.minusDays(1)
        val first = database.save(task("Prepare report", "Work", LocalTime.of(16, 30), yesterday))
        val second = database.save(
            task("Review budget", "Personal", LocalTime.of(19, 15), yesterday)
                .copy(completedAt = LocalDateTime.of(2026, 12, 28, 18, 0)),
        )

        val result = database.copyYesterdayToToday(today)

        assertEquals(2, result.copiedTasks.size)
        assertFalse(result.alreadyCopied)
        assertFalse(result.noTasksYesterday)
        result.copiedTasks.forEach { copy ->
            assertEquals(today, copy.dueDate)
            assertNull(copy.completedAt)
            assertTrue(copy.id != first.id && copy.id != second.id)
        }
        val reportCopy = result.copiedTasks.single { it.title == "Prepare report" }
        assertEquals("Work", reportCopy.category)
        assertEquals(LocalTime.of(16, 30), reportCopy.dueTime)
        assertEquals("Personal", result.copiedTasks.single { it.title == "Review budget" }.category)

        val repeated = database.copyYesterdayToToday(today)
        assertTrue(repeated.alreadyCopied)
        assertTrue(repeated.copiedTasks.isEmpty())
        assertEquals(2, database.allTasks().count { it.dueDate == today })
        assertEquals(yesterday, database.findTask(first.id)?.dueDate)
    }

    @Test
    fun noYesterdayTasksDoesNotConsumeTheDailyCopyAction() {
        assertTrue(database.copyYesterdayToToday(today).noTasksYesterday)

        database.save(task("Added later", "Work", LocalTime.NOON, today.minusDays(1)))
        val result = database.copyYesterdayToToday(today)

        assertEquals(1, result.copiedTasks.size)
        assertEquals("Added later", result.copiedTasks.single().title)
    }

    @Test
    fun versionOneDatabaseMigratesWithoutLosingExistingTasks() {
        database.close()
        context.deleteDatabase("daymark_reminder.db")
        val file = context.getDatabasePath("daymark_reminder.db")
        file.parentFile?.mkdirs()
        val oldDb = SQLiteDatabase.openOrCreateDatabase(file, null)
        oldDb.execSQL(
            """CREATE TABLE reminders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                due_date TEXT NOT NULL,
                due_time TEXT NOT NULL,
                completed_at TEXT
            )""".trimIndent(),
        )
        oldDb.execSQL("CREATE INDEX idx_reminders_due_date ON reminders(due_date)")
        oldDb.execSQL("CREATE INDEX idx_reminders_category ON reminders(category)")
        oldDb.insertOrThrow(
            "reminders",
            null,
            ContentValues().apply {
                put("title", "Keep existing record")
                put("category", "Work")
                put("due_date", today.minusDays(1).toString())
                put("due_time", "14:20")
                putNull("completed_at")
            },
        )
        oldDb.version = 1
        oldDb.close()

        database = ReminderDatabase(context)
        val existing = database.allTasks().single()
        assertEquals("Keep existing record", existing.title)
        assertEquals(today.minusDays(1), existing.dueDate)

        val copied = database.copyYesterdayToToday(today).copiedTasks.single()
        assertEquals("Keep existing record", copied.title)
        assertEquals(today, copied.dueDate)
        assertNull(copied.completedAt)
    }

    @Test
    fun importingBackupClearsTheDailyCopyGuard() {
        database.save(task("Before restore", "Work", LocalTime.NOON, today.minusDays(1)))
        assertEquals(1, database.copyYesterdayToToday(today).copiedTasks.size)

        val backup = """{"format":"daymark-reminder-backup-v1","tasks":[{"id":77,"title":"Restored yesterday","category":"Learning","dueDate":"2026-12-28","dueTime":"09:45","completedAt":null}]}"""
        database.importJson(backup)

        val copied = database.copyYesterdayToToday(today).copiedTasks.single()
        assertEquals("Restored yesterday", copied.title)
        assertEquals("Learning", copied.category)
        assertEquals(LocalTime.of(9, 45), copied.dueTime)
    }

    private fun task(
        title: String,
        category: String,
        dueTime: LocalTime,
        dueDate: LocalDate,
    ) = ReminderTask(
        title = title,
        category = category,
        dueDate = dueDate,
        dueTime = dueTime,
    )
}
