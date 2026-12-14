package com.taskbar.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeFormatters {
    private val russianLocale = Locale("ru", "RU")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", russianLocale)
    private val dateFormatter = DateTimeFormatter.ofPattern("d MMM", russianLocale)

    fun formatDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), zoneId)
        val today = LocalDate.now(zoneId)
        val dateLabel = when (dateTime.toLocalDate()) {
            today -> "Сегодня"
            today.plusDays(1) -> "Завтра"
            else -> dateTime.format(dateFormatter)
        }
        return "$dateLabel, ${dateTime.format(timeFormatter)}"
    }

    fun formatDateOnly(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
        val today = LocalDate.now(zoneId)
        return when (date) {
            today -> "Сегодня"
            today.plusDays(1) -> "Завтра"
            else -> date.format(dateFormatter)
        }
    }

    fun formatTimeOnly(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), zoneId)
        return dateTime.format(timeFormatter)
    }
}
