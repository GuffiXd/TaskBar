package com.taskbar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.taskbar.app.data.HistoryEntry
import com.taskbar.app.data.ReminderUrgency
import com.taskbar.app.data.SubtaskEntity
import com.taskbar.app.data.TaskPriority
import com.taskbar.app.data.TaskSortOrder
import com.taskbar.app.data.TaskWithSubtasks
import com.taskbar.app.data.WeekdayMask
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    uiState: TaskListUiState,
    needsNotificationPermission: Boolean,
    needsExactAlarmPermission: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    externalStatusMessage: String?,
    onExternalStatusShown: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onSelectTab: (AppTab) -> Unit,
    onSelectFilter: (TaskFilter) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onSelectPriority: (TaskPriority?) -> Unit,
    onSelectSortOrder: (TaskSortOrder) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddTaskClick: () -> Unit,
    onEditTaskClick: (TaskWithSubtasks) -> Unit,
    onToggleTaskCompleted: (TaskWithSubtasks) -> Unit,
    onReopenHistoryEntry: (HistoryEntry) -> Unit,
    onToggleSubtaskCompleted: (SubtaskEntity) -> Unit,
    onDeleteTask: (TaskWithSubtasks) -> Unit,
    onClearCompletedTasks: () -> Unit,
    onUndoDelete: () -> Unit,
    onDismissEditor: () -> Unit,
    onSaveTask: (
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
    onPersistentTaskBarChange: (Boolean) -> Unit,
    onDefaultSnoozeChange: (Int) -> Unit,
    onQuietHoursEnabledChange: (Boolean) -> Unit,
    onQuietHoursRangeChange: (Int, Int) -> Unit,
    onExportJsonClick: () -> Unit,
    onImportJsonClick: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val expandedCards = remember { mutableStateMapOf<Long, Boolean>() }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var confirmClearCompleted by remember { mutableStateOf(false) }

    LaunchedEffect(externalStatusMessage) {
        if (externalStatusMessage != null) {
            snackbarHostState.showSnackbar(externalStatusMessage)
            onExternalStatusShown()
        }
    }

    fun handleDeleteWithUndo(item: TaskWithSubtasks) {
        onDeleteTask(item)
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Задача «${item.task.title}» удалена",
                actionLabel = "Отменить",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                onUndoDelete()
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (uiState.selectedTab == AppTab.TASKS && uiState.isSearchActive) {
                TopAppBar(
                    title = {
                        TextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Поиск по задачам и тегам...") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    actions = {
                        IconButton(onClick = { onSearchActiveChange(false) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Закрыть поиск")
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = when (uiState.selectedTab) {
                                    AppTab.TASKS -> "TaskBar"
                                    AppTab.STATS -> "Статистика"
                                    AppTab.SETTINGS -> "Настройки"
                                },
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = "Активных: ${uiState.activeCount} • Выполнено: ${uiState.completedCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        if (uiState.selectedTab == AppTab.TASKS) {
                            if (uiState.selectedFilter == TaskFilter.COMPLETED && uiState.completedCount > 0) {
                                IconButton(onClick = { confirmClearCompleted = true }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteSweep,
                                        contentDescription = "Очистить выполненные",
                                    )
                                }
                            }
                            Box {
                                IconButton(onClick = { sortMenuExpanded = true }) {
                                    Icon(
                                        imageVector = Icons.Outlined.SwapVert,
                                        contentDescription = "Сортировка",
                                    )
                                }
                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false },
                                ) {
                                    TaskSortOrder.entries.forEach { order ->
                                        DropdownMenuItem(
                                            text = {
                                                val prefix = if (uiState.sortOrder == order) "✓ " else ""
                                                Text("$prefix${order.label}")
                                            },
                                            onClick = {
                                                onSelectSortOrder(order)
                                                sortMenuExpanded = false
                                            },
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { onSearchActiveChange(true) }) {
                                Icon(Icons.Outlined.Search, contentDescription = "Поиск")
                            }
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (uiState.selectedTab == AppTab.TASKS) {
                FloatingActionButton(onClick = onAddTaskClick) {
                    Icon(Icons.Filled.Add, contentDescription = "Новая задача")
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = uiState.selectedTab == AppTab.TASKS,
                    onClick = { onSelectTab(AppTab.TASKS) },
                    icon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) },
                    label = { Text(AppTab.TASKS.label) },
                )
                NavigationBarItem(
                    selected = uiState.selectedTab == AppTab.STATS,
                    onClick = { onSelectTab(AppTab.STATS) },
                    icon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                    label = { Text(AppTab.STATS.label) },
                )
                NavigationBarItem(
                    selected = uiState.selectedTab == AppTab.SETTINGS,
                    onClick = { onSelectTab(AppTab.SETTINGS) },
                    icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                    label = { Text(AppTab.SETTINGS.label) },
                )
            }
        },
    ) { innerPadding ->
        when (uiState.selectedTab) {
            AppTab.STATS -> StatisticsScreen(
                statistics = uiState.statistics,
                onReopenEntry = onReopenHistoryEntry,
                modifier = Modifier.padding(innerPadding),
            )

            AppTab.SETTINGS -> SettingsScreen(
                settings = uiState.settings,
                isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                onPersistentTaskBarChange = onPersistentTaskBarChange,
                onDefaultSnoozeChange = onDefaultSnoozeChange,
                onQuietHoursEnabledChange = onQuietHoursEnabledChange,
                onQuietHoursRangeChange = onQuietHoursRangeChange,
                onOpenBatterySettings = onOpenBatterySettings,
                onExportJsonClick = onExportJsonClick,
                onImportJsonClick = onImportJsonClick,
                modifier = Modifier.padding(innerPadding),
            )

            AppTab.TASKS -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (needsNotificationPermission) {
                        PermissionBanner(
                            text = "Разрешите уведомления, чтобы получать напоминания о задачах.",
                            actionLabel = "Разрешить",
                            onActionClick = onRequestNotificationPermission,
                        )
                    }

                    if (needsExactAlarmPermission) {
                        PermissionBanner(
                            text = "Разрешите точные будильники в настройках, чтобы напоминания приходили минута в минуту.",
                            actionLabel = "Настройки",
                            onActionClick = onRequestExactAlarmPermission,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TaskFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = uiState.selectedFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                label = { Text(filter.label) },
                            )
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = uiState.selectedPriority == TaskPriority.HIGH,
                                onClick = { onSelectPriority(TaskPriority.HIGH) },
                                label = { Text("Высокий приоритет") },
                            )
                        }
                        if (uiState.availableCategories.isNotEmpty()) {
                            item {
                                FilterChip(
                                    selected = uiState.selectedCategory == null,
                                    onClick = { onSelectCategory(null) },
                                    label = { Text("Все теги") },
                                )
                            }
                            items(uiState.availableCategories) { category ->
                                FilterChip(
                                    selected = uiState.selectedCategory == category,
                                    onClick = { onSelectCategory(category) },
                                    label = { Text(category) },
                                )
                            }
                        }
                    }

                    if (uiState.tasks.isEmpty()) {
                        EmptyTasksPlaceholder(
                            filter = uiState.selectedFilter,
                            hasActiveFilters = uiState.searchQuery.isNotBlank() ||
                                uiState.selectedCategory != null ||
                                uiState.selectedPriority != null,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 88.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = uiState.tasks,
                                key = { it.task.id },
                            ) { item ->
                                val isExpanded = expandedCards[item.task.id] ?: false
                                SwipeableTaskCard(
                                    item = item,
                                    isExpanded = isExpanded,
                                    onToggleExpand = {
                                        expandedCards[item.task.id] = !isExpanded
                                    },
                                    onClick = { onEditTaskClick(item) },
                                    onToggleCompleted = { onToggleTaskCompleted(item) },
                                    onToggleSubtask = onToggleSubtaskCompleted,
                                    onDelete = { handleDeleteWithUndo(item) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClearCompleted) {
        AlertDialog(
            onDismissRequest = { confirmClearCompleted = false },
            title = { Text("Очистить выполненные?") },
            text = { Text("Все завершённые задачи (${uiState.completedCount}) будут удалены из списка. Статистика выполнения сохранится.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearCompletedTasks()
                        confirmClearCompleted = false
                    },
                ) {
                    Text("Очистить")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCompleted = false }) {
                    Text("Отмена")
                }
            },
        )
    }

    if (uiState.isEditorOpen) {
        TaskEditorSheet(
            editingItem = uiState.editingTask,
            onDismiss = onDismissEditor,
            onSave = onSaveTask,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTaskCard(
    item: TaskWithSubtasks,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onClick: () -> Unit,
    onToggleCompleted: () -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onDelete: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onToggleCompleted()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onDelete()
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bgColor = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Color(0xFF16A34A)
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error
                SwipeToDismissBoxValue.Settled -> Color.Transparent
            }
            val alignment = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                else -> Alignment.CenterEnd
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.medium)
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = alignment,
            ) {
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Icon(
                        imageVector = Icons.Outlined.Done,
                        contentDescription = "Выполнить",
                        tint = Color.White,
                    )
                    SwipeToDismissBoxValue.EndToStart -> Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Удалить",
                        tint = Color.White,
                    )
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
        },
    ) {
        TaskCard(
            item = item,
            isExpanded = isExpanded,
            onToggleExpand = onToggleExpand,
            onClick = onClick,
            onToggleCompleted = onToggleCompleted,
            onToggleSubtask = onToggleSubtask,
            onDelete = onDelete,
        )
    }
}

@Composable
private fun PermissionBanner(
    text: String,
    actionLabel: String,
    onActionClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onActionClick) {
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskCard(
    item: TaskWithSubtasks,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onClick: () -> Unit,
    onToggleCompleted: () -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onDelete: () -> Unit,
) {
    val task = item.task
    val subtasks = item.sortedSubtasks

    val containerColor = if (task.isCompleted) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    val priorityColor = when (task.priority) {
        TaskPriority.HIGH -> Color(0xFFDC2626)
        TaskPriority.NORMAL -> MaterialTheme.colorScheme.primary
        TaskPriority.LOW -> MaterialTheme.colorScheme.outline
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (task.isCompleted) 0.dp else 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, start = 4.dp)
                    .width(4.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (task.isCompleted) MaterialTheme.colorScheme.outlineVariant else priorityColor),
            )

            Checkbox(
                checked = task.isCompleted,
                onCheckedChange = { onToggleCompleted() },
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                    color = if (task.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (task.category.isNotBlank()) {
                        MetaPill(
                            text = task.category,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }

                    if (task.priority != TaskPriority.NORMAL) {
                        MetaPill(
                            text = task.priority.label,
                            containerColor = priorityColor.copy(alpha = 0.14f),
                            contentColor = priorityColor,
                        )
                    }

                    if (!task.isCompleted) {
                        task.nextReminderAtMillis?.let { nextMillis ->
                            val reminderIcon = when (task.reminderUrgency) {
                                ReminderUrgency.URGENT -> Icons.Outlined.Alarm
                                ReminderUrgency.QUIET -> Icons.Outlined.NotificationsOff
                                ReminderUrgency.NORMAL -> Icons.Outlined.AccessTime
                            }
                            ReminderBadge(
                                icon = reminderIcon,
                                text = DateTimeFormatters.formatDateTime(nextMillis),
                                tint = if (task.reminderUrgency == ReminderUrgency.URGENT) {
                                    Color(0xFFDC2626)
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }

                        if (task.repeatDaysMask != 0) {
                            ReminderBadge(
                                icon = Icons.Outlined.EventRepeat,
                                text = WeekdayMask.format(task.repeatDaysMask),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }

                        task.repeatIntervalMinutes?.takeIf { it > 0 }?.let { minutes ->
                            ReminderBadge(
                                icon = Icons.Outlined.Repeat,
                                text = "Каждые $minutes мин",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                if (subtasks.isNotEmpty()) {
                    val doneSubtasks = subtasks.count { it.isCompleted }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onToggleExpand)
                            .padding(vertical = 2.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Checklist,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Чек-лист: $doneSubtasks/${subtasks.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    if (isExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            subtasks.forEach { subtask ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleSubtask(subtask) },
                                ) {
                                    Checkbox(
                                        checked = subtask.isCompleted,
                                        onCheckedChange = { onToggleSubtask(subtask) },
                                        modifier = Modifier.size(32.dp),
                                    )
                                    Text(
                                        text = subtask.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        textDecoration = if (subtask.isCompleted) {
                                            TextDecoration.LineThrough
                                        } else {
                                            null
                                        },
                                        color = if (subtask.isCompleted) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Удалить задачу",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MetaPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ReminderBadge(
    icon: ImageVector,
    text: String,
    tint: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
    }
}

@Composable
private fun EmptyTasksPlaceholder(
    filter: TaskFilter,
    hasActiveFilters: Boolean,
    modifier: Modifier = Modifier,
) {
    val message = if (hasActiveFilters) {
        "По текущему фильтру или поиску ничего не найдено."
    } else {
        when (filter) {
            TaskFilter.ACTIVE -> "Нет активных задач.\nНажмите «+», чтобы добавить задачу и настроить напоминания."
            TaskFilter.COMPLETED -> "Пока нет выполненных задач."
            TaskFilter.ALL -> "Список задач пуст.\nНажмите «+», чтобы создать первую задачу."
        }
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.TaskAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                modifier = Modifier.size(56.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
