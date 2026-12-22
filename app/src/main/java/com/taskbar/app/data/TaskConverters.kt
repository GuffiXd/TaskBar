package com.taskbar.app.data

import androidx.room.TypeConverter

class TaskConverters {

    @TypeConverter
    fun fromPriority(priority: TaskPriority): String = priority.name

    @TypeConverter
    fun toPriority(value: String?): TaskPriority = TaskPriority.fromNameOrDefault(value)

    @TypeConverter
    fun fromUrgency(urgency: ReminderUrgency): String = urgency.name

    @TypeConverter
    fun toUrgency(value: String?): ReminderUrgency = ReminderUrgency.fromNameOrDefault(value)
}
