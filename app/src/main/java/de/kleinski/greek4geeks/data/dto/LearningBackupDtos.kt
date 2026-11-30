package de.kleinski.greek4geeks.data.dto

import de.kleinski.greek4geeks.data.local.db.ModuleProgressEntity
import de.kleinski.greek4geeks.data.local.db.ReviewLogEntity
import de.kleinski.greek4geeks.data.local.db.SrsCardEntity
import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.domain.model.DarkModePreference
import de.kleinski.greek4geeks.domain.model.SrsItemType
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.model.SrsState
import de.kleinski.greek4geeks.domain.model.ThemeSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val LEARNING_BACKUP_APP_ID = "greek4geeks"
const val LEARNING_BACKUP_FORMAT_VERSION = 1

@Serializable
data class LearningProgressBackupDto(
    val formatVersion: Int = LEARNING_BACKUP_FORMAT_VERSION,
    val app: String = LEARNING_BACKUP_APP_ID,
    val exportedAt: String,
    val srsCards: List<SrsCardBackupDto> = emptyList(),
    val reviewLogs: List<ReviewLogBackupDto> = emptyList(),
    val moduleProgress: List<ModuleProgressBackupDto> = emptyList(),
    val settings: AppSettingsBackupDto? = null
)

@Serializable
data class SrsCardBackupDto(
    val cardKey: String,
    val itemType: String,
    val itemId: String,
    val moduleId: String? = null,
    val state: String,
    val stability: Double,
    val difficulty: Double,
    val elapsedDays: Double,
    val scheduledDays: Double,
    val reps: Int,
    val lapses: Int,
    val lastReviewAt: Long? = null,
    val dueAt: Long
)

@Serializable
data class ReviewLogBackupDto(
    val cardKey: String,
    val rating: String,
    val wasAutoRated: Boolean,
    val markedUnsure: Boolean,
    val responseTimeMs: Long,
    val reviewedAt: Long
)

@Serializable
data class ModuleProgressBackupDto(
    val moduleId: String,
    val theoryReadAt: Long? = null,
    val lastOpenedAt: Long
)

@Serializable
data class AppSettingsBackupDto(
    val themeSource: String,
    val darkMode: String,
    val deepDiveByDefault: Boolean,
    val ttsSpeechRate: Float,
    val sfxEnabled: Boolean,
    val hasCompletedOnboarding: Boolean
)

object LearningBackupCodec {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun encode(backup: LearningProgressBackupDto): String = json.encodeToString(backup)

    fun decodeAndValidate(rawJson: String): LearningProgressBackupDto {
        if (rawJson.isBlank()) {
            throw IllegalArgumentException("Die Backup-Datei ist leer.")
        }
        val parsed = try {
            json.decodeFromString<LearningProgressBackupDto>(rawJson)
        } catch (e: Exception) {
            throw IllegalArgumentException(
                "Ungültiges JSON-Format: ${e.message ?: "Datei konnte nicht gelesen werden."}"
            )
        }

        if (parsed.app != LEARNING_BACKUP_APP_ID) {
            throw IllegalArgumentException(
                "Unbekannte Backup-Quelle („${parsed.app}“ statt „$LEARNING_BACKUP_APP_ID“)."
            )
        }
        if (parsed.formatVersion < 1 || parsed.formatVersion > LEARNING_BACKUP_FORMAT_VERSION) {
            throw IllegalArgumentException(
                "Backup-Version ${parsed.formatVersion} wird von dieser App-Version nicht unterstützt."
            )
        }

        val normalizedCards = linkedMapOf<String, SrsCardBackupDto>()
        parsed.srsCards.forEachIndexed { idx, card ->
            require(card.cardKey.isNotBlank()) { "SRS-Karte #$idx hat keinen cardKey." }
            require(card.itemId.isNotBlank()) { "SRS-Karte ${card.cardKey} hat keine itemId." }
            require(SrsItemType.entries.any { it.name == card.itemType }) {
                "SRS-Karte ${card.cardKey} hat ungültigen itemType „${card.itemType}“."
            }
            require(SrsState.entries.any { it.name == card.state }) {
                "SRS-Karte ${card.cardKey} hat ungültigen Zustand „${card.state}“."
            }
            require(
                card.stability.isFinite() &&
                    card.difficulty.isFinite() &&
                    card.elapsedDays.isFinite() &&
                    card.scheduledDays.isFinite()
            ) {
                "SRS-Karte ${card.cardKey} enthält ungültige Zahlenwerte."
            }
            require(card.reps >= 0 && card.lapses >= 0) {
                "SRS-Karte ${card.cardKey} enthält negative Zähler."
            }
            normalizedCards[card.cardKey] = card
        }

        parsed.reviewLogs.forEachIndexed { idx, log ->
            require(log.cardKey.isNotBlank()) { "Verlaufseintrag #$idx hat keinen cardKey." }
            require(SrsRating.entries.any { it.name == log.rating }) {
                "Verlaufseintrag #$idx hat ungültige Bewertung „${log.rating}“."
            }
            require(log.responseTimeMs >= 0L && log.reviewedAt >= 0L) {
                "Verlaufseintrag #$idx enthält ungültige Zeitstempel."
            }
        }

        val normalizedProgress = linkedMapOf<String, ModuleProgressBackupDto>()
        parsed.moduleProgress.forEachIndexed { idx, progress ->
            require(progress.moduleId.isNotBlank()) { "Modul-Fortschritt #$idx hat keine moduleId." }
            require(progress.lastOpenedAt >= 0L) {
                "Modul-Fortschritt ${progress.moduleId} hat ungültigen Zeitstempel."
            }
            normalizedProgress[progress.moduleId] = progress
        }

        parsed.settings?.let { s ->
            require(s.ttsSpeechRate.isFinite() && s.ttsSpeechRate in 0.25f..3.0f) {
                "Einstellungen enthalten ungültige TTS-Geschwindigkeit."
            }
        }

        return parsed.copy(
            srsCards = normalizedCards.values.toList(),
            moduleProgress = normalizedProgress.values.toList()
        )
    }
}

