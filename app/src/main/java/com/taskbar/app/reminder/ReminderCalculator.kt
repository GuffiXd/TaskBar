package com.taskbar.app.reminder

/**
 * Pure calculation helper for initial, repeating, snooze, and post-reboot reminder timestamps.
 */
object ReminderCalculator {

    const val MILLIS_PER_MINUTE = 60_000L
    const val DEFAULT_SNOOZE_MINUTES = 10

    /**
     * Computes the initial next reminder timestamp when a task is created or edited.
     *
     * - If [scheduledAtMillis] is provided, it is used as the first trigger (clamped to >= [nowMillis] if
     *   in the past? No: if user picks a future exact time, we use it; if only [repeatIntervalMinutes]
     *   is given without an explicit [scheduledAtMillis], the first reminder fires in
     *   [repeatIntervalMinutes] minutes).
     */
    fun computeInitialReminderAt(
        scheduledAtMillis: Long?,
        repeatIntervalMinutes: Int?,
        nowMillis: Long,
    ): Long? {
        val validInterval = repeatIntervalMinutes?.takeIf { it > 0 }
        return when {
            scheduledAtMillis != null -> scheduledAtMillis
            validInterval != null -> nowMillis + validInterval * MILLIS_PER_MINUTE
            else -> null
        }
    }

    /**
     * Computes the next reminder timestamp right after a reminder fires.
     * Returns null for one-shot reminders so the task shows as already fired.
     */
    fun computeNextAfterFire(
        repeatIntervalMinutes: Int?,
        nowMillis: Long,
    ): Long? {
        val validInterval = repeatIntervalMinutes?.takeIf { it > 0 } ?: return null
        return nowMillis + validInterval * MILLIS_PER_MINUTE
    }

    /**
     * Computes the snooze trigger timestamp from [nowMillis].
     */
    fun computeSnoozeAt(
        snoozeMinutes: Int = DEFAULT_SNOOZE_MINUTES,
        nowMillis: Long,
    ): Long {
        val safeMinutes = snoozeMinutes.coerceAtLeast(1)
        return nowMillis + safeMinutes * MILLIS_PER_MINUTE
    }

    /**
     * Reconciles a stored [nextReminderAtMillis] after a device reboot or app update.
     * If the trigger was missed while offline, schedules it shortly ([nowMillis] + 5s)
     * so the user still receives the overdue reminder instead of losing it silently.
     */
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
