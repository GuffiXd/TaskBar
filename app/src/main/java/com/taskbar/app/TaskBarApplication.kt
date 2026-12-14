package com.taskbar.app

import android.app.Application
import com.taskbar.app.data.TaskDatabase
import com.taskbar.app.data.TaskRepository
import com.taskbar.app.reminder.NotificationHelper
import com.taskbar.app.reminder.ReminderScheduler

class TaskBarApplication : Application() {

    lateinit var reminderScheduler: ReminderScheduler
        private set

    lateinit var notificationHelper: NotificationHelper
        private set

    lateinit var taskRepository: TaskRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = TaskDatabase.getInstance(this)
        reminderScheduler = ReminderScheduler(this)
        notificationHelper = NotificationHelper(this).apply {
            ensureNotificationChannel()
        }
        taskRepository = TaskRepository(
            taskDao = database.taskDao(),
            reminderScheduler = reminderScheduler,
            notificationHelper = notificationHelper,
        )
    }
}
