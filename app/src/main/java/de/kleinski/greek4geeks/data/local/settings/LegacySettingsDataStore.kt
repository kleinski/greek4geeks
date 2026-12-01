package de.kleinski.greek4geeks.data.local.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.domain.model.DarkModePreference
import de.kleinski.greek4geeks.domain.model.ThemeSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "greek4geeks_settings")

internal class LegacySettingsDataStore(context: Context) {

    private object Keys {
        val THEME_SOURCE = stringPreferencesKey("theme_source")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val DEEP_DIVE_DEFAULT = booleanPreferencesKey("deep_dive_default")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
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
}
