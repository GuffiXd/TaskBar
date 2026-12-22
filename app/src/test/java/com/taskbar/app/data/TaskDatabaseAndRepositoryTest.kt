package com.taskbar.app.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.taskbar.app.reminder.NotificationHelper
import com.taskbar.app.reminder.ReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class TaskDatabaseAndRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: TaskDatabase
    private lateinit var repository: TaskRepository
    private lateinit var appPreferences: AppPreferences

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, TaskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        appPreferences = AppPreferences(context)
        repository = TaskRepository(
            taskDao = database.taskDao(),
            reminderScheduler = ReminderScheduler(context),
            notificationHelper = NotificationHelper(context),
            appPreferences = appPreferences,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `saveTask, complete recurring weekday task, and clear completed work end to end`() = runBlocking {
        val now = 1_765_700_000_000L
        repository.saveTask(
            existingTaskId = null,
            title = "Ежедневная зарядка",
            description = "Утром",
            scheduledAtMillis = now + 60_000L,
            repeatIntervalMinutes = null,
            repeatDaysMask = WeekdayMask.EVERY_DAY_MASK,
            priority = TaskPriority.HIGH,
            category = "Здоровье",
            reminderUrgency = ReminderUrgency.URGENT,
            subtasks = listOf("Разминка" to true, "Планка" to false),
            nowMillis = now,
        )

        val savedList = repository.observeTasksWithSubtasks().first()
        assertEquals(1, savedList.size)
        val saved = savedList.first()
        assertEquals(2, saved.sortedSubtasks.size)

        // Completing a weekday-recurring task logs completion, resets subtasks, and advances schedule.
        repository.setTaskCompleted(saved.task.id, completed = true, nowMillis = now + 120_000L)

        val afterComplete = repository.observeTasksWithSubtasks().first().first()
        assertFalse(afterComplete.task.isCompleted)
        assertTrue((afterComplete.task.nextReminderAtMillis ?: 0L) > now + 120_000L)
        assertTrue(afterComplete.sortedSubtasks.all { !it.isCompleted })

        val logs = repository.observeCompletionLogs().first()
        assertEquals(1, logs.size)
        assertEquals("Ежедневная зарядка", logs.first().taskTitle)

        // Save and complete a one-shot task, then clear completed tasks.
        repository.saveTask(
            existingTaskId = null,
            title = "Разовая покупка",
            description = "",
            scheduledAtMillis = null,
            repeatIntervalMinutes = null,
            repeatDaysMask = 0,
            priority = TaskPriority.LOW,
            category = "Покупки",
            reminderUrgency = ReminderUrgency.NORMAL,
            subtasks = emptyList(),
            nowMillis = now,
        )
        val oneShot = repository.observeTasksWithSubtasks().first().first { it.task.title == "Разовая покупка" }
        repository.setTaskCompleted(oneShot.task.id, completed = true, nowMillis = now + 200_000L)

        repository.deleteCompletedTasks()
        val remainingTitles = repository.observeTasksWithSubtasks().first().map { it.task.title }
        assertEquals(listOf("Ежедневная зарядка"), remainingTitles)
    }

    @Test
    fun `export and import backup restores tasks and subtasks`() = runBlocking {
        repository.saveTask(
            existingTaskId = null,
            title = "Бэкап-тест",
            description = "Проверка JSON",
            scheduledAtMillis = null,
            repeatIntervalMinutes = 30,
            repeatDaysMask = 0,
            priority = TaskPriority.HIGH,
            category = "Работа",
            reminderUrgency = ReminderUrgency.QUIET,
            subtasks = listOf("Шаг 1" to false),
        )

        val json = repository.exportBackupJson()
        database.clearAllTables()
        assertTrue(repository.observeTasksWithSubtasks().first().isEmpty())

        val imported = repository.importBackupJson(json)
        assertEquals(1, imported)
        val restored = repository.observeTasksWithSubtasks().first().first()
        assertEquals("Бэкап-тест", restored.task.title)
        assertEquals(1, restored.sortedSubtasks.size)
        assertEquals(ReminderUrgency.QUIET, restored.task.reminderUrgency)
    }

    @Test
    fun `room migrations 1 to 2 to 3 preserve existing tasks`() {
        val dbFile = File(context.cacheDir, "migration_test.db").apply { delete() }
        val openHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS tasks (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                title TEXT NOT NULL,
                                description TEXT NOT NULL,
                                isCompleted INTEGER NOT NULL,
                                scheduledAtMillis INTEGER,
                                repeatIntervalMinutes INTEGER,
                                nextReminderAtMillis INTEGER,
                                createdAtMillis INTEGER NOT NULL,
                                completedAtMillis INTEGER
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            "INSERT INTO tasks (id, title, description, isCompleted, createdAtMillis) VALUES (1, 'Старая задача', 'Из v1', 0, 1000)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        openHelper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, TaskDatabase::class.java, dbFile.absolutePath)
            .addMigrations(TaskDatabase.MIGRATION_1_2, TaskDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val loaded = migratedDb.taskDao().getById(1L)
            assertNotNull(loaded)
            assertEquals("Старая задача", loaded?.title)
            assertEquals(TaskPriority.NORMAL, loaded?.priority)
            assertEquals(ReminderUrgency.NORMAL, loaded?.reminderUrgency)
            assertEquals(0, loaded?.repeatDaysMask)
        }

        migratedDb.close()
        dbFile.delete()
    }
}
