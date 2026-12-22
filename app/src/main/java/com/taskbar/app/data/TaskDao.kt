package com.taskbar.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Transaction
    @Query(
        """
        SELECT * FROM tasks
        ORDER BY
            isCompleted ASC,
            CASE priority
                WHEN 'HIGH' THEN 0
                WHEN 'NORMAL' THEN 1
                ELSE 2
            END ASC,
            CASE WHEN nextReminderAtMillis IS NULL THEN 1 ELSE 0 END ASC,
            nextReminderAtMillis ASC,
            createdAtMillis DESC
        """
    )
    fun observeTasksWithSubtasks(): Flow<List<TaskWithSubtasks>>

    @Transaction
    @Query("SELECT * FROM tasks ORDER BY createdAtMillis ASC")
    suspend fun getAllTasksWithSubtasksSync(): List<TaskWithSubtasks>

    @Transaction
    @Query(
        """
        SELECT * FROM tasks
        WHERE isCompleted = 0
        ORDER BY
            CASE priority
                WHEN 'HIGH' THEN 0
                WHEN 'NORMAL' THEN 1
                ELSE 2
            END ASC,
            CASE WHEN nextReminderAtMillis IS NULL THEN 1 ELSE 0 END ASC,
            nextReminderAtMillis ASC,
            createdAtMillis DESC
        """
    )
    suspend fun getActiveTasksWithSubtasksSync(): List<TaskWithSubtasks>

    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun getById(taskId: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND nextReminderAtMillis IS NOT NULL")
    suspend fun getActiveTasksWithReminders(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE isCompleted = 1")
    suspend fun deleteCompletedTasks()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubtasks(subtasks: List<SubtaskEntity>)

    @Query("DELETE FROM subtasks WHERE taskId = :taskId")
    suspend fun deleteSubtasksForTask(taskId: Long)

    @Query("UPDATE subtasks SET isCompleted = :completed WHERE id = :subtaskId")
    suspend fun setSubtaskCompleted(subtaskId: Long, completed: Boolean)

    @Transaction
    suspend fun replaceSubtasks(taskId: Long, subtaskTitles: List<Pair<String, Boolean>>) {
        deleteSubtasksForTask(taskId)
        val entities = subtaskTitles
            .mapNotNull { (rawTitle, done) ->
                val clean = rawTitle.trim()
                if (clean.isEmpty()) null else clean to done
            }
            .mapIndexed { index, (cleanTitle, done) ->
                SubtaskEntity(
                    taskId = taskId,
                    title = cleanTitle,
                    isCompleted = done,
                    sortOrder = index,
                )
            }
        if (entities.isNotEmpty()) {
            insertSubtasks(entities)
        }
    }

    @Query("SELECT * FROM completion_logs ORDER BY completedAtMillis DESC")
    fun observeCompletionLogs(): Flow<List<CompletionLogEntity>>

    @Query("SELECT * FROM completion_logs ORDER BY completedAtMillis DESC")
    suspend fun getAllCompletionLogsSync(): List<CompletionLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletionLog(log: CompletionLogEntity): Long

    @Query("DELETE FROM completion_logs")
    suspend fun deleteAllCompletionLogs()
}
