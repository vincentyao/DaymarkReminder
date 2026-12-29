package com.daymark.reminder.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

/** A single, date-bound reminder occurrence. Tasks never roll forward to another date. */
data class ReminderTask(
    val id: Long = 0L,
    val title: String,
    val category: String,
    val dueDate: LocalDate,
    val dueTime: LocalTime,
    val completedAt: LocalDateTime? = null,
)

enum class TaskStatus { COMPLETED, PENDING, MISSED }

fun ReminderTask.statusAt(today: LocalDate): TaskStatus = when {
    completedAt != null -> TaskStatus.COMPLETED
    dueDate.isBefore(today) -> TaskStatus.MISSED
    else -> TaskStatus.PENDING
}

/** Completion can be toggled only on the task's due date. Past tasks are immutable. */
fun ReminderTask.setCompletionAt(completed: Boolean, now: LocalDateTime): ReminderTask? {
    if (dueDate != now.toLocalDate()) return null
    return copy(completedAt = if (completed) now else null)
}

/** Convenience method retained for callers that only complete a task. */
fun ReminderTask.completeAt(now: LocalDateTime): ReminderTask? {
    if (completedAt != null) return null
    return setCompletionAt(true, now)
}

/**
 * Creates a fresh occurrence for the immediately following calendar day.
 * Historical occurrences are never moved or modified.
 */
fun ReminderTask.copyToNextDay(targetDate: LocalDate): ReminderTask? {
    if (targetDate != dueDate.plusDays(1)) return null
    return copy(id = 0L, dueDate = targetDate, completedAt = null)
}

/** Copies every occurrence from yesterday, resetting each copy to pending today. */
fun copyYesterdayTasks(tasks: Iterable<ReminderTask>, today: LocalDate): List<ReminderTask> =
    tasks.filter { it.dueDate == today.minusDays(1) }
        .mapNotNull { it.copyToNextDay(today) }

/** The reporting window for a month. Current month is month-to-date; past months are full months. */
data class MonthWindow(
    val month: YearMonth,
    val endDay: Int,
) {
    val start: LocalDate get() = month.atDay(1)
    val end: LocalDate get() = month.atDay(endDay)
}

data class CountDelta(
    val previous: Int,
    val current: Int,
) {
    val difference: Int get() = current - previous
    val percentChange: Double?
        get() = if (previous == 0) null else difference * 100.0 / previous
    val direction: DeltaDirection get() = when {
        difference > 0 -> DeltaDirection.INCREASE
        difference < 0 -> DeltaDirection.DECREASE
        else -> DeltaDirection.UNCHANGED
    }
}

enum class DeltaDirection { INCREASE, DECREASE, UNCHANGED }

data class MonthCounts(
    val month: YearMonth,
    val window: MonthWindow,
    val total: Int,
    val completed: Int,
    val incomplete: Int,
    val pending: Int,
    val missed: Int,
    val incompleteByCategory: Map<String, Int>,
) {
    val completionRate: Double
        get() = if (total == 0) 0.0 else completed * 100.0 / total
}

data class MonthlyReport(
    val current: MonthCounts,
    val previous: MonthCounts,
    val completedDelta: CountDelta,
    val incompleteDelta: CountDelta,
)

object ReminderAnalytics {
    /**
     * For the current month, compare month-to-date with the same day range in the previous month.
     * For a historical month, compare both complete months. A short previous month is capped at
     * its final day, e.g. January 31 vs February 28.
     */
    fun report(
        tasks: Iterable<ReminderTask>,
        selectedMonth: YearMonth,
        today: LocalDate,
    ): MonthlyReport {
        val currentMonth = YearMonth.from(today)
        val currentEndDay = if (selectedMonth == currentMonth) today.dayOfMonth else selectedMonth.lengthOfMonth()
        val previousMonth = selectedMonth.minusMonths(1)
        val previousEndDay = if (selectedMonth == currentMonth) {
            minOf(currentEndDay, previousMonth.lengthOfMonth())
        } else {
            previousMonth.lengthOfMonth()
        }

        val all = tasks.toList()
        val currentCounts = summarize(all, MonthWindow(selectedMonth, currentEndDay), today)
        val previousCounts = summarize(all, MonthWindow(previousMonth, previousEndDay), today)
        return MonthlyReport(
            current = currentCounts,
            previous = previousCounts,
            completedDelta = CountDelta(previousCounts.completed, currentCounts.completed),
            incompleteDelta = CountDelta(previousCounts.incomplete, currentCounts.incomplete),
        )
    }

    private fun summarize(tasks: List<ReminderTask>, window: MonthWindow, today: LocalDate): MonthCounts {
        val inWindow = tasks.filter { !it.dueDate.isBefore(window.start) && !it.dueDate.isAfter(window.end) }
        val completed = inWindow.count { it.completedAt != null }
        val incompleteTasks = inWindow.filter { it.completedAt == null }
        val pending = incompleteTasks.count { it.statusAt(today) == TaskStatus.PENDING }
        val missed = incompleteTasks.count { it.statusAt(today) == TaskStatus.MISSED }
        val categoryCounts = incompleteTasks
            .groupingBy { it.category.trim().ifEmpty { "未分类" } }
            .eachCount()
            .toSortedMap()

        return MonthCounts(
            month = window.month,
            window = window,
            total = inWindow.size,
            completed = completed,
            incomplete = incompleteTasks.size,
            pending = pending,
            missed = missed,
            incompleteByCategory = categoryCounts,
        )
    }
}

object ReminderValidation {
    fun validate(title: String, category: String): String? = when {
        title.isBlank() -> "事项名称不能为空"
        title.trim().length > 120 -> "事项名称不能超过 120 个字符"
        category.isBlank() -> "分类不能为空"
        category.trim().length > 40 -> "分类不能超过 40 个字符"
        else -> null
    }
}
