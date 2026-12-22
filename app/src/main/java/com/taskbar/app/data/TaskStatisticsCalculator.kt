package com.taskbar.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class DailyCompletionStat(
    val date: LocalDate,
    val dayShortLabel: String,
    val completedCount: Int,
)

data class CategoryStat(
    val categoryName: String,
    val activeCount: Int,
    val completedCount: Int,
) {
    val totalCount: Int get() = activeCount + completedCount
}

data class HistoryEntry(
    val key: String,
    val taskId: Long?,
    val title: String,
    val category: String,
    val completedAtMillis: Long,
    val canReopen: Boolean,
)

data class TaskStatistics(
    val totalCount: Int = 0,
    val activeCount: Int = 0,
    val completedCount: Int = 0,
    val completedTodayCount: Int = 0,
    val completedLast7DaysCount: Int = 0,
    val completionRatePercent: Int = 0,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val dailyCompletions: List<DailyCompletionStat> = emptyList(),
    val categoryStats: List<CategoryStat> = emptyList(),
    val recentHistory: List<HistoryEntry> = emptyList(),
)

object TaskStatisticsCalculator {

    private val russianLocale = Locale("ru", "RU")

    fun compute(
        items: List<TaskWithSubtasks>,
        completionLogs: List<CompletionLogEntity> = emptyList(),
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): TaskStatistics {
        val tasks = items.map { it.task }
        val totalCount = tasks.size
        val completedTasks = tasks.filter { it.isCompleted }
        val completedCount = completedTasks.size
        val activeCount = totalCount - completedCount
        val completionRatePercent = if (totalCount == 0) 0 else (completedCount * 100) / totalCount

        val completedTaskIds = completedTasks.map { it.id }.toSet()
        val loggedKeys = completionLogs.mapNotNull { log ->
            log.taskId?.let { it to log.completedAtMillis }
        }.toSet()

        val legacyCompletedEntries = completedTasks
            .filter { task ->
                val doneAt = task.completedAtMillis ?: return@filter false
                (task.id to doneAt) !in loggedKeys
            }
            .map { task ->
                HistoryEntry(
                    key = "task_${task.id}",
                    taskId = task.id,
                    title = task.title,
                    category = task.category.trim(),
                    completedAtMillis = task.completedAtMillis ?: task.createdAtMillis,
                    canReopen = true,
                )
            }

        val logEntries = completionLogs.map { log ->
            HistoryEntry(
                key = "log_${log.id}",
                taskId = log.taskId,
                title = log.taskTitle,
                category = log.category.trim(),
                completedAtMillis = log.completedAtMillis,
                canReopen = log.taskId != null && log.taskId in completedTaskIds,
            )
        }

        val allHistory = (logEntries + legacyCompletedEntries)
            .sortedByDescending { it.completedAtMillis }

        val completedDates: Map<LocalDate, Int> = allHistory
            .map { Instant.ofEpochMilli(it.completedAtMillis).atZone(zoneId).toLocalDate() }
            .groupingBy { it }
            .eachCount()

        val completedTodayCount = completedDates[today] ?: 0

        val dailyCompletions = (6L downTo 0L).map { offset ->
            val date = today.minusDays(offset)
            val label = date.dayOfWeek
                .getDisplayName(TextStyle.SHORT, russianLocale)
                .replaceFirstChar { it.uppercase(russianLocale) }
            DailyCompletionStat(
                date = date,
                dayShortLabel = label,
                completedCount = completedDates[date] ?: 0,
            )
        }
        val completedLast7DaysCount = dailyCompletions.sumOf { it.completedCount }

        val activeDates = completedDates.keys
        val currentStreak = computeCurrentStreak(activeDates, today)
        val bestStreak = computeBestStreak(activeDates)

        val categoryStats = tasks
            .groupBy { it.category.trim().ifEmpty { "Без категории" } }
            .map { (name, group) ->
                val done = group.count { it.isCompleted }
                CategoryStat(
                    categoryName = name,
                    activeCount = group.size - done,
                    completedCount = done,
                )
            }
            .sortedWith(compareByDescending<CategoryStat> { it.totalCount }.thenBy { it.categoryName })

        return TaskStatistics(
            totalCount = totalCount,
            activeCount = activeCount,
            completedCount = completedCount,
            completedTodayCount = completedTodayCount,
            completedLast7DaysCount = completedLast7DaysCount,
            completionRatePercent = completionRatePercent,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            dailyCompletions = dailyCompletions,
            categoryStats = categoryStats,
            recentHistory = allHistory,
        )
    }

    private fun computeCurrentStreak(datesWithCompletions: Set<LocalDate>, today: LocalDate): Int {
        if (datesWithCompletions.isEmpty()) return 0
        var cursor = when {
            today in datesWithCompletions -> today
            today.minusDays(1) in datesWithCompletions -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        while (cursor in datesWithCompletions) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    private fun computeBestStreak(datesWithCompletions: Set<LocalDate>): Int {
        if (datesWithCompletions.isEmpty()) return 0
        val sorted = datesWithCompletions.sorted()
        var best = 1
        var current = 1
        for (i in 1 until sorted.size) {
            if (sorted[i - 1].plusDays(1) == sorted[i]) {
                current++
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }
}
