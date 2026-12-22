package com.taskbar.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.taskbar.app.data.AppPreferences
import com.taskbar.app.data.AppSettingsState
import com.taskbar.app.data.HistoryEntry
import com.taskbar.app.data.ReminderUrgency
import com.taskbar.app.data.SubtaskEntity
import com.taskbar.app.data.TaskPriority
import com.taskbar.app.data.TaskRepository
import com.taskbar.app.data.TaskSortOrder
import com.taskbar.app.data.TaskStatistics
import com.taskbar.app.data.TaskStatisticsCalculator
import com.taskbar.app.data.TaskWithSubtasks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    TASKS("Задачи"),
    STATS("Статистика"),
    SETTINGS("Настройки"),
}

enum class TaskFilter(val label: String) {
    ACTIVE("Активные"),
    COMPLETED("Выполненные"),
    ALL("Все"),
}

private data class FilterCriteria(
    val selectedTab: AppTab = AppTab.TASKS,
    val selectedFilter: TaskFilter = TaskFilter.ACTIVE,
    val selectedCategory: String? = null,
    val selectedPriority: TaskPriority? = null,
    val sortOrder: TaskSortOrder = TaskSortOrder.PRIORITY_FIRST,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
)

private data class EditorState(
    val isOpen: Boolean = false,
    val editingTask: TaskWithSubtasks? = null,
)

data class TaskListUiState(
    val selectedTab: AppTab = AppTab.TASKS,
    val tasks: List<TaskWithSubtasks> = emptyList(),
    val availableCategories: List<String> = emptyList(),
    val activeCount: Int = 0,
    val completedCount: Int = 0,
    val selectedFilter: TaskFilter = TaskFilter.ACTIVE,
    val selectedCategory: String? = null,
    val selectedPriority: TaskPriority? = null,
    val sortOrder: TaskSortOrder = TaskSortOrder.PRIORITY_FIRST,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isEditorOpen: Boolean = false,
    val editingTask: TaskWithSubtasks? = null,
    val statistics: TaskStatistics = TaskStatistics(),
    val settings: AppSettingsState = AppSettingsState(),
)

