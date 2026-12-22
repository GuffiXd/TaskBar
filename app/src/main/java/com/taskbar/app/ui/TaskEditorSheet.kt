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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.taskbar.app.data.ReminderUrgency
import com.taskbar.app.data.TaskCategories
import com.taskbar.app.data.TaskPriority
import com.taskbar.app.data.TaskWithSubtasks
import com.taskbar.app.data.WeekdayMask
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

private val PRESET_REPEAT_MINUTES = listOf(5, 10, 15, 30, 60)

private data class DraftSubtask(
    val title: String,
    val isCompleted: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    editingItem: TaskWithSubtasks?,
    onDismiss: () -> Unit,
    onSave: (
        existingTaskId: Long?,
        title: String,
        description: String,
        scheduledAtMillis: Long?,
        repeatIntervalMinutes: Int?,
        repeatDaysMask: Int,
        priority: TaskPriority,
        category: String,
        reminderUrgency: ReminderUrgency,
        subtasks: List<Pair<String, Boolean>>,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val zoneId = remember { ZoneId.systemDefault() }
    val editingTask = editingItem?.task

    var title by remember(editingItem) { mutableStateOf(editingTask?.title.orEmpty()) }
    var description by remember(editingItem) { mutableStateOf(editingTask?.description.orEmpty()) }
    var priority by remember(editingItem) {
        mutableStateOf(editingTask?.priority ?: TaskPriority.NORMAL)
    }
    var category by remember(editingItem) {
        mutableStateOf(editingTask?.category.orEmpty())
    }
    var customTagMode by remember(editingItem) {
        val existingCat = editingTask?.category.orEmpty()
        mutableStateOf(existingCat.isNotEmpty() && existingCat !in TaskCategories.PRESETS)
    }

    val draftSubtasks = remember(editingItem) {
        mutableStateListOf<DraftSubtask>().apply {
            editingItem?.sortedSubtasks?.forEach {
                add(DraftSubtask(title = it.title, isCompleted = it.isCompleted))
            }
        }
    }
    var newSubtaskTitle by remember(editingItem) { mutableStateOf("") }

    val initialScheduled = editingTask?.scheduledAtMillis ?: editingTask?.nextReminderAtMillis
    var exactTimeEnabled by remember(editingItem) {
        mutableStateOf(editingTask?.scheduledAtMillis != null && (editingTask.repeatDaysMask == 0))
    }
    var selectedDateTimeMillis by remember(editingItem) {
        mutableLongStateOf(
            initialScheduled ?: (System.currentTimeMillis() + 30 * 60_000L),
        )
    }

    var weekdayMask by remember(editingItem) {
        mutableIntStateOf(editingTask?.repeatDaysMask ?: 0)
    }
    var weekdayRepeatEnabled by remember(editingItem) {
        mutableStateOf((editingTask?.repeatDaysMask ?: 0) != 0)
    }

    var repeatEnabled by remember(editingItem) {
        mutableStateOf((editingTask?.repeatIntervalMinutes ?: 0) > 0)
    }
    var repeatMinutes by remember(editingItem) {
        mutableIntStateOf(editingTask?.repeatIntervalMinutes ?: 10)
    }
    var customRepeatText by remember(editingItem) {
        mutableStateOf((editingTask?.repeatIntervalMinutes ?: 10).toString())
    }
    var reminderUrgency by remember(editingItem) {
        mutableStateOf(editingTask?.reminderUrgency ?: ReminderUrgency.NORMAL)
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    fun appendNewSubtask() {
        val clean = newSubtaskTitle.trim()
        if (clean.isNotEmpty()) {
            draftSubtasks.add(DraftSubtask(title = clean))
            newSubtaskTitle = ""
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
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

            Text("Приоритет", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskPriority.entries.forEach { level ->
                    FilterChip(
                        selected = priority == level,
                        onClick = { priority = level },
                        label = { Text(level.label) },
                    )
                }
            }

            Text("Категория / тег", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = !customTagMode && category.isEmpty(),
                    onClick = {
                        customTagMode = false
                        category = ""
                    },
                    label = { Text("Без тега") },
                )
                TaskCategories.PRESETS.forEach { preset ->
                    FilterChip(
                        selected = !customTagMode && category == preset,
                        onClick = {
                            customTagMode = false
                            category = preset
                        },
                        label = { Text(preset) },
                    )
                }
                FilterChip(
                    selected = customTagMode,
                    onClick = {
                        customTagMode = true
                        if (category in TaskCategories.PRESETS) category = ""
                    },
                    label = { Text("Свой тег") },
                )
            }

            if (customTagMode) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it.take(24) },
                    label = { Text("Название тега") },
                    placeholder = { Text("Например: Проект Х") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            HorizontalDivider()

            Text("Подзадачи (чек-лист)", style = MaterialTheme.typography.titleMedium)
            draftSubtasks.forEachIndexed { index, subtask ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Checkbox(
                        checked = subtask.isCompleted,
                        onCheckedChange = { checked ->
                            draftSubtasks[index] = subtask.copy(isCompleted = checked)
                        },
                    )
                    OutlinedTextField(
                        value = subtask.title,
                        onValueChange = { updatedText ->
                            draftSubtasks[index] = subtask.copy(title = updatedText)
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            if (index > 0) {
                                val moved = draftSubtasks.removeAt(index)
                                draftSubtasks.add(index - 1, moved)
                            }
                        },
                        enabled = index > 0,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowUpward,
                            contentDescription = "Выше",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (index < draftSubtasks.lastIndex) {
                                val moved = draftSubtasks.removeAt(index)
                                draftSubtasks.add(index + 1, moved)
                            }
                        },
                        enabled = index < draftSubtasks.lastIndex,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowDownward,
                            contentDescription = "Ниже",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { draftSubtasks.removeAt(index) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Удалить шаг",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = newSubtaskTitle,
                    onValueChange = { newSubtaskTitle = it },
                    label = { Text("Добавить шаг") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { appendNewSubtask() }),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { appendNewSubtask() },
                    enabled = newSubtaskTitle.isNotBlank(),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Добавить подзадачу")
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
                    Icon(Icons.Outlined.EventRepeat, contentDescription = null)
                    Column {
                        Text(
                            text = "Повтор по дням недели",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Привычка или регулярное расписание",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = weekdayRepeatEnabled,
                    onCheckedChange = { enabled ->
                        weekdayRepeatEnabled = enabled
                        if (enabled) {
                            exactTimeEnabled = false
                            if (weekdayMask == 0) {
                                weekdayMask = WeekdayMask.WEEKDAYS_MASK
                            }
                        } else {
                            weekdayMask = 0
                        }
                    },
                )
            }

            if (weekdayRepeatEnabled) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WeekdayMask.ALL_DAYS.forEach { day ->
                        FilterChip(
                            selected = WeekdayMask.contains(weekdayMask, day.dayOfWeek),
                            onClick = { weekdayMask = WeekdayMask.toggle(weekdayMask, day.dayOfWeek) },
                            label = { Text(day.shortLabel) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickTimeChip(label = "Будни") {
                        weekdayMask = WeekdayMask.WEEKDAYS_MASK
                    }
                    QuickTimeChip(label = "Каждый день") {
                        weekdayMask = WeekdayMask.EVERY_DAY_MASK
                    }
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        Icon(Icons.Outlined.AccessTime, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(DateTimeFormatters.formatTimeOnly(selectedDateTimeMillis, zoneId))
                    }
                }
                Text(
                    text = "После отметки «Выполнено» задача запишется в статистику и автоматически перенесётся на следующий день по расписанию.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (!weekdayRepeatEnabled) {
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

                val explanation = if (exactTimeEnabled || weekdayRepeatEnabled) {
                    "Напоминания будут повторяться каждые $repeatMinutes мин после наступления времени задачи (с учётом тихих часов)."
                } else {
                    "Первое уведомление придёт через $repeatMinutes мин и будет повторяться каждые $repeatMinutes мин до выполнения."
                }
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (exactTimeEnabled || repeatEnabled || (weekdayRepeatEnabled && weekdayMask != 0)) {
                HorizontalDivider()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                    Text("Важность уведомления", style = MaterialTheme.typography.titleMedium)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderUrgency.entries.forEach { level ->
                        FilterChip(
                            selected = reminderUrgency == level,
                            onClick = { reminderUrgency = level },
                            label = { Text(level.label) },
                        )
                    }
                }

                Text(
                    text = reminderUrgency.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(4.dp))

            val isValidRepeat = !repeatEnabled || (customRepeatText.toIntOrNull()?.let { it > 0 } == true)
            val isValidWeekdays = !weekdayRepeatEnabled || weekdayMask != 0
            val canSave = title.isNotBlank() && isValidRepeat && isValidWeekdays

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
                        appendNewSubtask()
                        val finalDaysMask = if (weekdayRepeatEnabled) weekdayMask else 0
                        val finalScheduledAt = when {
                            finalDaysMask != 0 -> selectedDateTimeMillis
                            exactTimeEnabled -> selectedDateTimeMillis
                            else -> null
                        }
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
                            finalDaysMask,
                            priority,
                            category,
                            reminderUrgency,
                            draftSubtasks
                                .map { it.title.trim() to it.isCompleted }
                                .filter { it.first.isNotEmpty() },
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
