package com.taskbar.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class TaskStatisticsCalculatorTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 14)

    private fun epochOn(date: LocalDate, hour: Int = 12): Long {
        return date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    }

    @Test
    fun `compute calculates daily counts, streaks, and category stats`() {
        val items = listOf(
            TaskWithSubtasks(
                task = TaskEntity(
                    id = 1,
                    title = "A",
                    isCompleted = true,
                    category = "Работа",
                    completedAtMillis = epochOn(today),
                ),
            ),
            TaskWithSubtasks(
                task = TaskEntity(
                    id = 2,
                    title = "B",
                    isCompleted = true,
                    category = "Работа",
                    completedAtMillis = epochOn(today.minusDays(1)),
                ),
            ),
            TaskWithSubtasks(
                task = TaskEntity(
                    id = 3,
                    title = "C",
                    isCompleted = true,
                    category = "Личное",
                    completedAtMillis = epochOn(today.minusDays(2)),
                ),
            ),
            TaskWithSubtasks(
                task = TaskEntity(
                    id = 4,
                    title = "D",
                    isCompleted = true,
                    category = "Личное",
                    completedAtMillis = epochOn(today.minusDays(4)),
                ),
            ),
            TaskWithSubtasks(
                task = TaskEntity(
                    id = 5,
                    title = "E",
                    isCompleted = false,
                    category = "Работа",
                ),
            ),
        )

        val stats = TaskStatisticsCalculator.compute(
            items = items,
            completionLogs = emptyList(),
            today = today,
            zoneId = zone,
        )

        assertEquals(5, stats.totalCount)
        assertEquals(1, stats.activeCount)
        assertEquals(4, stats.completedCount)
        assertEquals(1, stats.completedTodayCount)
        assertEquals(4, stats.completedLast7DaysCount)
        assertEquals(80, stats.completionRatePercent)
        assertEquals(3, stats.currentStreakDays)
        assertEquals(3, stats.bestStreakDays)
        assertEquals(7, stats.dailyCompletions.size)
        assertEquals(1, stats.dailyCompletions.last().completedCount)
        assertEquals("Работа", stats.categoryStats.first().categoryName)
        assertEquals(2, stats.categoryStats.first().completedCount)
        assertEquals(1, stats.categoryStats.first().activeCount)
    }

    @Test
    fun `compute includes recurring completion logs even when recurring task stays active`() {
        val items = listOf(
            TaskWithSubtasks(
                task = TaskEntity(
                    id = 10,
                    title = "Зарядка",
                    isCompleted = false,
                    repeatDaysMask = WeekdayMask.EVERY_DAY_MASK,
                    category = "Здоровье",
                ),
            ),
        )
        val logs = listOf(
            CompletionLogEntity(id = 1, taskId = 10, taskTitle = "Зарядка", category = "Здоровье", completedAtMillis = epochOn(today)),
            CompletionLogEntity(id = 2, taskId = 10, taskTitle = "Зарядка", category = "Здоровье", completedAtMillis = epochOn(today.minusDays(1))),
        )

        val stats = TaskStatisticsCalculator.compute(
            items = items,
            completionLogs = logs,
            today = today,
            zoneId = zone,
        )

        assertEquals(1, stats.completedTodayCount)
        assertEquals(2, stats.completedLast7DaysCount)
        assertEquals(2, stats.currentStreakDays)
        assertEquals(2, stats.recentHistory.size)
    }

    @Test
    fun `compute preserves yesterday streak when nothing completed today yet`() {
        val items = listOf(
            TaskWithSubtasks(
                task = TaskEntity(
                    id = 1,
                    title = "Yesterday 1",
                    isCompleted = true,
                    completedAtMillis = epochOn(today.minusDays(1)),
                ),
            ),
            TaskWithSubtasks(
                task = TaskEntity(
                    id = 2,
                    title = "Yesterday 2",
                    isCompleted = true,
                    completedAtMillis = epochOn(today.minusDays(2)),
                ),
            ),
        )

        val stats = TaskStatisticsCalculator.compute(items, today = today, zoneId = zone)

        assertEquals(0, stats.completedTodayCount)
        assertEquals(2, stats.currentStreakDays)
        assertEquals(2, stats.bestStreakDays)
    }

    @Test
    fun `compute handles empty task list`() {
        val stats = TaskStatisticsCalculator.compute(emptyList(), today = today, zoneId = zone)

        assertEquals(0, stats.totalCount)
        assertEquals(0, stats.completionRatePercent)
        assertEquals(0, stats.currentStreakDays)
        assertEquals(7, stats.dailyCompletions.size)
    }
}
