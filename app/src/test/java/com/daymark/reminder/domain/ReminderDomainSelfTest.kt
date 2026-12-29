package com.daymark.reminder.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

/** Standalone deterministic test runner; can be compiled with kotlinc without Android SDK. */
object ReminderDomainSelfTest {
    @JvmStatic
    fun main(args: Array<String>) {
        val today = LocalDate.of(2026, 12, 24)
        val now = LocalDateTime.of(2026, 12, 24, 18, 0)
        val cases = listOf(
            "new item on its due date is pending" to {
                check(task("a", today).statusAt(today) == TaskStatus.PENDING)
            },
            "past due time does not prematurely mark a task missed" to {
                check(task("a", today, LocalTime.of(9, 0)).statusAt(today) == TaskStatus.PENDING)
            },
            "uncompleted item becomes missed on the next calendar day" to {
                check(task("a", today).statusAt(today.plusDays(1)) == TaskStatus.MISSED)
            },
            "completed item remains completed after date rollover" to {
                val done = task("a", today).copy(completedAt = now)
                check(done.statusAt(today.plusDays(1)) == TaskStatus.COMPLETED)
            },
            "missed item cannot be completed on a later date" to {
                check(task("a", today).completeAt(now.plusDays(1)) == null)
            },
            "item can be completed on its due date" to {
                check(task("a", today).completeAt(now)?.completedAt == now)
            },
            "completed item can be reopened on the same day" to {
                val done = task("a", today).copy(completedAt = now)
                check(done.setCompletionAt(false, now.plusHours(1))?.completedAt == null)
            },
            "reopened item can be completed again on the same day" to {
                val reopened = task("a", today).copy(completedAt = now)
                    .setCompletionAt(false, now.plusHours(1))!!
                check(reopened.setCompletionAt(true, now.plusHours(2))?.completedAt == now.plusHours(2))
            },
            "completion state cannot be changed after the due date" to {
                val done = task("a", today).copy(completedAt = now)
                check(done.setCompletionAt(false, now.plusDays(1)) == null)
                check(task("a", today).setCompletionAt(true, now.plusDays(1)) == null)
            },
            "an item is not silently moved to the next day" to {
                val item = task("a", today)
                check(item.dueDate == today)
                check(item.statusAt(today.plusDays(1)) == TaskStatus.MISSED)
            },
            "current month summary includes today's pending tasks" to {
                val report = ReminderAnalytics.report(listOf(task("a", today)), YearMonth.from(today), today)
                check(report.current.total == 1 && report.current.incomplete == 1)
                check(report.current.pending == 1 && report.current.missed == 0)
            },
            "monthly summary groups uncompleted records by custom category" to {
                val items = listOf(
                    task("a", today.minusDays(1), category = "Work"),
                    task("b", today.minusDays(2), category = "Work"),
                    task("c", today.minusDays(3), category = "Learning"),
                )
                val summary = ReminderAnalytics.report(items, YearMonth.from(today), today).current
                check(summary.incompleteByCategory == mapOf("Learning" to 1, "Work" to 2))
            },
            "completed and incomplete counts are separated" to {
                val items = listOf(
                    task("done", today.minusDays(1)).copy(completedAt = now.minusDays(1)),
                    task("missed", today.minusDays(2)),
                )
                val summary = ReminderAnalytics.report(items, YearMonth.from(today), today).current
                check(summary.completed == 1 && summary.incomplete == 1)
                check(summary.completionRate == 50.0)
            },
            "current-month comparison uses matching month-to-date day numbers" to {
                val items = listOf(
                    task("current", today),
                    task("previous-in-range", LocalDate.of(2026, 11, 24)),
                    task("previous-out-of-range", LocalDate.of(2026, 11, 25)),
                )
                val report = ReminderAnalytics.report(items, YearMonth.from(today), today)
                check(report.current.total == 1)
                check(report.previous.total == 1)
                check(report.previous.window.endDay == 24)
            },
            "previous-month window is capped for shorter months" to {
                val febToday = LocalDate.of(2026, 3, 31)
                val report = ReminderAnalytics.report(emptyList(), YearMonth.from(febToday), febToday)
                check(report.previous.month == YearMonth.of(2026, 2))
                check(report.previous.window.endDay == 28)
            },
            "historical month comparison uses full months" to {
                val referenceToday = LocalDate.of(2026, 12, 24)
                val report = ReminderAnalytics.report(emptyList(), YearMonth.of(2026, 10), referenceToday)
                check(report.current.window.endDay == 31)
                check(report.previous.window.endDay == 30)
            },
            "increase percentage is correct" to {
                val delta = CountDelta(previous = 75, current = 86)
                check(kotlin.math.abs((delta.percentChange ?: 0.0) - 14.6666667) < 0.0001)
                check(delta.direction == DeltaDirection.INCREASE)
            },
            "decrease percentage is correct" to {
                val delta = CountDelta(previous = 18, current = 14)
                check(kotlin.math.abs((delta.percentChange ?: 0.0) - (-22.2222222)) < 0.0001)
                check(delta.direction == DeltaDirection.DECREASE)
            },
            "zero previous count is represented without division by zero" to {
                check(CountDelta(0, 3).percentChange == null)
                check(CountDelta(0, 3).direction == DeltaDirection.INCREASE)
                check(CountDelta(0, 0).direction == DeltaDirection.UNCHANGED)
            },
            "blank title and category are rejected" to {
                check(ReminderValidation.validate(" ", "Work") != null)
                check(ReminderValidation.validate("Task", " ") != null)
                check(ReminderValidation.validate("Task", "Work") == null)
            },
            "title longer than 120 characters is rejected" to {
                check(ReminderValidation.validate("x".repeat(121), "Work") != null)
            },
            "category longer than 40 characters is rejected" to {
                check(ReminderValidation.validate("Task", "x".repeat(41)) != null)
            },
            "empty month has zero completion rate and zero counts" to {
                val summary = ReminderAnalytics.report(emptyList(), YearMonth.from(today), today).current
                check(summary.total == 0 && summary.completed == 0 && summary.incomplete == 0)
                check(summary.completionRate == 0.0)
            },
            "task created on final day of month is included in month total" to {
                val lastDay = LocalDate.of(2026, 12, 31)
                val summary = ReminderAnalytics.report(listOf(task("last", lastDay)), YearMonth.of(2026, 12), lastDay).current
                check(summary.total == 1 && summary.window.endDay == 31)
            },
            "tasks after the month-to-date cutoff are excluded" to {
                val items = listOf(task("today", today), task("tomorrow", today.plusDays(1)))
                val summary = ReminderAnalytics.report(items, YearMonth.from(today), today).current
                check(summary.total == 1)
            },
            "a completed task is excluded from incomplete category totals" to {
                val done = task("done", today.minusDays(1)).copy(completedAt = now.minusDays(1))
                val missed = task("missed", today.minusDays(1), category = "Learning")
                val summary = ReminderAnalytics.report(listOf(done, missed), YearMonth.from(today), today).current
                check(summary.incompleteByCategory == mapOf("Learning" to 1))
            },
            "a task scheduled for today remains pending before local midnight" to {
                val lateEvening = LocalDateTime.of(2026, 12, 24, 23, 59)
                check(task("a", today, LocalTime.MIDNIGHT).statusAt(lateEvening.toLocalDate()) == TaskStatus.PENDING)
            },
            "copy preserves title category and due time while changing date and resetting id" to {
                val source = task("Prepare report", today.minusDays(1), LocalTime.of(16, 30), "Work")
                val copy = source.copyToNextDay(today)!!
                check(copy.id == 0L)
                check(copy.title == source.title)
                check(copy.category == source.category)
                check(copy.dueTime == source.dueTime)
                check(copy.dueDate == today)
                check(copy.completedAt == null)
                check(copy.statusAt(today) == TaskStatus.PENDING)
            },
            "copy resets a completed yesterday task to pending" to {
                val completed = task("Done yesterday", today.minusDays(1)).copy(completedAt = now.minusDays(1))
                val copy = completed.copyToNextDay(today)!!
                check(copy.completedAt == null)
                check(copy.statusAt(today) == TaskStatus.PENDING)
            },
            "copy yesterday helper selects only previous calendar day tasks" to {
                val yesterday = task("yesterday", today.minusDays(1))
                val older = task("older", today.minusDays(2))
                val current = task("today", today)
                val copies = copyYesterdayTasks(listOf(older, yesterday, current), today)
                check(copies.size == 1)
                check(copies.single().title == "yesterday")
                check(copies.single().dueDate == today)
            },
            "copy helper preserves multiple tasks from yesterday" to {
                val sources = listOf(
                    task("A", today.minusDays(1), LocalTime.of(9, 0), "Work"),
                    task("B", today.minusDays(1), LocalTime.of(17, 0), "Personal"),
                )
                val copies = copyYesterdayTasks(sources, today)
                check(copies.size == 2)
                check(copies.map { it.title } == listOf("A", "B"))
                check(copies.all { it.completedAt == null && it.dueDate == today })
            },
            "copy cannot skip a calendar day or alter the original task" to {
                val source = task("Original", today.minusDays(1), LocalTime.of(10, 0), "Work")
                check(source.copyToNextDay(today.plusDays(1)) == null)
                check(source.dueDate == today.minusDays(1))
                check(source.id != 0L)
            },
            "copied task can be completed today but becomes immutable after rollover" to {
                val copied = task("Copied", today, LocalTime.of(9, 0), "Work")
                check(copied.statusAt(today) == TaskStatus.PENDING)
                check(copied.setCompletionAt(true, now) != null)
                check(copied.statusAt(today.plusDays(1)) == TaskStatus.MISSED)
                check(copied.setCompletionAt(true, now.plusDays(1)) == null)
            },
        )

        var passed = 0
        cases.forEachIndexed { index, (name, test) ->
            try {
                test()
                println("PASS ${index + 1}: $name")
                passed++
            } catch (error: Throwable) {
                println("FAIL ${index + 1}: $name — ${error.message}")
                throw error
            }
        }
        println("RESULT: $passed/${cases.size} passed")
    }

    private fun task(
        title: String,
        date: LocalDate,
        time: LocalTime = LocalTime.of(23, 0),
        category: String = "Work",
    ) = ReminderTask(
        id = title.hashCode().toLong(),
        title = title,
        category = category,
        dueDate = date,
        dueTime = time,
    )
}
