package com.taskbar.app.data

import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val tasks: List<TaskWithSubtasks>,
    val completionLogs: List<CompletionLogEntity>,
)

object TaskBackupSerializer {

    private const val FORMAT_VERSION = 1

    fun exportToJson(
        tasks: List<TaskWithSubtasks>,
        completionLogs: List<CompletionLogEntity>,
        exportedAtMillis: Long = System.currentTimeMillis(),
    ): String {
        val root = JSONObject().apply {
            put("version", FORMAT_VERSION)
            put("exportedAtMillis", exportedAtMillis)
            put(
                "tasks",
                JSONArray().apply {
                    tasks.forEach { item ->
                        val t = item.task
                        put(
                            JSONObject().apply {
                                put("title", t.title)
                                put("description", t.description)
                                put("isCompleted", t.isCompleted)
                                if (t.scheduledAtMillis != null) {
                                    put("scheduledAtMillis", t.scheduledAtMillis)
                                }
                                if (t.repeatIntervalMinutes != null) {
                                    put("repeatIntervalMinutes", t.repeatIntervalMinutes)
                                }
                                put("repeatDaysMask", t.repeatDaysMask)
                                if (t.nextReminderAtMillis != null) {
                                    put("nextReminderAtMillis", t.nextReminderAtMillis)
                                }
                                put("createdAtMillis", t.createdAtMillis)
                                if (t.completedAtMillis != null) {
                                    put("completedAtMillis", t.completedAtMillis)
                                }
                                put("priority", t.priority.name)
                                put("category", t.category)
                                put("reminderUrgency", t.reminderUrgency.name)
                                put(
                                    "subtasks",
                                    JSONArray().apply {
                                        item.sortedSubtasks.forEach { sub ->
                                            put(
                                                JSONObject().apply {
                                                    put("title", sub.title)
                                                    put("isCompleted", sub.isCompleted)
                                                    put("sortOrder", sub.sortOrder)
                                                },
                                            )
                                        }
                                    },
                                )
                            },
                        )
                    }
                },
            )
            put(
                "completionLogs",
                JSONArray().apply {
                    completionLogs.forEach { log ->
                        put(
                            JSONObject().apply {
                                put("taskTitle", log.taskTitle)
                                put("category", log.category)
                                put("completedAtMillis", log.completedAtMillis)
                            },
                        )
                    }
                },
            )
        }
        return root.toString(2)
    }

    fun importFromJson(rawJson: String): BackupPayload {
        val root = JSONObject(rawJson)
        val tasksArray = root.optJSONArray("tasks") ?: JSONArray()
        val importedTasks = mutableListOf<TaskWithSubtasks>()

        for (i in 0 until tasksArray.length()) {
            val obj = tasksArray.optJSONObject(i) ?: continue
            val title = obj.optString("title", "").trim()
            if (title.isEmpty()) continue

            val task = TaskEntity(
                title = title,
                description = obj.optString("description", "").trim(),
                isCompleted = obj.optBoolean("isCompleted", false),
                scheduledAtMillis = obj.optLongOrNull("scheduledAtMillis"),
                repeatIntervalMinutes = obj.optIntOrNull("repeatIntervalMinutes"),
                repeatDaysMask = obj.optInt("repeatDaysMask", 0),
                nextReminderAtMillis = obj.optLongOrNull("nextReminderAtMillis"),
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                completedAtMillis = obj.optLongOrNull("completedAtMillis"),
                priority = TaskPriority.fromNameOrDefault(obj.optString("priority")),
                category = obj.optString("category", "").trim(),
                reminderUrgency = ReminderUrgency.fromNameOrDefault(obj.optString("reminderUrgency")),
            )

            val subtasksArray = obj.optJSONArray("subtasks") ?: JSONArray()
            val subtasks = mutableListOf<SubtaskEntity>()
            for (j in 0 until subtasksArray.length()) {
                val subObj = subtasksArray.optJSONObject(j) ?: continue
                val subTitle = subObj.optString("title", "").trim()
                if (subTitle.isEmpty()) continue
                subtasks.add(
                    SubtaskEntity(
                        taskId = 0L,
                        title = subTitle,
                        isCompleted = subObj.optBoolean("isCompleted", false),
                        sortOrder = subObj.optInt("sortOrder", j),
                    ),
                )
            }

            importedTasks.add(TaskWithSubtasks(task = task, subtasks = subtasks))
        }

        val logsArray = root.optJSONArray("completionLogs") ?: JSONArray()
        val importedLogs = mutableListOf<CompletionLogEntity>()
        for (i in 0 until logsArray.length()) {
            val logObj = logsArray.optJSONObject(i) ?: continue
            val logTitle = logObj.optString("taskTitle", "").trim()
            if (logTitle.isEmpty()) continue
            val completedAt = logObj.optLong("completedAtMillis", 0L)
            if (completedAt <= 0L) continue
            importedLogs.add(
                CompletionLogEntity(
                    taskId = null,
                    taskTitle = logTitle,
                    category = logObj.optString("category", "").trim(),
                    completedAtMillis = completedAt,
                ),
            )
        }

        return BackupPayload(tasks = importedTasks, completionLogs = importedLogs)
    }

    private fun JSONObject.optLongOrNull(key: String): Long? {
        return if (has(key) && !isNull(key)) optLong(key) else null
    }

    private fun JSONObject.optIntOrNull(key: String): Int? {
        return if (has(key) && !isNull(key)) optInt(key) else null
    }
}
