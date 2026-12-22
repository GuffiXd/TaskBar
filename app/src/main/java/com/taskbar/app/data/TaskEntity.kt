package com.taskbar.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val isCompleted: Boolean = false,
    val scheduledAtMillis: Long? = null,
    val repeatIntervalMinutes: Int? = null,
    val repeatDaysMask: Int = 0,
    val nextReminderAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long? = null,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val category: String = "",
    val reminderUrgency: ReminderUrgency = ReminderUrgency.NORMAL,
)
