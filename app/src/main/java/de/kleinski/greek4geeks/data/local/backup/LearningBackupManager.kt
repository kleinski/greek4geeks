package de.kleinski.greek4geeks.data.local.backup

import androidx.room.withTransaction
import de.kleinski.greek4geeks.data.dto.LearningBackupCodec
import de.kleinski.greek4geeks.data.dto.LearningProgressBackupDto
import de.kleinski.greek4geeks.data.dto.toBackupDto
import de.kleinski.greek4geeks.data.dto.toDomainOrDefault
import de.kleinski.greek4geeks.data.dto.toEntity
import de.kleinski.greek4geeks.data.local.db.GreekDatabase
import de.kleinski.greek4geeks.data.local.settings.RoomSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant

data class LearningBackupExportSummary(
    val json: String,
    val cardCount: Int,
    val reviewLogCount: Int,
    val readModuleCount: Int
)

data class LearningBackupPreview(
    val backup: LearningProgressBackupDto,
    val cardCount: Int,
    val reviewLogCount: Int,
    val readModuleCount: Int,
    val hasSettings: Boolean
)

sealed interface LearningBackupImportResult {
    data class Success(
        val cardCount: Int,
        val reviewLogCount: Int,
        val readModuleCount: Int,
        val restoredSettings: Boolean
    ) : LearningBackupImportResult

    data class Error(val message: String) : LearningBackupImportResult
}

class LearningBackupManager internal constructor(
    private val database: GreekDatabase,
    private val settingsRepository: RoomSettingsRepository
) {
    suspend fun exportBackup(exportedAtIso: String = Instant.now().toString()): LearningBackupExportSummary =
        withContext(Dispatchers.IO) {
            settingsRepository.initialize()
            val dto = database.withTransaction {
                LearningProgressBackupDto(
                    exportedAt = exportedAtIso,
                    srsCards = database.srsDao().getAll().map { it.toBackupDto() },
                    reviewLogs = database.srsDao().getAllLogs().map { it.toBackupDto() },
                    moduleProgress = database.progressDao().getAll().map { it.toBackupDto() },
                    settings = settingsRepository.read().toBackupDto()
                )
            }
            LearningBackupExportSummary(
                json = LearningBackupCodec.encode(dto),
                cardCount = dto.srsCards.size,
                reviewLogCount = dto.reviewLogs.size,
                readModuleCount = dto.moduleProgress.count { it.theoryReadAt != null }
            )
        }

    fun parseAndPreview(rawJson: String): Result<LearningBackupPreview> = runCatching {
        val parsed = LearningBackupCodec.decodeAndValidate(rawJson)
        LearningBackupPreview(
            backup = parsed,
            cardCount = parsed.srsCards.size,
            reviewLogCount = parsed.reviewLogs.size,
            readModuleCount = parsed.moduleProgress.count { it.theoryReadAt != null },
            hasSettings = parsed.settings != null
        )
    }

    suspend fun importBackup(backup: LearningProgressBackupDto): LearningBackupImportResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val validated = LearningBackupCodec.decodeAndValidate(LearningBackupCodec.encode(backup))
                if (validated.settings != null) settingsRepository.initialize()
                database.withTransaction {
                    val srsDao = database.srsDao()
                    val progressDao = database.progressDao()
                    srsDao.deleteAllLogs()
                    srsDao.deleteAllCards()
                    progressDao.deleteAll()

                    if (validated.srsCards.isNotEmpty()) {
                        srsDao.upsertAll(validated.srsCards.map { it.toEntity() })
                    }
                    if (validated.reviewLogs.isNotEmpty()) {
                        srsDao.insertAllLogs(validated.reviewLogs.map { it.toEntity() })
                    }
                    if (validated.moduleProgress.isNotEmpty()) {
                        progressDao.upsertAll(validated.moduleProgress.map { it.toEntity() })
                    }
                    validated.settings?.let { settingsDto ->
                        settingsRepository.save(settingsDto.toDomainOrDefault(settingsRepository.read()))
                    }
                }

                LearningBackupImportResult.Success(
                    cardCount = validated.srsCards.size,
                    reviewLogCount = validated.reviewLogs.size,
                    readModuleCount = validated.moduleProgress.count { it.theoryReadAt != null },
                    restoredSettings = validated.settings != null
                )
            }.getOrElse { err ->
                if (err is CancellationException) throw err
                LearningBackupImportResult.Error(err.message ?: "Import fehlgeschlagen.")
            }
        }
}
