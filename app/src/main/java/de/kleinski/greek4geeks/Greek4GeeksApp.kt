package de.kleinski.greek4geeks

import android.app.Application
import android.content.Context
import de.kleinski.greek4geeks.core.audio.GreekSpeechPlayer
import de.kleinski.greek4geeks.core.audio.SfxPlayer
import de.kleinski.greek4geeks.data.local.assets.AssetContentDataSource
import de.kleinski.greek4geeks.data.local.backup.LearningBackupManager
import de.kleinski.greek4geeks.data.local.db.GreekDatabase
import de.kleinski.greek4geeks.data.local.settings.LegacySettingsDataStore
import de.kleinski.greek4geeks.data.local.settings.RoomSettingsRepository
import de.kleinski.greek4geeks.data.remote.ContentSyncManager
import de.kleinski.greek4geeks.data.repository.ContentRepositoryImpl
import de.kleinski.greek4geeks.data.repository.ProgressRepositoryImpl
import de.kleinski.greek4geeks.data.repository.SrsRepositoryImpl
import de.kleinski.greek4geeks.domain.repository.ContentRepository
import de.kleinski.greek4geeks.domain.repository.ProgressRepository
import de.kleinski.greek4geeks.domain.repository.SettingsRepository
import de.kleinski.greek4geeks.domain.repository.SrsRepository
import de.kleinski.greek4geeks.domain.srs.FsrsScheduler
import de.kleinski.greek4geeks.domain.srs.SrsScheduler
import de.kleinski.greek4geeks.domain.usecase.BuildPracticeSessionUseCase
import de.kleinski.greek4geeks.domain.usecase.QuickDrillGenerator
import de.kleinski.greek4geeks.domain.usecase.RecordExerciseOutcomeUseCase
import de.kleinski.greek4geeks.domain.usecase.SpecialTrainerGenerator

class AppContainer(context: Context) {
    private val database: GreekDatabase = GreekDatabase.create(context)
    private val assetDataSource = AssetContentDataSource(context.assets)
    private val contentSyncManager = ContentSyncManager(context, assetDataSource)

    val contentRepository: ContentRepository = ContentRepositoryImpl(contentSyncManager)
    val srsRepository: SrsRepository = SrsRepositoryImpl(database.srsDao())
    val progressRepository: ProgressRepository = ProgressRepositoryImpl(database.progressDao())
    private val roomSettings = RoomSettingsRepository(database, LegacySettingsDataStore(context).settings)
    val settingsRepository: SettingsRepository = roomSettings
    val learningBackupManager = LearningBackupManager(database, roomSettings)

    val srsScheduler: SrsScheduler = FsrsScheduler()
    val buildPracticeSessionUseCase = BuildPracticeSessionUseCase(contentRepository, srsRepository)
    val recordExerciseOutcomeUseCase = RecordExerciseOutcomeUseCase(srsRepository, srsScheduler)
    val quickDrillGenerator = QuickDrillGenerator()
    val specialTrainerGenerator = SpecialTrainerGenerator(quickDrillGenerator)

    val speechPlayer = GreekSpeechPlayer(context)
    val sfxPlayer = SfxPlayer()
}

class Greek4GeeksApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        container.speechPlayer.shutdown()
        container.sfxPlayer.release()
        super.onTerminate()
    }
}
