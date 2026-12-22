package com.taskbar.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taskbar.app.ui.TaskListScreen
import com.taskbar.app.ui.TaskViewModel
import com.taskbar.app.ui.theme.TaskBarTheme
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val viewModel: TaskViewModel by viewModels {
        val app = application as TaskBarApplication
        TaskViewModel.Factory(app.taskRepository, app.appPreferences)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleLaunchIntent(intent)

        val app = application as TaskBarApplication

        setContent {
            TaskBarTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                var hasNotificationPermission by remember {
                    mutableStateOf(app.notificationHelper.hasNotificationPermission())
                }
                var canScheduleExactAlarms by remember {
                    mutableStateOf(app.reminderScheduler.canScheduleExactAlarms())
                }
                var isIgnoringBatteryOptimizations by remember {
                    mutableStateOf(checkIgnoringBatteryOptimizations())
                }
                var openSettingsOnNotificationClick by remember { mutableStateOf(false) }
                var externalStatusMessage by remember { mutableStateOf<String?>(null) }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    hasNotificationPermission = granted || app.notificationHelper.hasNotificationPermission()
                    if (!hasNotificationPermission &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                    ) {
                        openSettingsOnNotificationClick = true
                    }
                }

                val exportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/json"),
                ) { uri ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    viewModel.exportBackupJson { json ->
                        val ok = runCatching {
                            contentResolver.openOutputStream(uri)?.use { stream ->
                                stream.write(json.toByteArray(Charsets.UTF_8))
                            }
                        }.isSuccess
                        externalStatusMessage = if (ok) {
                            "Резервная копия сохранена"
                        } else {
                            "Не удалось сохранить файл"
                        }
                    }
                }

                val importLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    val rawJson = runCatching {
                        contentResolver.openInputStream(uri)?.use { stream ->
                            stream.readBytes().toString(Charsets.UTF_8)
                        }
                    }.getOrNull()

                    if (rawJson.isNullOrBlank()) {
                        externalStatusMessage = "Не удалось прочитать выбранный файл"
                        return@rememberLauncherForActivityResult
                    }

                    viewModel.importBackupJson(rawJson) { result ->
                        externalStatusMessage = result.fold(
                            onSuccess = { count -> "Импортировано задач: $count" },
                            onFailure = { "Файл не похож на корректный JSON-бэкап TaskBar" },
                        )
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasNotificationPermission = app.notificationHelper.hasNotificationPermission()
                            canScheduleExactAlarms = app.reminderScheduler.canScheduleExactAlarms()
                            isIgnoringBatteryOptimizations = checkIgnoringBatteryOptimizations()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                TaskListScreen(
                    uiState = uiState,
                    needsNotificationPermission = !hasNotificationPermission,
                    needsExactAlarmPermission = !canScheduleExactAlarms,
                    isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                    externalStatusMessage = externalStatusMessage,
                    onExternalStatusShown = { externalStatusMessage = null },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !openSettingsOnNotificationClick
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openAppNotificationSettings()
                        }
                    },
                    onRequestExactAlarmPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:$packageName")
                            }
                            startActivity(intent)
                        }
                    },
                    onOpenBatterySettings = {
                        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        startActivity(intent)
                    },
                    onSelectTab = viewModel::selectTab,
                    onSelectFilter = viewModel::selectFilter,
                    onSelectCategory = viewModel::selectCategory,
                    onSelectPriority = viewModel::selectPriority,
                    onSelectSortOrder = viewModel::selectSortOrder,
                    onSearchActiveChange = viewModel::setSearchActive,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onAddTaskClick = viewModel::openNewTaskEditor,
                    onEditTaskClick = viewModel::openEditTaskEditor,
                    onToggleTaskCompleted = viewModel::toggleTaskCompleted,
                    onReopenHistoryEntry = viewModel::reopenHistoryEntry,
                    onToggleSubtaskCompleted = viewModel::toggleSubtaskCompleted,
                    onDeleteTask = viewModel::deleteTask,
                    onClearCompletedTasks = viewModel::clearCompletedTasks,
                    onUndoDelete = viewModel::undoLastDelete,
                    onDismissEditor = viewModel::closeEditor,
                    onSaveTask = viewModel::saveTask,
                    onPersistentTaskBarChange = viewModel::setPersistentTaskBarEnabled,
                    onDefaultSnoozeChange = viewModel::setDefaultSnoozeMinutes,
                    onQuietHoursEnabledChange = viewModel::setQuietHoursEnabled,
                    onQuietHoursRangeChange = viewModel::setQuietHoursRange,
                    onExportJsonClick = {
                        exportLauncher.launch("taskbar-backup-${LocalDate.now()}.json")
                    },
                    onImportJsonClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_NEW_TASK, false) == true) {
            viewModel.openNewTaskEditor()
            intent.removeExtra(EXTRA_OPEN_NEW_TASK)
        }
    }

    private fun checkIgnoringBatteryOptimizations(): Boolean {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return powerManager.isIgnoringBatteryOptimizations(packageName)
    }

    private fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        startActivity(intent)
    }

    companion object {
        const val EXTRA_OPEN_NEW_TASK = "extra_open_new_task"
    }
}
