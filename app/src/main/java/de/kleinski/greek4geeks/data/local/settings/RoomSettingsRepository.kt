package de.kleinski.greek4geeks.data.local.settings

import androidx.room.withTransaction
import de.kleinski.greek4geeks.data.local.db.AppSettingsEntity
import de.kleinski.greek4geeks.data.local.db.GreekDatabase
import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.domain.model.DarkModePreference
import de.kleinski.greek4geeks.domain.model.ThemeSource
import de.kleinski.greek4geeks.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

internal class RoomSettingsRepository(
    private val database: GreekDatabase,
    private val legacySettings: Flow<AppSettings>
) : SettingsRepository {
    private val dao = database.appSettingsDao()

    override val settings: Flow<AppSettings> = flow {
        initialize()
        emitAll(dao.observe().map { it.toDomain() })
    }

    // The DAO inserts only if no settings row exists, including concurrent first use.
    suspend fun initialize() {
        if (dao.get() == null) {
            dao.initialize(legacySettings.first().toEntity())
        }
    }

    suspend fun read(): AppSettings = checkNotNull(dao.get()).toDomain()

    suspend fun save(settings: AppSettings) = dao.save(settings.toEntity())

    override suspend fun setThemeSource(source: ThemeSource) = update { it.copy(themeSource = source) }

    override suspend fun setDarkMode(pref: DarkModePreference) = update { it.copy(darkMode = pref) }

    override suspend fun setDeepDiveByDefault(enabled: Boolean) = update { it.copy(deepDiveByDefault = enabled) }

    override suspend fun setTtsSpeechRate(rate: Float) = update { it.copy(ttsSpeechRate = rate) }

    override suspend fun setSfxEnabled(enabled: Boolean) = update { it.copy(sfxEnabled = enabled) }

    override suspend fun setOnboardingCompleted(completed: Boolean) = update { it.copy(hasCompletedOnboarding = completed) }

    private suspend fun update(transform: (AppSettings) -> AppSettings) {
        initialize()
        database.withTransaction { save(transform(read())) }
    }

    private fun AppSettingsEntity.toDomain() = AppSettings(
        themeSource = ThemeSource.valueOf(themeSource),
        darkMode = DarkModePreference.valueOf(darkMode),
        deepDiveByDefault = deepDiveByDefault,
        ttsSpeechRate = ttsSpeechRate,
        sfxEnabled = sfxEnabled,
        hasCompletedOnboarding = hasCompletedOnboarding
    )

    private fun AppSettings.toEntity() = AppSettingsEntity(
        themeSource = themeSource.name,
        darkMode = darkMode.name,
        deepDiveByDefault = deepDiveByDefault,
        ttsSpeechRate = ttsSpeechRate,
        sfxEnabled = sfxEnabled,
        hasCompletedOnboarding = hasCompletedOnboarding
    )
}
