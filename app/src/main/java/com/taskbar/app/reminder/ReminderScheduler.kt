package com.taskbar.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Schedules and cancels per-task reminder alarms via [AlarmManager].
 */
class ReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleReminder(taskId: Long, triggerAtMillis: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(taskId)
        val safeTriggerAt = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 1_000L)

        if (canScheduleExactAlarms()) {
            try {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    safeTriggerAt,
                    pendingIntent,
                )
                return
            } catch (_: SecurityException) {
                // Fall back to inexact alarm if exact alarm permission was revoked mid-flight.
            }
        }

        manager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            safeTriggerAt,
            pendingIntent,
        )
    }

    fun cancelReminder(taskId: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(taskId)
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun buildAlarmPendingIntent(taskId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIRE_REMINDER
            data = Uri.parse("taskbar://reminder/$taskId")
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
