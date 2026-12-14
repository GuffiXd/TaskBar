package com.taskbar.app.data

import com.taskbar.app.reminder.NotificationHelper
import com.taskbar.app.reminder.ReminderCalculator
import com.taskbar.app.reminder.ReminderScheduler
import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val taskDao: TaskDao,
    private val reminderScheduler: ReminderScheduler,
    private val notificationHelper: NotificationHelper,
) {

    fun observeAllTasks(): Flow<List<TaskEntity>> = taskDao.observeAllTasks()

    suspend fun saveTask(
        existingTaskId: Long?,
        title: String,
        description: String,
        scheduledAtMillis: Long?,
        repeatIntervalMinutes: Int?,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val cleanDescription = description.trim()
        val validRepeat = repeatIntervalMinutes?.takeIf { it > 0 }
        val nextReminderAt = ReminderCalculator.computeInitialReminderAt(
            scheduledAtMillis = scheduledAtMillis,
            repeatIntervalMinutes = validRepeat,
            nowMillis = nowMillis,
        )

        val existing = existingTaskId?.let { taskDao.getById(it) }
        if (existing != null) {
            val updated = existing.copy(
                title = cleanTitle,
                description = cleanDescription,
                scheduledAtMillis = scheduledAtMillis,
                repeatIntervalMinutes = validRepeat,
                nextReminderAtMillis = if (existing.isCompleted) null else nextReminderAt,
            )
            taskDao.update(updated)
            syncAlarm(updated)
        } else {
            val newTask = TaskEntity(
                title = cleanTitle,
                description = cleanDescription,
                isCompleted = false,
                scheduledAtMillis = scheduledAtMillis,
                repeatIntervalMinutes = validRepeat,
                nextReminderAtMillis = nextReminderAt,
                createdAtMillis = nowMillis,
            )
            val generatedId = taskDao.insert(newTask)
            syncAlarm(newTask.copy(id = generatedId))
        }
    }

    suspend fun setTaskCompleted(
        taskId: Long,
        completed: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val task = taskDao.getById(taskId) ?: return
        val nextReminder = if (completed) {
            null
        } else {
            ReminderCalculator.computeInitialReminderAt(
                scheduledAtMillis = task.scheduledAtMillis?.takeIf { it > nowMillis },
                repeatIntervalMinutes = task.repeatIntervalMinutes,
                nowMillis = nowMillis,
            )
        }
        val updated = task.copy(
            isCompleted = completed,
            completedAtMillis = if (completed) nowMillis else null,
            nextReminderAtMillis = nextReminder,
        )
        taskDao.update(updated)
        if (completed) {
            reminderScheduler.cancelReminder(taskId)
            notificationHelper.cancelTaskNotification(taskId)
        } else {
            syncAlarm(updated)
        }
    }

    suspend fun deleteTask(task: TaskEntity) {
        reminderScheduler.cancelReminder(task.id)
        notificationHelper.cancelTaskNotification(task.id)
        taskDao.delete(task)
    }

    suspend fun handleReminderFired(
        taskId: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val task = taskDao.getById(taskId) ?: return
        if (task.isCompleted) {
            reminderScheduler.cancelReminder(taskId)
            notificationHelper.cancelTaskNotification(taskId)
            return
        }

        notificationHelper.showTaskReminder(task)

        val nextReminderAt = ReminderCalculator.computeNextAfterFire(
            repeatIntervalMinutes = task.repeatIntervalMinutes,
            nowMillis = nowMillis,
        )
        val updated = task.copy(nextReminderAtMillis = nextReminderAt)
        taskDao.update(updated)
        if (nextReminderAt != null) {
            reminderScheduler.scheduleReminder(taskId, nextReminderAt)
        }
    }

    suspend fun snoozeTask(
        taskId: Long,
        snoozeMinutes: Int = ReminderCalculator.DEFAULT_SNOOZE_MINUTES,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val task = taskDao.getById(taskId) ?: return
        notificationHelper.cancelTaskNotification(taskId)
        if (task.isCompleted) return

        val snoozeAt = ReminderCalculator.computeSnoozeAt(snoozeMinutes, nowMillis)
        val updated = task.copy(nextReminderAtMillis = snoozeAt)
        taskDao.update(updated)
        reminderScheduler.scheduleReminder(taskId, snoozeAt)
    }

    suspend fun rescheduleActiveRemindersAfterBoot(
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val tasks = taskDao.getActiveTasksWithReminders()
        for (task in tasks) {
            val reconciled = ReminderCalculator.reconcileAfterBoot(
                storedNextReminderAtMillis = task.nextReminderAtMillis,
                nowMillis = nowMillis,
            ) ?: continue
            if (reconciled != task.nextReminderAtMillis) {
                taskDao.update(task.copy(nextReminderAtMillis = reconciled))
            }
            reminderScheduler.scheduleReminder(task.id, reconciled)
        }
    }

    private fun syncAlarm(task: TaskEntity) {
        val nextAt = task.nextReminderAtMillis
        if (!task.isCompleted && nextAt != null) {
            reminderScheduler.scheduleReminder(task.id, nextAt)
        } else {
            reminderScheduler.cancelReminder(task.id)
        }
    }
}
