package com.taskbar.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderCalculatorTest {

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
}
