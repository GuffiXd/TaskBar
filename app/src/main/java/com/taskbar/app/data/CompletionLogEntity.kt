package com.taskbar.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "completion_logs",
    indices = [Index(value = ["completedAtMillis"])],
)
data class CompletionLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val taskId: Long?,
    val taskTitle: String,
    val category: String = "",
    val completedAtMillis: Long,
)
