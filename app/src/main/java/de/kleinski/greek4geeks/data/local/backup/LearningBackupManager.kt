package de.kleinski.greek4geeks.data.local.backup

import androidx.room.withTransaction
import de.kleinski.greek4geeks.data.dto.LearningBackupCodec
import de.kleinski.greek4geeks.data.dto.LearningProgressBackupDto
import de.kleinski.greek4geeks.data.dto.toBackupDto
import de.kleinski.greek4geeks.data.dto.toDomainOrDefault
import de.kleinski.greek4geeks.data.dto.toEntity
import de.kleinski.greek4geeks.data.local.db.GreekDatabase
import de.kleinski.greek4geeks.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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

class LearningBackupManager(
    private val database: GreekDatabase,
    private val settingsRepository: SettingsRepository
) {
    suspend fun exportBackup(exportedAtIso: String = Instant.now().toString()): LearningBackupExportSummary =
        withContext(Dispatchers.IO) {
            val (cards, logs, progress) = database.withTransaction {
                Triple(
                    database.srsDao().getAll(),
                    database.srsDao().getAllLogs(),
                    database.progressDao().getAll()
                )
            }
            val currentSettings = settingsRepository.settings.first()
            val dto = LearningProgressBackupDto(
                exportedAt = exportedAtIso,
                srsCards = cards.map { it.toBackupDto() },
                reviewLogs = logs.map { it.toBackupDto() },
                moduleProgress = progress.map { it.toBackupDto() },
                settings = currentSettings.toBackupDto()
            )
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
                }

                val restoredSettings = validated.settings?.let { settingsDto ->
                    val current = settingsRepository.settings.first()
                    val restored = settingsDto.toDomainOrDefault(fallback = current)
                    settingsRepository.setThemeSource(restored.themeSource)
                    settingsRepository.setDarkMode(restored.darkMode)
                    settingsRepository.setDeepDiveByDefault(restored.deepDiveByDefault)
                    settingsRepository.setTtsSpeechRate(restored.ttsSpeechRate)
                    settingsRepository.setSfxEnabled(restored.sfxEnabled)
                    settingsRepository.setOnboardingCompleted(restored.hasCompletedOnboarding)
                    true
                } ?: false

                LearningBackupImportResult.Success(
                    cardCount = validated.srsCards.size,
                    reviewLogCount = validated.reviewLogs.size,
                    readModuleCount = validated.moduleProgress.count { it.theoryReadAt != null },
                    restoredSettings = restoredSettings
                )
            }.getOrElse { err ->
                LearningBackupImportResult.Error(err.message ?: "Import fehlgeschlagen.")
            }
        }
}
