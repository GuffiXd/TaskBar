package com.taskbar.app.data

import com.taskbar.app.reminder.NotificationHelper
import com.taskbar.app.reminder.ReminderCalculator
import com.taskbar.app.reminder.ReminderScheduler
import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val taskDao: TaskDao,
    private val reminderScheduler: ReminderScheduler,
    private val notificationHelper: NotificationHelper,
    private val appPreferences: AppPreferences,
    private val onExternalSurfacesInvalidated: () -> Unit = {},
) {

    fun observeTasksWithSubtasks(): Flow<List<TaskWithSubtasks>> =
        taskDao.observeTasksWithSubtasks()

    fun observeCompletionLogs(): Flow<List<CompletionLogEntity>> =
        taskDao.observeCompletionLogs()

    suspend fun saveTask(
        existingTaskId: Long?,
        title: String,
        description: String,
        scheduledAtMillis: Long?,
        repeatIntervalMinutes: Int?,
        repeatDaysMask: Int,
        priority: TaskPriority,
        category: String,
        reminderUrgency: ReminderUrgency,
        subtasks: List<Pair<String, Boolean>>,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val cleanDescription = description.trim()
        val cleanCategory = category.trim()
        val validRepeat = repeatIntervalMinutes?.takeIf { it > 0 }
        val cleanMask = repeatDaysMask and WeekdayMask.EVERY_DAY_MASK
        val quietHours = appPreferences.current.toQuietHoursConfig()

        val nextReminderAt = ReminderCalculator.computeInitialReminderAt(
            scheduledAtMillis = scheduledAtMillis,
            repeatIntervalMinutes = validRepeat,
            repeatDaysMask = cleanMask,
            nowMillis = nowMillis,
            quietHours = quietHours,
        )

        val effectiveScheduledAt = if (cleanMask != 0 && nextReminderAt != null) {
            nextReminderAt
        } else {
            scheduledAtMillis
        }

        val existing = existingTaskId?.let { taskDao.getById(it) }
        val taskId = if (existing != null) {
            val updated = existing.copy(
                title = cleanTitle,
                description = cleanDescription,
                scheduledAtMillis = effectiveScheduledAt,
                repeatIntervalMinutes = validRepeat,
                repeatDaysMask = cleanMask,
                nextReminderAtMillis = if (existing.isCompleted) null else nextReminderAt,
                priority = priority,
                category = cleanCategory,
                reminderUrgency = reminderUrgency,
            )
            taskDao.update(updated)
            syncAlarm(updated)
            updated.id
        } else {
            val newTask = TaskEntity(
                title = cleanTitle,
                description = cleanDescription,
                isCompleted = false,
                scheduledAtMillis = effectiveScheduledAt,
                repeatIntervalMinutes = validRepeat,
                repeatDaysMask = cleanMask,
                nextReminderAtMillis = nextReminderAt,
                createdAtMillis = nowMillis,
                priority = priority,
                category = cleanCategory,
                reminderUrgency = reminderUrgency,
            )
            val generatedId = taskDao.insert(newTask)
            syncAlarm(newTask.copy(id = generatedId))
            generatedId
        }

        taskDao.replaceSubtasks(taskId, subtasks)
        refreshExternalSurfaces()
    }

    suspend fun setTaskCompleted(
        taskId: Long,
        completed: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val task = taskDao.getById(taskId) ?: return
        val quietHours = appPreferences.current.toQuietHoursConfig()

        if (completed && task.repeatDaysMask != 0) {
            val nextOccurrence = ReminderCalculator.computeNextWeekdayOccurrence(
                anchorTimeMillis = task.scheduledAtMillis ?: task.nextReminderAtMillis ?: nowMillis,
                repeatDaysMask = task.repeatDaysMask,
                afterMillis = nowMillis,
            )
            taskDao.insertCompletionLog(
                CompletionLogEntity(
                    taskId = task.id,
                    taskTitle = task.title,
                    category = task.category,
                    completedAtMillis = nowMillis,
                ),
            )
            val updated = task.copy(
                isCompleted = false,
                scheduledAtMillis = nextOccurrence ?: task.scheduledAtMillis,
                nextReminderAtMillis = nextOccurrence,
                completedAtMillis = nowMillis,
            )
            taskDao.update(updated)
            val existingWithSubtasks = taskDao.getAllTasksWithSubtasksSync()
                .firstOrNull { it.task.id == taskId }
            if (existingWithSubtasks != null && existingWithSubtasks.subtasks.isNotEmpty()) {
                taskDao.replaceSubtasks(
                    taskId,
                    existingWithSubtasks.sortedSubtasks.map { it.title to false },
                )
            }
            notificationHelper.cancelTaskNotification(taskId)
            syncAlarm(updated)
            refreshExternalSurfaces()
            return
        }

        val nextReminder = if (completed) {
            null
        } else {
            ReminderCalculator.computeInitialReminderAt(
                scheduledAtMillis = task.scheduledAtMillis?.takeIf { it > nowMillis },
                repeatIntervalMinutes = task.repeatIntervalMinutes,
                repeatDaysMask = task.repeatDaysMask,
                nowMillis = nowMillis,
                quietHours = quietHours,
            )
        }
        val updated = task.copy(
            isCompleted = completed,
            completedAtMillis = if (completed) nowMillis else null,
            nextReminderAtMillis = nextReminder,
        )
        taskDao.update(updated)
        if (completed) {
            taskDao.insertCompletionLog(
                CompletionLogEntity(
                    taskId = task.id,
                    taskTitle = task.title,
                    category = task.category,
                    completedAtMillis = nowMillis,
                ),
            )
            reminderScheduler.cancelReminder(taskId)
            notificationHelper.cancelTaskNotification(taskId)
        } else {
            syncAlarm(updated)
        }
        refreshExternalSurfaces()
    }

    suspend fun toggleSubtaskCompleted(subtask: SubtaskEntity) {
        taskDao.setSubtaskCompleted(subtask.id, !subtask.isCompleted)
        refreshExternalSurfaces()
    }

    suspend fun deleteTask(taskWithSubtasks: TaskWithSubtasks) {
        val task = taskWithSubtasks.task
        reminderScheduler.cancelReminder(task.id)
        notificationHelper.cancelTaskNotification(task.id)
        taskDao.delete(task)
        refreshExternalSurfaces()
    }

    suspend fun deleteCompletedTasks() {
        val completed = taskDao.getAllTasksWithSubtasksSync()
            .map { it.task }
            .filter { it.isCompleted }
        completed.forEach { task ->
            reminderScheduler.cancelReminder(task.id)
            notificationHelper.cancelTaskNotification(task.id)
        }
        taskDao.deleteCompletedTasks()
        refreshExternalSurfaces()
    }

    suspend fun restoreTask(
        snapshot: TaskWithSubtasks,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val task = snapshot.task
        val quietHours = appPreferences.current.toQuietHoursConfig()
        val reconciledReminder = if (task.isCompleted) {
            null
        } else {
            task.nextReminderAtMillis?.takeIf { it > nowMillis }
                ?: ReminderCalculator.computeInitialReminderAt(
                    scheduledAtMillis = task.scheduledAtMillis?.takeIf { it > nowMillis },
                    repeatIntervalMinutes = task.repeatIntervalMinutes,
                    repeatDaysMask = task.repeatDaysMask,
                    nowMillis = nowMillis,
                    quietHours = quietHours,
                )
        }
        val restoredTask = task.copy(nextReminderAtMillis = reconciledReminder)
        val restoredId = taskDao.insert(restoredTask)
        taskDao.replaceSubtasks(
            restoredId,
            snapshot.sortedSubtasks.map { it.title to it.isCompleted },
        )
        syncAlarm(restoredTask.copy(id = restoredId))
        refreshExternalSurfaces()
    }

    suspend fun handleReminderFired(
        taskId: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val task = taskDao.getById(taskId) ?: return
        if (task.isCompleted) {
            reminderScheduler.cancelReminder(taskId)
            notificationHelper.cancelTaskNotification(taskId)
            refreshExternalSurfaces()
            return
        }

        val settings = appPreferences.current
        val quietHours = settings.toQuietHoursConfig()
        val isRepeatingInterval = (task.repeatIntervalMinutes ?: 0) > 0
        val isPostStartRepeat = task.scheduledAtMillis == null ||
            (nowMillis - task.scheduledAtMillis) > 2 * ReminderCalculator.MILLIS_PER_MINUTE

        if (isRepeatingInterval && isPostStartRepeat &&
            ReminderCalculator.isWithinQuietHours(nowMillis, quietHours)
        ) {
            val deferredAt = ReminderCalculator.adjustForQuietHours(nowMillis, quietHours)
            taskDao.update(task.copy(nextReminderAtMillis = deferredAt))
            reminderScheduler.scheduleReminder(taskId, deferredAt)
            refreshExternalSurfaces()
            return
        }

        notificationHelper.showTaskReminder(
            task = task,
            defaultSnoozeMinutes = settings.defaultSnoozeMinutes,
        )

        val nextReminderAt = ReminderCalculator.computeNextAfterFire(
            repeatIntervalMinutes = task.repeatIntervalMinutes,
            repeatDaysMask = task.repeatDaysMask,
            scheduledAtMillis = task.scheduledAtMillis,
            nowMillis = nowMillis,
            quietHours = quietHours,
        )
        val updated = task.copy(
            scheduledAtMillis = if (task.repeatDaysMask != 0 && task.repeatIntervalMinutes == null && nextReminderAt != null) {
                nextReminderAt
            } else {
                task.scheduledAtMillis
            },
            nextReminderAtMillis = nextReminderAt,
        )
        taskDao.update(updated)
        if (nextReminderAt != null) {
            reminderScheduler.scheduleReminder(taskId, nextReminderAt)
        }
        refreshExternalSurfaces()
    }

    suspend fun snoozeTask(
        taskId: Long,
        snoozeMinutes: Int = appPreferences.current.defaultSnoozeMinutes,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val task = taskDao.getById(taskId) ?: return
        notificationHelper.cancelTaskNotification(taskId)
        if (task.isCompleted) return

        val snoozeAt = ReminderCalculator.computeSnoozeAt(snoozeMinutes, nowMillis)
        val updated = task.copy(nextReminderAtMillis = snoozeAt)
        taskDao.update(updated)
        reminderScheduler.scheduleReminder(taskId, snoozeAt)
        refreshExternalSurfaces()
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
        refreshExternalSurfaces()
    }

    suspend fun exportBackupJson(nowMillis: Long = System.currentTimeMillis()): String {
        val tasks = taskDao.getAllTasksWithSubtasksSync()
        val logs = taskDao.getAllCompletionLogsSync()
        return TaskBackupSerializer.exportToJson(
            tasks = tasks,
            completionLogs = logs,
            exportedAtMillis = nowMillis,
        )
    }

    suspend fun importBackupJson(
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int {
        val payload = TaskBackupSerializer.importFromJson(rawJson)
        val quietHours = appPreferences.current.toQuietHoursConfig()
        var importedCount = 0

        for (item in payload.tasks) {
            val src = item.task
            val nextReminder = if (src.isCompleted) {
                null
            } else {
                src.nextReminderAtMillis?.takeIf { it > nowMillis }
                    ?: ReminderCalculator.computeInitialReminderAt(
                        scheduledAtMillis = src.scheduledAtMillis?.takeIf { it > nowMillis },
                        repeatIntervalMinutes = src.repeatIntervalMinutes,
                        repeatDaysMask = src.repeatDaysMask,
                        nowMillis = nowMillis,
                        quietHours = quietHours,
                    )
            }
            val newId = taskDao.insert(
                src.copy(
                    id = 0L,
                    nextReminderAtMillis = nextReminder,
                ),
            )
            taskDao.replaceSubtasks(
                newId,
                item.sortedSubtasks.map { it.title to it.isCompleted },
            )
            syncAlarm(src.copy(id = newId, nextReminderAtMillis = nextReminder))
            importedCount++
        }

        for (log in payload.completionLogs) {
            taskDao.insertCompletionLog(log.copy(id = 0L))
        }

        refreshExternalSurfaces()
        return importedCount
    }

    suspend fun refreshExternalSurfaces() {
        val activeItems = taskDao.getActiveTasksWithSubtasksSync()
        notificationHelper.updatePinnedTaskBar(
            enabled = appPreferences.current.persistentTaskBarEnabled,
            activeItems = activeItems,
        )
        onExternalSurfacesInvalidated()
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
