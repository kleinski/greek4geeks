package de.kleinski.greek4geeks.domain.model

enum class SrsItemType {
    CONCEPT,
    EXERCISE,
    VOCAB
}

enum class SrsState {
    NEW,
    LEARNING,
    REVIEW,
    RELEARNING
}

enum class SrsRating(val value: Int) {
    AGAIN(1),
    HARD(2),
    GOOD(3),
    EASY(4)
}

data class SrsCard(
    val cardKey: String,
    val itemType: SrsItemType,
    val itemId: String,
    val moduleId: String?,
    val state: SrsState = SrsState.NEW,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val elapsedDays: Double = 0.0,
    val scheduledDays: Double = 0.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val lastReviewAt: Long? = null,
    val dueAt: Long = 0L
) {
    companion object {
        fun key(type: SrsItemType, itemId: String): String = "${type.name}:$itemId"
    }
}

data class SrsScheduleOutcome(
    val updatedCard: SrsCard,
    val rating: SrsRating,
    val intervalDays: Double
)

data class ReviewLog(
    val id: Long,
    val cardKey: String,
    val rating: SrsRating,
    val wasAutoRated: Boolean,
    val markedUnsure: Boolean,
    val responseTimeMs: Long,
    val reviewedAt: Long
)

enum class ThemeSource {
    AEGEAN,
    DYNAMIC
}

enum class DarkModePreference {
    SYSTEM,
    LIGHT,
    DARK
}

data class AppSettings(
    val themeSource: ThemeSource = ThemeSource.AEGEAN,
    val darkMode: DarkModePreference = DarkModePreference.SYSTEM,
    val deepDiveByDefault: Boolean = false,
    val ttsSpeechRate: Float = 0.92f,
    val sfxEnabled: Boolean = true,
    val hasCompletedOnboarding: Boolean = false
)
