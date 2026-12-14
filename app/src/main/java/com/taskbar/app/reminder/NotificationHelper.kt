package com.taskbar.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.taskbar.app.MainActivity
import com.taskbar.app.R
import com.taskbar.app.data.TaskEntity

class NotificationHelper(private val context: Context) {

    fun ensureNotificationChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID_REMINDERS)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID_REMINDERS,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showTaskReminder(task: TaskEntity) {
        if (!hasNotificationPermission()) return
        ensureNotificationChannel()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            task.id.toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val donePendingIntent = buildActionPendingIntent(
            taskId = task.id,
            action = ReminderReceiver.ACTION_COMPLETE_TASK,
            scheme = "complete",
            requestCodeSalt = 1,
        )
        val snoozePendingIntent = buildActionPendingIntent(
            taskId = task.id,
            action = ReminderReceiver.ACTION_SNOOZE_TASK,
            scheme = "snooze",
            requestCodeSalt = 2,
        )

        val repeatHint = task.repeatIntervalMinutes?.takeIf { it > 0 }?.let { minutes ->
            context.getString(R.string.notification_repeat_hint, minutes)
        }
        val bodyText = listOfNotNull(
            task.description.trim().takeIf { it.isNotEmpty() },
            repeatHint,
        ).joinToString("\n").ifEmpty {
            "Напоминание о задаче"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(task.title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(
                0,
                context.getString(R.string.notification_action_done),
                donePendingIntent,
            )
            .addAction(
                0,
                context.getString(R.string.notification_action_snooze),
                snoozePendingIntent,
            )
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationIdFor(task.id), notification)
        } catch (_: SecurityException) {
            // Permission may have been revoked concurrently.
        }
    }

    fun cancelTaskNotification(taskId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdFor(taskId))
    }

    private fun buildActionPendingIntent(
        taskId: Long,
        action: String,
        scheme: String,
        requestCodeSalt: Int,
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("taskbar://$scheme/$taskId")
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            (taskId * 10L + requestCodeSalt).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun notificationIdFor(taskId: Long): Int = (taskId % Int.MAX_VALUE).toInt()

    companion object {
        const val CHANNEL_ID_REMINDERS = "taskbar_reminders"
    }
}
