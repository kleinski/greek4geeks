package de.kleinski.greek4geeks.data.repository

import de.kleinski.greek4geeks.data.dto.toDomain
import de.kleinski.greek4geeks.data.local.assets.AssetContentDataSource
import de.kleinski.greek4geeks.data.local.db.ModuleProgressEntity
import de.kleinski.greek4geeks.data.local.db.ProgressDao
import de.kleinski.greek4geeks.data.local.db.ReviewLogEntity
import de.kleinski.greek4geeks.data.local.db.SrsDao
import de.kleinski.greek4geeks.data.local.db.toDomain
import de.kleinski.greek4geeks.data.local.db.toEntity
import de.kleinski.greek4geeks.domain.model.ContentManifest
import de.kleinski.greek4geeks.domain.model.GlossaryEntry
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.repository.ContentRepository
import de.kleinski.greek4geeks.domain.repository.ProgressRepository
import de.kleinski.greek4geeks.domain.repository.SrsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ContentRepositoryImpl(
    private val assetDataSource: AssetContentDataSource
) : ContentRepository {

    private val cacheMutex = Mutex()
    private var cachedManifest: ContentManifest? = null
    private var cachedModules: Map<String, GrammarModule>? = null
    private var cachedTables: Map<String, GrammarTable>? = null
    private var cachedGlossary: List<GlossaryEntry>? = null

    override suspend fun getManifest(): ContentManifest = cacheMutex.withLock {
        cachedManifest ?: assetDataSource.readManifest().toDomain().also { cachedManifest = it }
    }

    override suspend fun getAllModules(): List<GrammarModule> {
        val manifest = getManifest()
        val modules = cacheMutex.withLock {
            cachedModules ?: manifest.modules.associate { summary ->
                summary.id to assetDataSource.readModule(summary.path).toDomain()
            }.also { cachedModules = it }
        }
        return manifest.modules.mapNotNull { modules[it.id] }
    }

    override suspend fun getModule(moduleId: String): GrammarModule? {
        return getAllModules().firstOrNull { it.id == moduleId }
    }

    override suspend fun getAllTables(): List<GrammarTable> {
        val manifest = getManifest()
        val tables = cacheMutex.withLock {
            cachedTables ?: manifest.tables.associate { summary ->
                summary.id to assetDataSource.readTable(summary.path).toDomain()
            }.also { cachedTables = it }
        }
        return manifest.tables.mapNotNull { tables[it.id] }
    }

    override suspend fun getTable(tableId: String): GrammarTable? {
        return getAllTables().firstOrNull { it.id == tableId }
    }

    override suspend fun getGlossary(): List<GlossaryEntry> = cacheMutex.withLock {
        cachedGlossary ?: runCatching {
            assetDataSource.readGlossary().toDomain()
        }.getOrDefault(emptyList()).also { cachedGlossary = it }
    }
}

class SrsRepositoryImpl(
    private val srsDao: SrsDao
) : SrsRepository {

    override fun observeAllCards(): Flow<List<SrsCard>> =
        srsDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeDueCards(nowMillis: Long): Flow<List<SrsCard>> =
        srsDao.observeDue(nowMillis).map { list -> list.map { it.toDomain() } }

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
