package de.kleinski.greek4geeks.data.repository

import de.kleinski.greek4geeks.data.dto.toDomain
import de.kleinski.greek4geeks.data.local.db.ModuleProgressEntity
import de.kleinski.greek4geeks.data.local.db.ProgressDao
import de.kleinski.greek4geeks.data.local.db.ReviewLogEntity
import de.kleinski.greek4geeks.data.local.db.SrsDao
import de.kleinski.greek4geeks.data.local.db.toDomain
import de.kleinski.greek4geeks.data.local.db.toEntity
import de.kleinski.greek4geeks.data.remote.ContentSyncManager
import de.kleinski.greek4geeks.domain.model.ContentManifest
import de.kleinski.greek4geeks.domain.model.ContentSyncResult
import de.kleinski.greek4geeks.domain.model.ContentUpdateInfo
import de.kleinski.greek4geeks.domain.model.GlossaryEntry
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.ReviewLog
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.model.VocabSet
import de.kleinski.greek4geeks.domain.repository.ContentRepository
import de.kleinski.greek4geeks.domain.repository.ProgressRepository
import de.kleinski.greek4geeks.domain.repository.SrsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ContentRepositoryImpl(
    private val syncManager: ContentSyncManager
) : ContentRepository {

    private val cacheMutex = Mutex()
    private var cachedManifest: ContentManifest? = null
    private var cachedModules: Map<String, GrammarModule>? = null
    private var cachedTables: Map<String, GrammarTable>? = null
    private var cachedGlossary: List<GlossaryEntry>? = null
    private var cachedVocabSets: List<VocabSet>? = null

    override suspend fun getManifest(): ContentManifest = cacheMutex.withLock {
        readManifestLocked()
    }

    private suspend fun readManifestLocked(): ContentManifest =
        cachedManifest ?: syncManager.readActiveManifest().toDomain().also { cachedManifest = it }

    override suspend fun getAllModules(): List<GrammarModule> = cacheMutex.withLock {
        val manifest = readManifestLocked()
        val modules = cachedModules ?: manifest.modules.associate { summary ->
            summary.id to syncManager.readActiveModule(summary.path).toDomain()
        }.also { cachedModules = it }
        manifest.modules.mapNotNull { modules[it.id] }
    }

    override suspend fun getModule(moduleId: String): GrammarModule? {
        return getAllModules().firstOrNull { it.id == moduleId }
    }

    override suspend fun getAllTables(): List<GrammarTable> = cacheMutex.withLock {
        val manifest = readManifestLocked()
        val tables = cachedTables ?: manifest.tables.associate { summary ->
            summary.id to syncManager.readActiveTable(summary.path).toDomain()
        }.also { cachedTables = it }
        manifest.tables.mapNotNull { tables[it.id] }
    }

    override suspend fun getTable(tableId: String): GrammarTable? {
        return getAllTables().firstOrNull { it.id == tableId }
    }

    override suspend fun getGlossary(): List<GlossaryEntry> = cacheMutex.withLock {
        cachedGlossary ?: runCatching {
            syncManager.readActiveGlossary().toDomain()
        }.getOrDefault(emptyList()).also { cachedGlossary = it }
    }

    override suspend fun getAllVocabSets(): List<VocabSet> = cacheMutex.withLock {
        val manifest = readManifestLocked()
        cachedVocabSets ?: manifest.vocabSets.mapNotNull { summary ->
            runCatching { syncManager.readActiveVocabSet(summary.path).toDomain() }.getOrNull()
        }.also { cachedVocabSets = it }
    }

    override suspend fun isUsingCachedContent(): Boolean = cacheMutex.withLock {
        syncManager.isUsingCachedContent()
    }

    override suspend fun checkForContentUpdate(): ContentUpdateInfo? {
        val (version, usingCache) = try {
            cacheMutex.withLock {
                readManifestLocked().contentVersion to syncManager.isUsingCachedContent()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        return syncManager.checkForUpdate(version, usingCache)
    }

    override suspend fun syncContent(force: Boolean): ContentSyncResult =
        syncManager.syncFromRemote(force) { activate ->
            cacheMutex.withLock {
                activate()
                cachedManifest = null
                cachedModules = null
                cachedTables = null
                cachedGlossary = null
                cachedVocabSets = null
            }
        }
}

class SrsRepositoryImpl(
    private val srsDao: SrsDao
) : SrsRepository {

    override fun observeAllCards(): Flow<List<SrsCard>> =
        srsDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeDueCards(nowMillis: Long): Flow<List<SrsCard>> =
        srsDao.observeDue(nowMillis).map { list -> list.map { it.toDomain() } }

    override fun observeAllLogs(): Flow<List<ReviewLog>> =
        srsDao.observeAllLogs().map { list -> list.map { it.toDomain() } }

    override suspend fun getCard(cardKey: String): SrsCard? =
        srsDao.getByKey(cardKey)?.toDomain()

    override suspend fun getDueCards(nowMillis: Long): List<SrsCard> =
        srsDao.getDue(nowMillis).map { it.toDomain() }

    override suspend fun upsertCard(card: SrsCard) {
        srsDao.upsert(card.toEntity())
    }

    override suspend fun logReview(
        cardKey: String,
        rating: SrsRating,
        wasAutoRated: Boolean,
        markedUnsure: Boolean,
        responseTimeMs: Long,
        reviewedAt: Long
    ) {
        srsDao.insertLog(
            ReviewLogEntity(
                cardKey = cardKey,
                rating = rating.name,
                wasAutoRated = wasAutoRated,
                markedUnsure = markedUnsure,
                responseTimeMs = responseTimeMs,
                reviewedAt = reviewedAt
            )
        )
    }
}

class ProgressRepositoryImpl(
    private val progressDao: ProgressDao
) : ProgressRepository {

    override fun observeReadModuleIds(): Flow<Set<String>> =
        progressDao.observeAll().map { list ->
            list.filter { it.theoryReadAt != null }.map { it.moduleId }.toSet()
        }

    override suspend fun markTheoryRead(moduleId: String, timestampMillis: Long) {
        progressDao.upsert(
            ModuleProgressEntity(
                moduleId = moduleId,
                theoryReadAt = timestampMillis,
                lastOpenedAt = timestampMillis
            )
        )
    }
}
