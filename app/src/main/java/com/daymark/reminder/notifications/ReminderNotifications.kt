package com.daymark.reminder.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.daymark.reminder.MainActivity
import com.daymark.reminder.R
import com.daymark.reminder.data.ReminderDatabase
import com.daymark.reminder.domain.TaskStatus
import com.daymark.reminder.domain.statusAt
import java.time.ZoneId

object ReminderScheduler {
    private const val ACTION_TASK_DUE = "com.daymark.reminder.ACTION_TASK_DUE"
    private const val EXTRA_TASK_ID = "task_id"

    fun schedule(context: Context, taskId: Long) {
        val task = ReminderDatabase(context).findTask(taskId) ?: return
        if (task.completedAt != null || task.dueDate != java.time.LocalDate.now()) return
        val dueMillis = task.dueDate.atTime(task.dueTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (dueMillis <= System.currentTimeMillis()) return

        val intent = Intent(context, ReminderAlarmReceiver::class.java)
            .setAction(ACTION_TASK_DUE)
            .putExtra(EXTRA_TASK_ID, task.id)
        val pending = PendingIntent.getBroadcast(
            context,
            task.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // Inexact idle-friendly local alarm: no exact-alarm special access is required.
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dueMillis, pending)
    }

    fun cancel(context: Context, taskId: Long) {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).setAction(ACTION_TASK_DUE)
        val pending = PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
        pending.cancel()
    }

    fun rescheduleToday(context: Context) {
        val today = java.time.LocalDate.now()
        ReminderDatabase(context).allTasks()
            .filter { it.dueDate == today && it.statusAt(today) == TaskStatus.PENDING }
            .forEach { schedule(context, it.id) }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "任务提醒",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "当天待办事项的本地截止时间提醒" }
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    internal const val CHANNEL_ID = "daymark_task_reminders"
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.daymark.reminder.ACTION_TASK_DUE") return
        val taskId = intent.getLongExtra("task_id", -1L)
        if (taskId < 0L) return
        val task = ReminderDatabase(context).findTask(taskId) ?: return
        val today = java.time.LocalDate.now()
        if (task.dueDate != today || task.statusAt(today) != TaskStatus.PENDING) return

        ReminderScheduler.ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            taskId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("待办事项到时间了")
            .setContentText(task.title)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${task.title}\n分类：${task.category} · 截止：${task.dueTime}"))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(taskId.hashCode(), notification)
        } catch (_: SecurityException) {
            // Android 13+ notification permission can be denied; the task remains saved in-app.
        }
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            ReminderScheduler.rescheduleToday(context)
        }
    }
}
