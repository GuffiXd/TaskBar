package com.taskbar.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.taskbar.app.data.TaskEntity
import com.taskbar.app.data.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TaskFilter(val label: String) {
    ACTIVE("Активные"),
    COMPLETED("Выполненные"),
    ALL("Все"),
}

data class TaskListUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val activeCount: Int = 0,
    val completedCount: Int = 0,
    val selectedFilter: TaskFilter = TaskFilter.ACTIVE,
    val isEditorOpen: Boolean = false,
    val editingTask: TaskEntity? = null,
)

class TaskViewModel(
    private val repository: TaskRepository,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(TaskFilter.ACTIVE)
    private val editorState = MutableStateFlow<Pair<Boolean, TaskEntity?>>(false to null)

    val uiState: StateFlow<TaskListUiState> = combine(
        repository.observeAllTasks(),
        selectedFilter,
        editorState,
    ) { allTasks, filter, (isOpen, editing) ->
        val activeCount = allTasks.count { !it.isCompleted }
        val completedCount = allTasks.size - activeCount
        val filtered = when (filter) {
            TaskFilter.ACTIVE -> allTasks.filter { !it.isCompleted }
            TaskFilter.COMPLETED -> allTasks.filter { it.isCompleted }
            TaskFilter.ALL -> allTasks
        }
        TaskListUiState(
            tasks = filtered,
            activeCount = activeCount,
            completedCount = completedCount,
            selectedFilter = filter,
            isEditorOpen = isOpen,
            editingTask = editing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TaskListUiState(),
    )

    fun selectFilter(filter: TaskFilter) {
        selectedFilter.value = filter
    }

    fun openNewTaskEditor() {
        editorState.value = true to null
    }

    fun openEditTaskEditor(task: TaskEntity) {
        editorState.value = true to task
    }

    fun closeEditor() {
        editorState.value = false to null
    }

    fun saveTask(
        existingTaskId: Long?,
        title: String,
        description: String,
        scheduledAtMillis: Long?,
        repeatIntervalMinutes: Int?,
    ) {
        viewModelScope.launch {
            repository.saveTask(
                existingTaskId = existingTaskId,
                title = title,
                description = description,
                scheduledAtMillis = scheduledAtMillis,
                repeatIntervalMinutes = repeatIntervalMinutes,
            )
            closeEditor()
        }
    }

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            repository.setTaskCompleted(task.id, completed = !task.isCompleted)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
        }
    }

    class Factory(
        private val repository: TaskRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TaskViewModel::class.java)) {
                return TaskViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
