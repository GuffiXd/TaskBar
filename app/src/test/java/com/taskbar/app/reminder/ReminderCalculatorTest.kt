package com.taskbar.app.reminder

import com.taskbar.app.data.WeekdayMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneOffset

class ReminderCalculatorTest {

    private val zone = ZoneOffset.UTC

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return LocalDateTime.of(year, month, day, hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    @Test
    fun `computeInitialReminderAt uses exact scheduled time when provided`() {
        val now = 1_000_000L
        val scheduled = 5_000_000L

        val result = ReminderCalculator.computeInitialReminderAt(
            scheduledAtMillis = scheduled,
            repeatIntervalMinutes = 15,
            nowMillis = now,
        )

        assertEquals(scheduled, result)
    }

    @Test
    fun `computeInitialReminderAt uses interval offset when only repeat interval is provided`() {
        val now = 1_000_000L

        val result = ReminderCalculator.computeInitialReminderAt(
            scheduledAtMillis = null,
            repeatIntervalMinutes = 10,
            nowMillis = now,
            quietHours = QuietHoursConfig(enabled = false),
            zoneId = zone,
        )

        assertEquals(now + 10 * 60_000L, result)
    }

    @Test
    fun `computeInitialReminderAt returns null when no reminder is configured`() {
        val result = ReminderCalculator.computeInitialReminderAt(
            scheduledAtMillis = null,
            repeatIntervalMinutes = null,
            nowMillis = 1_000_000L,
        )

        assertNull(result)
    }

    @Test
    fun `computeNextAfterFire returns null for one-shot reminder`() {
        val result = ReminderCalculator.computeNextAfterFire(
            repeatIntervalMinutes = null,
            nowMillis = 2_000_000L,
        )

        assertNull(result)
    }

    @Test
    fun `computeNextAfterFire schedules next interval for repeating reminder`() {
        val now = 2_000_000L

        val result = ReminderCalculator.computeNextAfterFire(
            repeatIntervalMinutes = 5,
            nowMillis = now,
            quietHours = QuietHoursConfig(enabled = false),
            zoneId = zone,
        )

        assertEquals(now + 5 * 60_000L, result)
    }

    @Test
    fun `computeSnoozeAt adds snooze duration`() {
        val now = 3_000_000L

        val result = ReminderCalculator.computeSnoozeAt(
            snoozeMinutes = 10,
            nowMillis = now,
        )

        assertEquals(now + 10 * 60_000L, result)
    }

    @Test
    fun `reconcileAfterBoot brings missed reminder forward by grace delay`() {
        val now = 4_000_000L

        val result = ReminderCalculator.reconcileAfterBoot(
            storedNextReminderAtMillis = 3_500_000L,
            nowMillis = now,
            missedGraceDelayMillis = 5_000L,
        )

        assertEquals(now + 5_000L, result)
    }

    @Test
    fun `reconcileAfterBoot preserves future reminder timestamp`() {
        val now = 4_000_000L
        val future = 4_500_000L

        val result = ReminderCalculator.reconcileAfterBoot(
            storedNextReminderAtMillis = future,
            nowMillis = now,
        )

        assertEquals(future, result)
    }

    @Test
    fun `adjustForQuietHours shifts overnight late evening trigger to next morning`() {
        val quietHours = QuietHoursConfig(
            enabled = true,
            startMinutesOfDay = 23 * 60,
            endMinutesOfDay = 8 * 60,
        )
        val lateNight = millisAt(2026, 12, 14, 23, 30)
        val expectedMorning = millisAt(2026, 12, 15, 8, 0)

        assertTrue(ReminderCalculator.isWithinQuietHours(lateNight, quietHours, zone))
        assertEquals(expectedMorning, ReminderCalculator.adjustForQuietHours(lateNight, quietHours, zone))
    }

    @Test
    fun `adjustForQuietHours shifts early morning trigger to end of quiet hours same day`() {
        val quietHours = QuietHoursConfig(
            enabled = true,
            startMinutesOfDay = 23 * 60,
            endMinutesOfDay = 8 * 60,
        )
        val earlyMorning = millisAt(2026, 12, 15, 3, 15)
        val expectedMorning = millisAt(2026, 12, 15, 8, 0)

        assertTrue(ReminderCalculator.isWithinQuietHours(earlyMorning, quietHours, zone))
        assertEquals(expectedMorning, ReminderCalculator.adjustForQuietHours(earlyMorning, quietHours, zone))
    }

    @Test
    fun `adjustForQuietHours leaves daytime trigger untouched`() {
        val quietHours = QuietHoursConfig(
            enabled = true,
            startMinutesOfDay = 23 * 60,
            endMinutesOfDay = 8 * 60,
        )
        val daytime = millisAt(2026, 12, 14, 14, 0)

        assertFalse(ReminderCalculator.isWithinQuietHours(daytime, quietHours, zone))
        assertEquals(daytime, ReminderCalculator.adjustForQuietHours(daytime, quietHours, zone))
    }

    @Test
    fun `computeNextWeekdayOccurrence jumps from Friday after time to Monday`() {
        // 2026-12-18 is Friday; 2026-12-21 is Monday
        val anchor = millisAt(2026, 12, 18, 9, 0)
        val fridayAfterAnchor = millisAt(2026, 12, 18, 10, 0)
        val expectedMonday = millisAt(2026, 12, 21, 9, 0)

        val next = ReminderCalculator.computeNextWeekdayOccurrence(
            anchorTimeMillis = anchor,
            repeatDaysMask = WeekdayMask.WEEKDAYS_MASK,
            afterMillis = fridayAfterAnchor,
            zoneId = zone,
        )

        assertEquals(expectedMonday, next)
    }

    @Test
    fun `weekday mask toggle and format work as expected`() {
        var mask = 0
        mask = WeekdayMask.toggle(mask, DayOfWeek.MONDAY)
        mask = WeekdayMask.toggle(mask, DayOfWeek.WEDNESDAY)

        assertEquals("Пн, Ср", WeekdayMask.format(mask))
        assertEquals("По будням", WeekdayMask.format(WeekdayMask.WEEKDAYS_MASK))
        assertEquals("Каждый день", WeekdayMask.format(WeekdayMask.EVERY_DAY_MASK))
    }
}
