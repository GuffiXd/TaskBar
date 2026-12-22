package com.taskbar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.taskbar.app.data.AppSettingsState
import java.util.Locale

private val SNOOZE_OPTIONS = listOf(5, 10, 15, 30, 60)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettingsState,
    isIgnoringBatteryOptimizations: Boolean,
    onPersistentTaskBarChange: (Boolean) -> Unit,
    onDefaultSnoozeChange: (Int) -> Unit,
    onQuietHoursEnabledChange: (Boolean) -> Unit,
    onQuietHoursRangeChange: (Int, Int) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onExportJsonClick: () -> Unit,
    onImportJsonClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickingStartTime by remember { mutableStateOf(false) }
    var pickingEndTime by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Notifications, contentDescription = null)
                        Column {
                            Text(
                                text = "Закреплённый таск-бар в шторке",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Постоянное уведомление с активными задачами и кнопкой выполнения",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = settings.persistentTaskBarEnabled,
                        onCheckedChange = onPersistentTaskBarChange,
                    )
                }
            }
        }

        item {
            SettingsCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Outlined.Snooze, contentDescription = null)
                    Column {
                        Text(
                            text = "Отсрочка по умолчанию (Snooze)",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Основная кнопка отсрочки в push-уведомлении (вторая кнопка: на 1 час)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SNOOZE_OPTIONS.forEach { minutes ->
                        FilterChip(
                            selected = settings.defaultSnoozeMinutes == minutes,
                            onClick = { onDefaultSnoozeChange(minutes) },
                            label = { Text("$minutes мин") },
                        )
                    }
                }
            }
        }

        item {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Bedtime, contentDescription = null)
                        Column {
                            Text(
                                text = "Тихие часы",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Пауза для интервальных повторов («каждые N минут») ночью",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = settings.quietHoursEnabled,
                        onCheckedChange = onQuietHoursEnabledChange,
                    )
                }

                if (settings.quietHoursEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { pickingStartTime = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("С ${formatMinutesOfDay(settings.quietStartMinutes)}")
                        }
                        OutlinedButton(
                            onClick = { pickingEndTime = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("До ${formatMinutesOfDay(settings.quietEndMinutes)}")
                        }
                    }
                }
            }
        }

        item {
            SettingsCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Outlined.BatterySaver, contentDescription = null)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Работа в фоне и батарея",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (isIgnoringBatteryOptimizations) {
                                "Ограничения отключены — будильники работают максимально надёжно."
                            } else {
                                "Ограничения батареи активны. Для надёжной доставки напоминаний разрешите работу без ограничений."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isIgnoringBatteryOptimizations) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Настройки оптимизации батареи")
                }
            }
        }

        item {
            SettingsCard {
                Text(
                    text = "Резервное копирование (JSON)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Экспортируйте задачи, чек-листы и историю в файл или загрузите их на новом устройстве.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onExportJsonClick,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Upload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Экспорт")
                    }
                    OutlinedButton(
                        onClick = onImportJsonClick,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Импорт")
                    }
                }
            }
        }
    }

    if (pickingStartTime) {
        MinutesOfDayPickerDialog(
            title = "Начало тихих часов",
            initialMinutes = settings.quietStartMinutes,
            onDismiss = { pickingStartTime = false },
            onConfirm = { newStart ->
                onQuietHoursRangeChange(newStart, settings.quietEndMinutes)
                pickingStartTime = false
            },
        )
    }

    if (pickingEndTime) {
        MinutesOfDayPickerDialog(
            title = "Конец тихих часов",
            initialMinutes = settings.quietEndMinutes,
            onDismiss = { pickingEndTime = false },
            onConfirm = { newEnd ->
                onQuietHoursRangeChange(settings.quietStartMinutes, newEnd)
                pickingEndTime = false
            },
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MinutesOfDayPickerDialog(
    title: String,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = initialMinutes / 60,
        initialMinute = initialMinutes % 60,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(state.hour * 60 + state.minute) },
            ) {
                Text("Готово")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        },
    )
}

private fun formatMinutesOfDay(minutes: Int): String {
    val h = (minutes / 60).coerceIn(0, 23)
    val m = (minutes % 60).coerceIn(0, 59)
    return String.format(Locale.US, "%02d:%02d", h, m)
}