class TaskViewModel(
    private val repository: TaskRepository,
    private val appPreferences: AppPreferences,
) : ViewModel() {

    private val filterCriteria = MutableStateFlow(FilterCriteria())
    private val editorState = MutableStateFlow(EditorState())
    private var lastDeletedSnapshot: TaskWithSubtasks? = null

    val uiState: StateFlow<TaskListUiState> = combine(
        repository.observeTasksWithSubtasks(),
        repository.observeCompletionLogs(),
        appPreferences.settings,
        filterCriteria,
        editorState,
    ) { allItems, completionLogs, settings, criteria, editor ->
        val activeCount = allItems.count { !it.task.isCompleted }
        val completedCount = allItems.size - activeCount
        val availableCategories = allItems
            .map { it.task.category.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        val query = criteria.searchQuery.trim().lowercase()
        val filtered = allItems
            .filter { item ->
                val matchesStatus = when (criteria.selectedFilter) {
                    TaskFilter.ACTIVE -> !item.task.isCompleted
                    TaskFilter.COMPLETED -> item.task.isCompleted
                    TaskFilter.ALL -> true
                }
                val matchesCategory = criteria.selectedCategory == null ||
                    item.task.category.equals(criteria.selectedCategory, ignoreCase = true)
                val matchesPriority = criteria.selectedPriority == null ||
                    item.task.priority == criteria.selectedPriority
                val matchesSearch = query.isEmpty() ||
                    item.task.title.lowercase().contains(query) ||
                    item.task.description.lowercase().contains(query) ||
                    item.task.category.lowercase().contains(query) ||
                    item.sortedSubtasks.any { it.title.lowercase().contains(query) }

                matchesStatus && matchesCategory && matchesPriority && matchesSearch
            }
            .sortedWith(comparatorFor(criteria.sortOrder))

        TaskListUiState(
            selectedTab = criteria.selectedTab,
            tasks = filtered,
            availableCategories = availableCategories,
            activeCount = activeCount,
            completedCount = completedCount,
            selectedFilter = criteria.selectedFilter,
            selectedCategory = criteria.selectedCategory,
            selectedPriority = criteria.selectedPriority,
            sortOrder = criteria.sortOrder,
            searchQuery = criteria.searchQuery,
            isSearchActive = criteria.isSearchActive,
            isEditorOpen = editor.isOpen,
            editingTask = editor.editingTask,
            statistics = TaskStatisticsCalculator.compute(
                items = allItems,
                completionLogs = completionLogs,
            ),
            settings = settings,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TaskListUiState(),
    )

    private fun comparatorFor(sortOrder: TaskSortOrder): Comparator<TaskWithSubtasks> {
        return when (sortOrder) {
            TaskSortOrder.PRIORITY_FIRST -> compareBy<TaskWithSubtasks>(
                { it.task.isCompleted },
                { it.task.priority.sortWeight },
                { it.task.nextReminderAtMillis ?: Long.MAX_VALUE },
                { -it.task.createdAtMillis },
            )
            TaskSortOrder.REMINDER_TIME_FIRST -> compareBy<TaskWithSubtasks>(
                { it.task.isCompleted },
                { it.task.nextReminderAtMillis ?: Long.MAX_VALUE },
                { it.task.priority.sortWeight },
                { -it.task.createdAtMillis },
            )
            TaskSortOrder.CREATED_DESC -> compareBy<TaskWithSubtasks>(
                { it.task.isCompleted },
                { -it.task.createdAtMillis },
            )
        }
    }

    fun selectTab(tab: AppTab) {
        filterCriteria.value = filterCriteria.value.copy(selectedTab = tab)
    }

    fun selectFilter(filter: TaskFilter) {
        filterCriteria.value = filterCriteria.value.copy(selectedFilter = filter)
    }

    fun selectCategory(category: String?) {
        val current = filterCriteria.value.selectedCategory
        val next = if (current == category) null else category
        filterCriteria.value = filterCriteria.value.copy(selectedCategory = next)
    }

    fun selectPriority(priority: TaskPriority?) {
        val current = filterCriteria.value.selectedPriority
        val next = if (current == priority) null else priority
        filterCriteria.value = filterCriteria.value.copy(selectedPriority = next)
    }

    fun selectSortOrder(sortOrder: TaskSortOrder) {
        filterCriteria.value = filterCriteria.value.copy(sortOrder = sortOrder)
    }

    fun setSearchActive(active: Boolean) {
        filterCriteria.value = filterCriteria.value.copy(
            isSearchActive = active,
            searchQuery = if (active) filterCriteria.value.searchQuery else "",
        )
    }

    fun updateSearchQuery(query: String) {
        filterCriteria.value = filterCriteria.value.copy(searchQuery = query)
    }

    fun openNewTaskEditor() {
        filterCriteria.value = filterCriteria.value.copy(selectedTab = AppTab.TASKS)
        editorState.value = EditorState(isOpen = true, editingTask = null)
    }

    fun openEditTaskEditor(item: TaskWithSubtasks) {
        editorState.value = EditorState(isOpen = true, editingTask = item)
    }

    fun closeEditor() {
        editorState.value = EditorState(isOpen = false, editingTask = null)
    }

    fun saveTask(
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
    ) {
        viewModelScope.launch {
            repository.saveTask(
                existingTaskId = existingTaskId,
                title = title,
                description = description,
                scheduledAtMillis = scheduledAtMillis,
                repeatIntervalMinutes = repeatIntervalMinutes,
                repeatDaysMask = repeatDaysMask,
                priority = priority,
                category = category,
                reminderUrgency = reminderUrgency,
                subtasks = subtasks,
            )
            closeEditor()
        }
    }

    fun toggleTaskCompleted(item: TaskWithSubtasks) {
        viewModelScope.launch {
            repository.setTaskCompleted(item.task.id, completed = !item.task.isCompleted)
        }
    }

    fun reopenHistoryEntry(entry: HistoryEntry) {
        val taskId = entry.taskId ?: return
        if (!entry.canReopen) return
        viewModelScope.launch {
            repository.setTaskCompleted(taskId, completed = false)
        }
    }

    fun toggleSubtaskCompleted(subtask: SubtaskEntity) {
        viewModelScope.launch {
            repository.toggleSubtaskCompleted(subtask)
        }
    }

    fun deleteTask(item: TaskWithSubtasks) {
        lastDeletedSnapshot = item
        viewModelScope.launch {
            repository.deleteTask(item)
        }
    }

    fun clearCompletedTasks() {
        viewModelScope.launch {
            repository.deleteCompletedTasks()
        }
    }

    fun undoLastDelete() {
        val snapshot = lastDeletedSnapshot ?: return
        lastDeletedSnapshot = null
        viewModelScope.launch {
            repository.restoreTask(snapshot)
        }
    }

    fun setPersistentTaskBarEnabled(enabled: Boolean) {
        appPreferences.setPersistentTaskBarEnabled(enabled)
        viewModelScope.launch {
            repository.refreshExternalSurfaces()
        }
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        appPreferences.setDefaultSnoozeMinutes(minutes)
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        appPreferences.setQuietHoursEnabled(enabled)
    }

    fun setQuietHoursRange(startMinutes: Int, endMinutes: Int) {
        appPreferences.setQuietHoursRange(startMinutes, endMinutes)
    }

    fun exportBackupJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            onReady(json)
        }
    }

    fun importBackupJson(rawJson: String, onResult: (Result<Int>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching { repository.importBackupJson(rawJson) }
            onResult(result)
        }
    }

    class Factory(
        private val repository: TaskRepository,
        private val appPreferences: AppPreferences,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TaskViewModel::class.java)) {
                return TaskViewModel(repository, appPreferences) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
