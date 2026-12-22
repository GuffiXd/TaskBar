package com.taskbar.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.taskbar.app.R
import com.taskbar.app.data.TaskDatabase
import com.taskbar.app.data.TaskPriority
import com.taskbar.app.data.TaskWithSubtasks
import com.taskbar.app.reminder.ReminderReceiver
import com.taskbar.app.ui.DateTimeFormatters
import kotlinx.coroutines.runBlocking

class TaskWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return TaskWidgetRemoteViewsFactory(applicationContext)
    }
}

private class TaskWidgetRemoteViewsFactory(
    private val context: Context,
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<TaskWithSubtasks> = emptyList()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        items = runBlocking {
            TaskDatabase.getInstance(context)
                .taskDao()
                .getActiveTasksWithSubtasksSync()
        }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = items.getOrNull(position) ?: return loadingView
        val task = item.task

        val views = RemoteViews(context.packageName, R.layout.widget_task_item)
        views.setTextViewText(R.id.widget_item_title, task.title)

        val priorityColor = when (task.priority) {
            TaskPriority.HIGH -> Color.parseColor("#DC2626")
            TaskPriority.NORMAL -> Color.parseColor("#2563EB")
            TaskPriority.LOW -> Color.parseColor("#94A3B8")
        }
        views.setTextColor(R.id.widget_item_priority, priorityColor)

        val metaParts = buildList {
            task.nextReminderAtMillis?.let { add(DateTimeFormatters.formatDateTime(it)) }
            task.category.takeIf { it.isNotBlank() }?.let { add(it) }
            if (item.subtasks.isNotEmpty()) {
                val done = item.subtasks.count { it.isCompleted }
                add("$done/${item.subtasks.size}")
            }
        }
        if (metaParts.isEmpty()) {
            views.setViewVisibility(R.id.widget_item_meta, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_item_meta, View.VISIBLE)
            views.setTextViewText(R.id.widget_item_meta, metaParts.joinToString(" • "))
        }

        val fillInIntent = Intent().apply {
            putExtra(ReminderReceiver.EXTRA_TASK_ID, task.id)
        }
        views.setOnClickFillInIntent(R.id.widget_item_done, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_task_item).apply {
            setTextViewText(R.id.widget_item_title, "Загрузка...")
            setViewVisibility(R.id.widget_item_meta, View.GONE)
        }
    }

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = items.getOrNull(position)?.task?.id ?: position.toLong()

    override fun hasStableIds(): Boolean = true
}
