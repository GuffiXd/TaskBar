package com.taskbar.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.taskbar.app.MainActivity
import com.taskbar.app.R
import com.taskbar.app.data.ReminderUrgency
import com.taskbar.app.data.TaskEntity
import com.taskbar.app.data.TaskPriority
import com.taskbar.app.data.TaskWithSubtasks
import com.taskbar.app.ui.DateTimeFormatters

class NotificationHelper(private val context: Context) {

    fun ensureNotificationChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        createChannelIfMissing(
            manager = manager,
            channelId = CHANNEL_ID_PINNED,
            name = context.getString(R.string.notification_channel_pinned_name),
            description = context.getString(R.string.notification_channel_pinned_description),
            importance = NotificationManager.IMPORTANCE_LOW,
        ) {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        createChannelIfMissing(
            manager = manager,
            channelId = CHANNEL_ID_QUIET,
            name = context.getString(R.string.notification_channel_quiet_name),
            description = context.getString(R.string.notification_channel_quiet_description),
            importance = NotificationManager.IMPORTANCE_LOW,
        ) {
            setSound(null, null)
            enableVibration(false)
        }

        createChannelIfMissing(
            manager = manager,
            channelId = CHANNEL_ID_REMINDERS,
            name = context.getString(R.string.notification_channel_name),
            description = context.getString(R.string.notification_channel_description),
            importance = NotificationManager.IMPORTANCE_HIGH,
        ) {
            enableVibration(true)
        }

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        createChannelIfMissing(
            manager = manager,
            channelId = CHANNEL_ID_URGENT,
            name = context.getString(R.string.notification_channel_urgent_name),
            description = context.getString(R.string.notification_channel_urgent_description),
            importance = NotificationManager.IMPORTANCE_HIGH,
        ) {
            setSound(alarmSound, alarmAttributes)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 450L, 200L, 450L, 200L, 600L)
        }
    }

    private inline fun createChannelIfMissing(
        manager: NotificationManager,
        channelId: String,
        name: String,
        description: String,
        importance: Int,
        configure: NotificationChannel.() -> Unit,
    ) {
        if (manager.getNotificationChannel(channelId) != null) return
        val channel = NotificationChannel(channelId, name, importance).apply {
            this.description = description
            configure()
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

    fun showTaskReminder(
        task: TaskEntity,
        defaultSnoozeMinutes: Int = ReminderCalculator.DEFAULT_SNOOZE_MINUTES,
    ) {
        if (!hasNotificationPermission()) return
        ensureNotificationChannel()

        val contentIntent = buildOpenAppIntent(requestCode = task.id.toInt(), openNewTask = false)

        val donePendingIntent = buildActionPendingIntent(
            taskId = task.id,
            action = ReminderReceiver.ACTION_COMPLETE_TASK,
            scheme = "complete",
            requestCodeSalt = 1,
        )
        val snoozePrimaryPendingIntent = buildActionPendingIntent(
            taskId = task.id,
            action = ReminderReceiver.ACTION_SNOOZE_TASK,
            scheme = "snooze_primary",
            requestCodeSalt = 2,
            snoozeMinutes = defaultSnoozeMinutes,
        )
        val secondaryMinutes = if (defaultSnoozeMinutes == 60) 120 else 60
        val secondaryLabel = if (defaultSnoozeMinutes == 60) "На 2 ч" else context.getString(R.string.notification_action_snooze_hour)
        val snoozeSecondaryPendingIntent = buildActionPendingIntent(
            taskId = task.id,
            action = ReminderReceiver.ACTION_SNOOZE_TASK,
            scheme = "snooze_secondary",
            requestCodeSalt = 3,
            snoozeMinutes = secondaryMinutes,
        )

        val repeatHint = task.repeatIntervalMinutes?.takeIf { it > 0 }?.let { minutes ->
            context.getString(R.string.notification_repeat_hint, minutes)
        }
        val metaLine = listOfNotNull(
            if (task.priority == TaskPriority.HIGH) "Высокий приоритет" else null,
            task.category.trim().takeIf { it.isNotEmpty() },
        ).joinToString(" • ").takeIf { it.isNotEmpty() }

        val bodyText = listOfNotNull(
            task.description.trim().takeIf { it.isNotEmpty() },
            metaLine,
            repeatHint,
        ).joinToString("\n").ifEmpty {
            "Напоминание о задаче"
        }

        val channelId = when (task.reminderUrgency) {
            ReminderUrgency.QUIET -> CHANNEL_ID_QUIET
            ReminderUrgency.NORMAL -> CHANNEL_ID_REMINDERS
            ReminderUrgency.URGENT -> CHANNEL_ID_URGENT
        }
        val compatPriority = when (task.reminderUrgency) {
            ReminderUrgency.QUIET -> NotificationCompat.PRIORITY_LOW
            ReminderUrgency.NORMAL -> NotificationCompat.PRIORITY_HIGH
            ReminderUrgency.URGENT -> NotificationCompat.PRIORITY_MAX
        }
        val category = if (task.reminderUrgency == ReminderUrgency.URGENT) {
            NotificationCompat.CATEGORY_ALARM
        } else {
            NotificationCompat.CATEGORY_REMINDER
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(task.title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(compatPriority)
            .setCategory(category)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(
                0,
                context.getString(R.string.notification_action_done),
                donePendingIntent,
            )
            .addAction(
                0,
                context.getString(R.string.notification_action_snooze_format, defaultSnoozeMinutes),
                snoozePrimaryPendingIntent,
            )
            .addAction(
                0,
                secondaryLabel,
                snoozeSecondaryPendingIntent,
            )
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationIdFor(task.id), notification)
        } catch (_: SecurityException) {
            // Permission may have been revoked concurrently.
        }
    }

    fun updatePinnedTaskBar(
        enabled: Boolean,
        activeItems: List<TaskWithSubtasks>,
    ) {
        val manager = NotificationManagerCompat.from(context)
        if (!enabled || activeItems.isEmpty() || !hasNotificationPermission()) {
            manager.cancel(PINNED_TASKBAR_NOTIFICATION_ID)
            return
        }
        ensureNotificationChannel()

        val topItem = activeItems.first()
        val topTask = topItem.task
        val topTimeHint = topTask.nextReminderAtMillis?.let { DateTimeFormatters.formatDateTime(it) }
        val compactSummary = listOfNotNull(
            topTask.title,
            topTimeHint,
        ).joinToString(" • ")

        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle("Активные задачи (${activeItems.size})")
        activeItems.take(4).forEach { item ->
            val timePart = item.task.nextReminderAtMillis?.let {
                " — ${DateTimeFormatters.formatDateTime(it)}"
            }.orEmpty()
            val prefix = if (item.task.priority == TaskPriority.HIGH) "▲ " else "• "
            inboxStyle.addLine("$prefix${item.task.title}$timePart")
        }
        if (activeItems.size > 4) {
            inboxStyle.setSummaryText("И ещё ${activeItems.size - 4}")
        }

        val completeTopIntent = buildActionPendingIntent(
            taskId = topTask.id,
            action = ReminderReceiver.ACTION_COMPLETE_TASK,
            scheme = "pinned_complete",
            requestCodeSalt = 4,
        )
        val newTaskIntent = buildOpenAppIntent(
            requestCode = 999_002,
            openNewTask = true,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_PINNED)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("TaskBar: ${activeItems.size} в работе")
            .setContentText(compactSummary)
            .setStyle(inboxStyle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(buildOpenAppIntent(requestCode = 999_001, openNewTask = false))
            .addAction(0, "Выполнить верхнюю", completeTopIntent)
            .addAction(0, "+ Задача", newTaskIntent)
            .build()

        try {
            manager.notify(PINNED_TASKBAR_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission may have been revoked concurrently.
        }
    }

    fun cancelTaskNotification(taskId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdFor(taskId))
    }

    private fun buildOpenAppIntent(requestCode: Int, openNewTask: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (openNewTask) {
                putExtra(MainActivity.EXTRA_OPEN_NEW_TASK, true)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildActionPendingIntent(
        taskId: Long,
        action: String,
        scheme: String,
        requestCodeSalt: Int,
        snoozeMinutes: Int? = null,
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("taskbar://$scheme/$taskId")
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
            if (snoozeMinutes != null) {
                putExtra(ReminderReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            }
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
        const val CHANNEL_ID_PINNED = "taskbar_pinned"
        const val CHANNEL_ID_QUIET = "taskbar_reminders_quiet"
        const val CHANNEL_ID_REMINDERS = "taskbar_reminders"
        const val CHANNEL_ID_URGENT = "taskbar_reminders_urgent"
        private const val PINNED_TASKBAR_NOTIFICATION_ID = 999_001
    }
}