fun SrsCardEntity.toBackupDto() = SrsCardBackupDto(
    cardKey = cardKey,
    itemType = itemType,
    itemId = itemId,
    moduleId = moduleId,
    state = state,
    stability = stability,
    difficulty = difficulty,
    elapsedDays = elapsedDays,
    scheduledDays = scheduledDays,
    reps = reps,
    lapses = lapses,
    lastReviewAt = lastReviewAt,
    dueAt = dueAt
)

fun SrsCardBackupDto.toEntity() = SrsCardEntity(
    cardKey = cardKey,
    itemType = itemType,
    itemId = itemId,
    moduleId = moduleId,
    state = state,
    stability = stability,
    difficulty = difficulty,
    elapsedDays = elapsedDays,
    scheduledDays = scheduledDays,
    reps = reps,
    lapses = lapses,
    lastReviewAt = lastReviewAt,
    dueAt = dueAt
)

fun ReviewLogEntity.toBackupDto() = ReviewLogBackupDto(
    cardKey = cardKey,
    rating = rating,
    wasAutoRated = wasAutoRated,
    markedUnsure = markedUnsure,
    responseTimeMs = responseTimeMs,
    reviewedAt = reviewedAt
)

fun ReviewLogBackupDto.toEntity() = ReviewLogEntity(
    id = 0L,
    cardKey = cardKey,
    rating = rating,
    wasAutoRated = wasAutoRated,
    markedUnsure = markedUnsure,
    responseTimeMs = responseTimeMs,
    reviewedAt = reviewedAt
)

fun ModuleProgressEntity.toBackupDto() = ModuleProgressBackupDto(
    moduleId = moduleId,
    theoryReadAt = theoryReadAt,
    lastOpenedAt = lastOpenedAt
)

fun ModuleProgressBackupDto.toEntity() = ModuleProgressEntity(
    moduleId = moduleId,
    theoryReadAt = theoryReadAt,
    lastOpenedAt = lastOpenedAt
)

fun AppSettings.toBackupDto() = AppSettingsBackupDto(
    themeSource = themeSource.name,
    darkMode = darkMode.name,
    deepDiveByDefault = deepDiveByDefault,
    ttsSpeechRate = ttsSpeechRate,
    sfxEnabled = sfxEnabled,
    hasCompletedOnboarding = hasCompletedOnboarding
)

fun AppSettingsBackupDto.toDomainOrDefault(fallback: AppSettings = AppSettings()) = AppSettings(
    themeSource = runCatching { ThemeSource.valueOf(themeSource) }.getOrDefault(fallback.themeSource),
    darkMode = runCatching { DarkModePreference.valueOf(darkMode) }.getOrDefault(fallback.darkMode),
    deepDiveByDefault = deepDiveByDefault,
    ttsSpeechRate = ttsSpeechRate,
    sfxEnabled = sfxEnabled,
    hasCompletedOnboarding = hasCompletedOnboarding
)
