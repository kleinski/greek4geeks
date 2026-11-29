package de.kleinski.greek4geeks.domain.repository

import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.domain.model.ContentManifest
import de.kleinski.greek4geeks.domain.model.ContentSyncResult
import de.kleinski.greek4geeks.domain.model.ContentUpdateInfo
import de.kleinski.greek4geeks.domain.model.DarkModePreference
import de.kleinski.greek4geeks.domain.model.GlossaryEntry
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.ReviewLog
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.model.ThemeSource
import de.kleinski.greek4geeks.domain.model.VocabSet
import kotlinx.coroutines.flow.Flow

interface ContentRepository {
    suspend fun getManifest(): ContentManifest
    suspend fun getAllModules(): List<GrammarModule>
    suspend fun getModule(moduleId: String): GrammarModule?
    suspend fun getAllTables(): List<GrammarTable>
    suspend fun getTable(tableId: String): GrammarTable?
    suspend fun getGlossary(): List<GlossaryEntry>
    suspend fun getAllVocabSets(): List<VocabSet>
    suspend fun isUsingCachedContent(): Boolean
    suspend fun checkForContentUpdate(): ContentUpdateInfo?
    suspend fun syncContent(force: Boolean = false): ContentSyncResult
}

interface SrsRepository {
    fun observeAllCards(): Flow<List<SrsCard>>
    fun observeDueCards(nowMillis: Long): Flow<List<SrsCard>>
    fun observeAllLogs(): Flow<List<ReviewLog>>
    suspend fun getCard(cardKey: String): SrsCard?
    suspend fun getDueCards(nowMillis: Long): List<SrsCard>
    suspend fun upsertCard(card: SrsCard)
    suspend fun logReview(
        cardKey: String,
        rating: SrsRating,
        wasAutoRated: Boolean,
        markedUnsure: Boolean,
        responseTimeMs: Long,
        reviewedAt: Long
    )
}

interface ProgressRepository {
    fun observeReadModuleIds(): Flow<Set<String>>
    suspend fun markTheoryRead(moduleId: String, timestampMillis: Long)
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeSource(source: ThemeSource)
    suspend fun setDarkMode(pref: DarkModePreference)
    suspend fun setDeepDiveByDefault(enabled: Boolean)
    suspend fun setTtsSpeechRate(rate: Float)
    suspend fun setSfxEnabled(enabled: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean)
}
