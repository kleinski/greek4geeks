package de.kleinski.greek4geeks.data.local.backup

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import de.kleinski.greek4geeks.data.dto.LearningProgressBackupDto
import de.kleinski.greek4geeks.data.dto.ModuleProgressBackupDto
import de.kleinski.greek4geeks.data.dto.toBackupDto
import de.kleinski.greek4geeks.data.local.db.GreekDatabase
import de.kleinski.greek4geeks.data.local.db.ModuleProgressEntity
import de.kleinski.greek4geeks.data.local.settings.RoomSettingsRepository
import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.domain.model.DarkModePreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class LearningBackupManagerTest {
    private lateinit var database: GreekDatabase
    private lateinit var settings: RoomSettingsRepository
    private lateinit var manager: LearningBackupManager
    private val legacySettings = AppSettings(darkMode = DarkModePreference.DARK, hasCompletedOnboarding = true)
    private val oldProgress = ModuleProgressEntity("old-module", 1, 1)
    private val newProgress = ModuleProgressBackupDto("new-module", 2, 2)
    private val importedSettings = AppSettings(darkMode = DarkModePreference.LIGHT, sfxEnabled = false)
    private val backup = LearningProgressBackupDto(
        exportedAt = "2026-01-01T00:00:00Z",
        moduleProgress = listOf(newProgress),
        settings = importedSettings.toBackupDto()
    )

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), GreekDatabase::class.java).build()
        settings = RoomSettingsRepository(database, flowOf(legacySettings))
        manager = LearningBackupManager(database, settings)
        database.progressDao().upsert(oldProgress)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun settingsWriteFailureRollsBackLearningProgress() = runBlocking {
        assertEquals(legacySettings, settings.settings.first())
        database.openHelper.writableDatabase.execSQL(
            """CREATE TRIGGER reject_settings BEFORE INSERT ON app_settings
                BEGIN SELECT RAISE(ABORT, 'settings write failed'); END""".trimIndent()
        )

        assertTrue(manager.importBackup(backup) is LearningBackupImportResult.Error)
        assertEquals(listOf(oldProgress), database.progressDao().getAll())
        assertEquals(legacySettings, settings.settings.first())
    }

    @Test
    fun successfulImportReplacesProgressAndSettingsTogether() = runBlocking {
        assertEquals(LearningBackupImportResult.Success(0, 0, 1, true), manager.importBackup(backup))

        val exported = manager.parseAndPreview(manager.exportBackup().json).getOrThrow().backup
        assertEquals(listOf(newProgress), exported.moduleProgress)
        assertEquals(importedSettings.toBackupDto(), exported.settings)
        val reopenedSettings = RoomSettingsRepository(database, flowOf(legacySettings))
        assertEquals(importedSettings, reopenedSettings.settings.first())
    }

    @Test
    fun backupWithoutSettingsPreservesLegacyPreferences() = runBlocking {
        val result = manager.importBackup(backup.copy(settings = null))

        assertEquals(LearningBackupImportResult.Success(0, 0, 1, false), result)
        assertEquals(legacySettings, settings.settings.first())
    }

    @Test
    fun upgradeFromVersionOnePreservesProgressAndImportsLegacyPreferences() = runBlocking<Unit> {
        val context = RuntimeEnvironment.getApplication()
        val name = "greek4geeks.db"
        val file = context.getDatabasePath(name)
        checkNotNull(file.parentFile).mkdirs()
        val schema = checkNotNull(javaClass.classLoader?.getResourceAsStream("${GreekDatabase::class.java.name}/1.json"))
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { oldDatabase ->
            val entities = schema.getJSONArray("entities")
            for (index in 0 until entities.length()) {
                val entity = entities.getJSONObject(index)
                oldDatabase.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
            }
            val setupQueries = schema.getJSONArray("setupQueries")
            for (index in 0 until setupQueries.length()) {
                oldDatabase.execSQL(setupQueries.getString(index))
            }
            oldDatabase.execSQL("INSERT INTO module_progress VALUES ('old-module', 1, 1)")
            oldDatabase.version = 1
        }

        val migrated = GreekDatabase.create(context)
        try {
            val migratedSettings = RoomSettingsRepository(migrated, flowOf(legacySettings))
            assertEquals(listOf(oldProgress), migrated.progressDao().getAll())
            assertEquals(legacySettings, migratedSettings.settings.first())
        } finally {
            migrated.close()
            context.deleteDatabase(name)
        }
    }
}
