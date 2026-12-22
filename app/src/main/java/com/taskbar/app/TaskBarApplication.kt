package com.taskbar.app

import android.app.Application
import com.taskbar.app.data.AppPreferences
import com.taskbar.app.data.TaskDatabase
import com.taskbar.app.data.TaskRepository
import com.taskbar.app.reminder.NotificationHelper
import com.taskbar.app.reminder.ReminderScheduler
import com.taskbar.app.widget.TaskWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TaskBarApplication : Application() {

    lateinit var appPreferences: AppPreferences
        private set

    lateinit var reminderScheduler: ReminderScheduler
        private set

    lateinit var notificationHelper: NotificationHelper
        private set

    lateinit var taskRepository: TaskRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val database = TaskDatabase.getInstance(this)
        appPreferences = AppPreferences(this)
        reminderScheduler = ReminderScheduler(this)
        notificationHelper = NotificationHelper(this).apply {
            ensureNotificationChannel()
        }
        taskRepository = TaskRepository(
            taskDao = database.taskDao(),
            reminderScheduler = reminderScheduler,
            notificationHelper = notificationHelper,
            appPreferences = appPreferences,
            onExternalSurfacesInvalidated = {
                TaskWidgetProvider.notifyDataChanged(this)
            },
        )
        appScope.launch {
            taskRepository.refreshExternalSurfaces()
        }
    }
}
