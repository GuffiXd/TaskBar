package com.taskbar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.taskbar.app.data.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

private val PRESET_REPEAT_MINUTES = listOf(5, 10, 15, 30, 60)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    editingTask: TaskEntity?,
    onDismiss: () -> Unit,
    onSave: (
        existingTaskId: Long?,
        title: String,
        description: String,
        scheduledAtMillis: Long?,
        repeatIntervalMinutes: Int?,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val zoneId = remember { ZoneId.systemDefault() }

    var title by remember(editingTask) { mutableStateOf(editingTask?.title.orEmpty()) }
    var description by remember(editingTask) { mutableStateOf(editingTask?.description.orEmpty()) }

    val initialScheduled = editingTask?.scheduledAtMillis ?: editingTask?.nextReminderAtMillis
    var exactTimeEnabled by remember(editingTask) {
        mutableStateOf(editingTask?.scheduledAtMillis != null)
    }
    var selectedDateTimeMillis by remember(editingTask) {
        mutableLongStateOf(
            initialScheduled ?: (System.currentTimeMillis() + 30 * 60_000L),
        )
    }

    var repeatEnabled by remember(editingTask) {
        mutableStateOf((editingTask?.repeatIntervalMinutes ?: 0) > 0)
    }
    var repeatMinutes by remember(editingTask) {
        mutableIntStateOf(editingTask?.repeatIntervalMinutes ?: 10)
    }
    var customRepeatText by remember(editingTask) {
        mutableStateOf((editingTask?.repeatIntervalMinutes ?: 10).toString())
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (editingTask == null) "Новая задача" else "Редактировать задачу",
                style = MaterialTheme.typography.titleLarge,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Название задачи") },
                placeholder = { Text("Например: Выпить воды или отправить отчёт") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Заметка (необязательно)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.AccessTime, contentDescription = null)
                    Column {
                        Text(
                            text = "В заданное время",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Точный push в выбранные дату и час",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = exactTimeEnabled,
                    onCheckedChange = { exactTimeEnabled = it },
                )
            }

            if (exactTimeEnabled) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QuickTimeChip(label = "+15 мин") {
                        selectedDateTimeMillis = System.currentTimeMillis() + 15 * 60_000L
                    }
                    QuickTimeChip(label = "+1 час") {
                        selectedDateTimeMillis = System.currentTimeMillis() + 60 * 60_000L
                    }
                    QuickTimeChip(label = "Завтра 09:00") {
                        val tomorrowMorning = LocalDate.now(zoneId)
                            .plusDays(1)
                            .atTime(9, 0)
                            .atZone(zoneId)
                            .toInstant()
                            .toEpochMilli()
                        selectedDateTimeMillis = tomorrowMorning
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(DateTimeFormatters.formatDateOnly(selectedDateTimeMillis, zoneId))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.AccessTime, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(DateTimeFormatters.formatTimeOnly(selectedDateTimeMillis, zoneId))
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Repeat, contentDescription = null)
                    Column {
                        Text(
                            text = "Повторять до выполнения",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Настойчивые напоминания каждые N минут",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = repeatEnabled,
                    onCheckedChange = { repeatEnabled = it },
                )
            }

            if (repeatEnabled) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PRESET_REPEAT_MINUTES.forEach { preset ->
                        FilterChip(
                            selected = repeatMinutes == preset,
                            onClick = {
                                repeatMinutes = preset
                                customRepeatText = preset.toString()
                            },
                            label = { Text("$preset мин") },
                        )
                    }
                }

                OutlinedTextField(
                    value = customRepeatText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(4)
                        customRepeatText = digits
                        digits.toIntOrNull()?.takeIf { it > 0 }?.let { repeatMinutes = it }
                    },
                    label = { Text("Интервал в минутах") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )

                val explanation = if (exactTimeEnabled) {
                    "Первое уведомление придёт в ${DateTimeFormatters.formatDateTime(selectedDateTimeMillis, zoneId)}, а затем будет повторяться каждые $repeatMinutes мин, пока задача не будет выполнена."
                } else {
                    "Первое уведомление придёт через $repeatMinutes мин и будет повторяться каждые $repeatMinutes мин, пока задача не будет выполнена."
                }
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(4.dp))

            val isValidRepeat = !repeatEnabled || (customRepeatText.toIntOrNull()?.let { it > 0 } == true)
            val canSave = title.isNotBlank() && isValidRepeat

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Отмена")
                }
                Button(
                    onClick = {
                        val finalScheduledAt = if (exactTimeEnabled) selectedDateTimeMillis else null
                        val finalRepeat = if (repeatEnabled) {
                            customRepeatText.toIntOrNull()?.takeIf { it > 0 } ?: repeatMinutes
                        } else {
                            null
                        }
                        onSave(
                            editingTask?.id,
                            title,
                            description,
                            finalScheduledAt,
                            finalRepeat,
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Сохранить")
                }
            }
        }
    }

    if (showDatePicker) {
        val currentLocalDate = Instant.ofEpochMilli(selectedDateTimeMillis)
            .atZone(zoneId)
            .toLocalDate()
        val initialUtcMillis = currentLocalDate
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { pickedUtcMillis ->
                            val pickedDate = Instant.ofEpochMilli(pickedUtcMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            val currentTime = Instant.ofEpochMilli(selectedDateTimeMillis)
                                .atZone(zoneId)
                                .toLocalTime()
                            selectedDateTimeMillis = LocalDateTime.of(pickedDate, currentTime)
                                .atZone(zoneId)
                                .toInstant()
                                .toEpochMilli()
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Готово")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Отмена")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val currentDateTime = Instant.ofEpochMilli(selectedDateTimeMillis)
            .atZone(zoneId)
            .toLocalDateTime()
        val timePickerState = rememberTimePickerState(
            initialHour = currentDateTime.hour,
            initialMinute = currentDateTime.minute,
            is24Hour = true,
        )

        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Выберите время") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updatedTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        selectedDateTimeMillis = LocalDateTime.of(
                            currentDateTime.toLocalDate(),
                            updatedTime,
                        ).atZone(zoneId).toInstant().toEpochMilli()
                        showTimePicker = false
                    },
                ) {
                    Text("Готово")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Отмена")
                }
            },
        )
    }
}

@Composable
private fun QuickTimeChip(
    label: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(label) },
    )
}
