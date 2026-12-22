package com.taskbar.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.taskbar.app.TaskBarApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return

        val app = context.applicationContext as? TaskBarApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_FIRE_REMINDER -> app.taskRepository.handleReminderFired(taskId)
                    ACTION_COMPLETE_TASK -> app.taskRepository.setTaskCompleted(taskId, completed = true)
                    ACTION_SNOOZE_TASK -> {
                        val snoozeMinutes = intent.getIntExtra(
                            EXTRA_SNOOZE_MINUTES,
                            app.appPreferences.current.defaultSnoozeMinutes,
                        )
                        app.taskRepository.snoozeTask(taskId, snoozeMinutes = snoozeMinutes)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE_REMINDER = "com.taskbar.app.action.FIRE_REMINDER"
        const val ACTION_COMPLETE_TASK = "com.taskbar.app.action.COMPLETE_TASK"
        const val ACTION_SNOOZE_TASK = "com.taskbar.app.action.SNOOZE_TASK"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }
}
