package com.taskbar.app.data

import java.time.DayOfWeek

enum class TaskPriority(val label: String, val sortWeight: Int) {
    HIGH("Высокий", 0),
    NORMAL("Обычный", 1),
    LOW("Низкий", 2);

    companion object {
        fun fromNameOrDefault(name: String?): TaskPriority {
            return entries.firstOrNull { it.name == name } ?: NORMAL
        }
    }
}

enum class ReminderUrgency(val label: String, val description: String) {
    QUIET("Тихое", "Без звука и всплывающего баннера"),
    NORMAL("Обычное", "Стандартное уведомление со звуком"),
    URGENT("Усиленное", "Мелодия будильника и усиленная вибрация");

    companion object {
        fun fromNameOrDefault(name: String?): ReminderUrgency {
            return entries.firstOrNull { it.name == name } ?: NORMAL
        }
    }
}

enum class TaskSortOrder(val label: String) {
    PRIORITY_FIRST("Сначала важные"),
    REMINDER_TIME_FIRST("Сначала по времени"),
    CREATED_DESC("Сначала новые"),
}

object TaskCategories {
    val PRESETS = listOf("Работа", "Личное", "Здоровье", "Учёба", "Покупки")
}

object WeekdayMask {
    data class DayItem(val dayOfWeek: DayOfWeek, val shortLabel: String, val bit: Int)

    val ALL_DAYS = listOf(
        DayItem(DayOfWeek.MONDAY, "Пн", 1 shl 0),
        DayItem(DayOfWeek.TUESDAY, "Вт", 1 shl 1),
        DayItem(DayOfWeek.WEDNESDAY, "Ср", 1 shl 2),
        DayItem(DayOfWeek.THURSDAY, "Чт", 1 shl 3),
        DayItem(DayOfWeek.FRIDAY, "Пт", 1 shl 4),
        DayItem(DayOfWeek.SATURDAY, "Сб", 1 shl 5),
        DayItem(DayOfWeek.SUNDAY, "Вс", 1 shl 6),
    )

    const val WEEKDAYS_MASK = 0b0011111
    const val WEEKENDS_MASK = 0b1100000
    const val EVERY_DAY_MASK = 0b1111111

    fun bitFor(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)

    fun contains(mask: Int, dayOfWeek: DayOfWeek): Boolean = (mask and bitFor(dayOfWeek)) != 0

    fun toggle(mask: Int, dayOfWeek: DayOfWeek): Int = mask xor bitFor(dayOfWeek)

    fun format(mask: Int): String {
        val clean = mask and EVERY_DAY_MASK
        return when (clean) {
            0 -> ""
            EVERY_DAY_MASK -> "Каждый день"
            WEEKDAYS_MASK -> "По будням"
            WEEKENDS_MASK -> "По выходным"
            else -> ALL_DAYS.filter { (clean and it.bit) != 0 }.joinToString(", ") { it.shortLabel }
        }
    }
}
