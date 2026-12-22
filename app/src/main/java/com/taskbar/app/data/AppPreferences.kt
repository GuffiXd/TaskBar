package com.taskbar.app.data

import android.content.Context
import com.taskbar.app.reminder.QuietHoursConfig
import com.taskbar.app.reminder.ReminderCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettingsState(
    val persistentTaskBarEnabled: Boolean = true,
    val defaultSnoozeMinutes: Int = ReminderCalculator.DEFAULT_SNOOZE_MINUTES,
    val quietHoursEnabled: Boolean = false,
    val quietStartMinutes: Int = 23 * 60,
    val quietEndMinutes: Int = 8 * 60,
) {
    fun toQuietHoursConfig(): QuietHoursConfig = QuietHoursConfig(
        enabled = quietHoursEnabled,
        startMinutesOfDay = quietStartMinutes,
        endMinutesOfDay = quietEndMinutes,
    )
}

class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readState())
    val settings: StateFlow<AppSettingsState> = _settings.asStateFlow()

    val current: AppSettingsState
        get() = _settings.value

    private fun readState(): AppSettingsState {
        return AppSettingsState(
            persistentTaskBarEnabled = prefs.getBoolean(KEY_PERSISTENT_TASKBAR, true),
            defaultSnoozeMinutes = prefs.getInt(
                KEY_DEFAULT_SNOOZE_MINUTES,
                ReminderCalculator.DEFAULT_SNOOZE_MINUTES,
            ).coerceIn(1, 240),
            quietHoursEnabled = prefs.getBoolean(KEY_QUIET_HOURS_ENABLED, false),
            quietStartMinutes = prefs.getInt(KEY_QUIET_START_MINUTES, 23 * 60).coerceIn(0, 1439),
            quietEndMinutes = prefs.getInt(KEY_QUIET_END_MINUTES, 8 * 60).coerceIn(0, 1439),
        )
    }

    fun setPersistentTaskBarEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PERSISTENT_TASKBAR, enabled).apply()
        _settings.value = readState()
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        val safe = minutes.coerceIn(1, 240)
        prefs.edit().putInt(KEY_DEFAULT_SNOOZE_MINUTES, safe).apply()
        _settings.value = readState()
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_QUIET_HOURS_ENABLED, enabled).apply()
        _settings.value = readState()
    }

    fun setQuietHoursRange(startMinutes: Int, endMinutes: Int) {
        prefs.edit()
            .putInt(KEY_QUIET_START_MINUTES, startMinutes.coerceIn(0, 1439))
            .putInt(KEY_QUIET_END_MINUTES, endMinutes.coerceIn(0, 1439))
            .apply()
        _settings.value = readState()
    }

    companion object {
        private const val PREFS_NAME = "taskbar_preferences"
        private const val KEY_PERSISTENT_TASKBAR = "persistent_taskbar_enabled"
        private const val KEY_DEFAULT_SNOOZE_MINUTES = "default_snooze_minutes"
        private const val KEY_QUIET_HOURS_ENABLED = "quiet_hours_enabled"
        private const val KEY_QUIET_START_MINUTES = "quiet_start_minutes"
        private const val KEY_QUIET_END_MINUTES = "quiet_end_minutes"
    }
}
