package com.taskbar.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TaskBackupSerializerTest {

    @Test
    fun `export and import round trip preserves tasks, subtasks, and logs`() {
        val tasks = listOf(
            TaskWithSubtasks(
                task = TaskEntity(
                    id = 1,
                    title = "Подготовить отчёт",
                    description = "Квартальные цифры",
                    isCompleted = false,
                    scheduledAtMillis = 1_700_000_000_000L,
                    repeatIntervalMinutes = 15,
                    repeatDaysMask = WeekdayMask.WEEKDAYS_MASK,
                    nextReminderAtMillis = 1_700_000_000_000L,
                    createdAtMillis = 1_699_999_000_000L,
                    priority = TaskPriority.HIGH,
                    category = "Работа",
                    reminderUrgency = ReminderUrgency.URGENT,
                ),
                subtasks = listOf(
                    SubtaskEntity(id = 1, taskId = 1, title = "Собрать данные", isCompleted = true, sortOrder = 0),
                    SubtaskEntity(id = 2, taskId = 1, title = "Отправить письмо", isCompleted = false, sortOrder = 1),
                ),
            ),
        )
        val logs = listOf(
            CompletionLogEntity(
                id = 1,
                taskId = 1,
                taskTitle = "Подготовить отчёт",
                category = "Работа",
                completedAtMillis = 1_699_900_000_000L,
            ),
        )

        val json = TaskBackupSerializer.exportToJson(tasks, logs, exportedAtMillis = 1_700_000_123_000L)
        val restored = TaskBackupSerializer.importFromJson(json)

        assertEquals(1, restored.tasks.size)
        val restoredTask = restored.tasks.first()
        assertEquals("Подготовить отчёт", restoredTask.task.title)
        assertEquals(TaskPriority.HIGH, restoredTask.task.priority)
        assertEquals("Работа", restoredTask.task.category)
        assertEquals(ReminderUrgency.URGENT, restoredTask.task.reminderUrgency)
        assertEquals(WeekdayMask.WEEKDAYS_MASK, restoredTask.task.repeatDaysMask)
        assertEquals(15, restoredTask.task.repeatIntervalMinutes)
        assertEquals(2, restoredTask.subtasks.size)
        assertEquals("Собрать данные", restoredTask.subtasks[0].title)
        assertEquals(true, restoredTask.subtasks[0].isCompleted)
        assertEquals(1, restored.completionLogs.size)
        assertEquals("Подготовить отчёт", restored.completionLogs.first().taskTitle)
    }
}
