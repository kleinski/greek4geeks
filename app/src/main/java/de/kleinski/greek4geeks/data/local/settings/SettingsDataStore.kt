package de.kleinski.greek4geeks.data.local.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.domain.model.DarkModePreference
import de.kleinski.greek4geeks.domain.model.ThemeSource
import de.kleinski.greek4geeks.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "greek4geeks_settings")

class SettingsDataStore(private val context: Context) : SettingsRepository {

    private object Keys {
        val THEME_SOURCE = stringPreferencesKey("theme_source")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val DEEP_DIVE_DEFAULT = booleanPreferencesKey("deep_dive_default")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    override val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeSource = prefs[Keys.THEME_SOURCE]
                ?.let { runCatching { ThemeSource.valueOf(it) }.getOrNull() }
                ?: ThemeSource.AEGEAN,
            darkMode = prefs[Keys.DARK_MODE]
                ?.let { runCatching { DarkModePreference.valueOf(it) }.getOrNull() }
                ?: DarkModePreference.SYSTEM,
            deepDiveByDefault = prefs[Keys.DEEP_DIVE_DEFAULT] ?: false,
            ttsSpeechRate = prefs[Keys.TTS_RATE] ?: 0.92f,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    override suspend fun setThemeSource(source: ThemeSource) {
        context.settingsDataStore.edit { it[Keys.THEME_SOURCE] = source.name }
    }

    override suspend fun setDarkMode(pref: DarkModePreference) {
        context.settingsDataStore.edit { it[Keys.DARK_MODE] = pref.name }
    }

    override suspend fun setDeepDiveByDefault(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DEEP_DIVE_DEFAULT] = enabled }
    }

    override suspend fun setTtsSpeechRate(rate: Float) {
        context.settingsDataStore.edit { it[Keys.TTS_RATE] = rate }
    }

    override suspend fun setSfxEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SFX_ENABLED] = enabled }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        context.settingsDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }
}
