package com.taskbar.app.reminder

import com.taskbar.app.data.WeekdayMask
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class QuietHoursConfig(
    val enabled: Boolean = false,
    val startMinutesOfDay: Int = 23 * 60,
    val endMinutesOfDay: Int = 8 * 60,
)

/**
 * Pure calculation helper for initial, repeating, weekday-recurring, quiet-hours,
 * snooze, and post-reboot reminder timestamps.
 */
object ReminderCalculator {

    const val MILLIS_PER_MINUTE = 60_000L
    const val DEFAULT_SNOOZE_MINUTES = 10
    const val SECONDARY_SNOOZE_MINUTES = 60

    fun computeInitialReminderAt(
        scheduledAtMillis: Long?,
        repeatIntervalMinutes: Int?,
        repeatDaysMask: Int = 0,
        nowMillis: Long,
        quietHours: QuietHoursConfig = QuietHoursConfig(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val validInterval = repeatIntervalMinutes?.takeIf { it > 0 }
        val cleanMask = repeatDaysMask and WeekdayMask.EVERY_DAY_MASK

        if (cleanMask != 0) {
            val anchorMillis = scheduledAtMillis ?: nowMillis
            return computeNextWeekdayOccurrence(
                anchorTimeMillis = anchorMillis,
                repeatDaysMask = cleanMask,
                afterMillis = nowMillis,
                zoneId = zoneId,
            )
        }

        return when {
            scheduledAtMillis != null -> scheduledAtMillis
            validInterval != null -> adjustForQuietHours(
                triggerAtMillis = nowMillis + validInterval * MILLIS_PER_MINUTE,
                quietHours = quietHours,
                zoneId = zoneId,
            )
            else -> null
        }
    }

    fun computeNextAfterFire(
        repeatIntervalMinutes: Int?,
        repeatDaysMask: Int = 0,
        scheduledAtMillis: Long? = null,
        nowMillis: Long,
        quietHours: QuietHoursConfig = QuietHoursConfig(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val validInterval = repeatIntervalMinutes?.takeIf { it > 0 }
        if (validInterval != null) {
            return adjustForQuietHours(
                triggerAtMillis = nowMillis + validInterval * MILLIS_PER_MINUTE,
                quietHours = quietHours,
                zoneId = zoneId,
            )
        }

        val cleanMask = repeatDaysMask and WeekdayMask.EVERY_DAY_MASK
        if (cleanMask != 0) {
            val anchor = scheduledAtMillis ?: nowMillis
            return computeNextWeekdayOccurrence(
                anchorTimeMillis = anchor,
                repeatDaysMask = cleanMask,
                afterMillis = nowMillis,
                zoneId = zoneId,
            )
        }

        return null
    }

    fun computeNextWeekdayOccurrence(
        anchorTimeMillis: Long,
        repeatDaysMask: Int,
        afterMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val cleanMask = repeatDaysMask and WeekdayMask.EVERY_DAY_MASK
        if (cleanMask == 0) return null

        val targetTime: LocalTime = Instant.ofEpochMilli(anchorTimeMillis)
            .atZone(zoneId)
            .toLocalTime()
            .withSecond(0)
            .withNano(0)
        val baseDate = Instant.ofEpochMilli(afterMillis).atZone(zoneId).toLocalDate()

        for (offset in 0L..7L) {
            val date = baseDate.plusDays(offset)
            if (WeekdayMask.contains(cleanMask, date.dayOfWeek)) {
                val candidate = LocalDateTime.of(date, targetTime)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
                if (candidate > afterMillis) {
                    return candidate
                }
            }
        }
        return null
    }

    fun isWithinQuietHours(
        epochMillis: Long,
        quietHours: QuietHoursConfig,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        if (!quietHours.enabled || quietHours.startMinutesOfDay == quietHours.endMinutesOfDay) {
            return false
        }
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        val minuteOfDay = zdt.hour * 60 + zdt.minute
        val start = quietHours.startMinutesOfDay.coerceIn(0, 1439)
        val end = quietHours.endMinutesOfDay.coerceIn(0, 1439)

        return if (start < end) {
            minuteOfDay in start until end
        } else {
            minuteOfDay >= start || minuteOfDay < end
        }
    }

    fun adjustForQuietHours(
        triggerAtMillis: Long,
        quietHours: QuietHoursConfig,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        if (!isWithinQuietHours(triggerAtMillis, quietHours, zoneId)) {
            return triggerAtMillis
        }

        val zdt = Instant.ofEpochMilli(triggerAtMillis).atZone(zoneId)
        val minuteOfDay = zdt.hour * 60 + zdt.minute
        val start = quietHours.startMinutesOfDay.coerceIn(0, 1439)
        val end = quietHours.endMinutesOfDay.coerceIn(0, 1439)
        val endTime = LocalTime.of(end / 60, end % 60)

        val targetDate = if (start < end) {
            zdt.toLocalDate()
        } else {
            if (minuteOfDay >= start) zdt.toLocalDate().plusDays(1) else zdt.toLocalDate()
        }

        return LocalDateTime.of(targetDate, endTime)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    fun computeSnoozeAt(
        snoozeMinutes: Int = DEFAULT_SNOOZE_MINUTES,
        nowMillis: Long,
    ): Long {
        val safeMinutes = snoozeMinutes.coerceAtLeast(1)
        return nowMillis + safeMinutes * MILLIS_PER_MINUTE
    }

    fun reconcileAfterBoot(
        storedNextReminderAtMillis: Long?,
        nowMillis: Long,
        missedGraceDelayMillis: Long = 5_000L,
    ): Long? {
        val target = storedNextReminderAtMillis ?: return null
        return if (target <= nowMillis) {
            nowMillis + missedGraceDelayMillis
        } else {
            target
        }
    }
}
