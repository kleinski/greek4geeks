package de.kleinski.greek4geeks.domain.usecase

import de.kleinski.greek4geeks.domain.model.GrammarCategory
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.ReviewLog
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsItemType
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.srs.FsrsScheduler
import de.kleinski.greek4geeks.domain.srs.SrsScheduler
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

data class CategoryStrength(
    val category: GrammarCategory,
    val shortLabel: String,
    val score: Float,
    val accuracyPercent: Int?,
    val practicedConcepts: Int,
    val totalConcepts: Int
)

data class ConceptStat(
    val moduleId: String,
    val moduleTitle: String,
    val conceptId: String,
    val conceptTitle: String,
    val accuracyPercent: Int,
    val attempts: Int,
    val lapses: Int,
    val unsureCount: Int,
    val stabilityDays: Double,
    val strengthScore: Float
)

data class DailyActivity(
    val dayLabel: String,
    val goodCount: Int,
    val unsureCount: Int,
    val wrongCount: Int
) {
    val total: Int get() = goodCount + unsureCount + wrongCount
}

data class LearningStatsSnapshot(
    val totalReviews: Int,
    val accuracyPercent: Int,
    val practicedConcepts: Int,
    val masteredConcepts: Int,
    val totalConcepts: Int,
    val categoryStrengths: List<CategoryStrength>,
    val topWeaknesses: List<ConceptStat>,
    val topStrengths: List<ConceptStat>,
    val last14Days: List<DailyActivity>
)

class LearningStatsCalculator(
    private val scheduler: SrsScheduler = FsrsScheduler()
) {
    fun compute(
        modules: List<GrammarModule>,
        cards: List<SrsCard>,
        logs: List<ReviewLog>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LearningStatsSnapshot {
        val conceptCardsById = cards
            .filter { it.itemType == SrsItemType.CONCEPT }
            .associateBy { it.itemId }

        val logsByCardKey = logs.groupBy { it.cardKey }

        // Only count primary auto-rated reviews for total attempts (exclude "War unsicher" follow-up adjustment logs)
        val primaryLogs = logs.filter { it.wasAutoRated }
        val totalReviews = primaryLogs.size
        val passedReviews = primaryLogs.count { it.rating != SrsRating.AGAIN }
        val overallAccuracy = if (totalReviews == 0) 0 else ((passedReviews * 100.0) / totalReviews).roundToInt()

        val allConceptStats = mutableListOf<ConceptStat>()
        var totalConcepts = 0
        var masteredConcepts = 0

        for (mod in modules) {
            for (concept in mod.concepts) {
                totalConcepts++
                val card = conceptCardsById[concept.id]
                val cardKey = SrsCard.key(SrsItemType.CONCEPT, concept.id)
                val conceptLogs = logsByCardKey[cardKey].orEmpty()
                val primaryConceptLogs = conceptLogs.filter { it.wasAutoRated }
                val unsureCount = conceptLogs.count { it.markedUnsure }
                val attempts = primaryConceptLogs.size

                if (card != null && card.stability >= 7.0 && card.lapses <= 1) {
                    masteredConcepts++
                }

                if (card != null && (card.reps > 0 || attempts > 0)) {
                    val correctAttempts = primaryConceptLogs.count { it.rating != SrsRating.AGAIN }
                    val acc = if (attempts > 0) {
                        ((correctAttempts * 100.0) / attempts).roundToInt()
                    } else if (card.lapses == 0) {
                        100
                    } else {
                        50
                    }
                    val retrievability = scheduler.retrievability(card, nowMillis).toFloat().coerceIn(0f, 1f)
                    val stabilityFactor = (min(14.0, card.stability) / 14.0).toFloat()
                    val accuracyFactor = acc / 100f
                    val unsurePenalty = min(0.25f, unsureCount * 0.06f)
                    val combinedScore = (0.45f * accuracyFactor + 0.35f * retrievability + 0.20f * stabilityFactor - unsurePenalty)
                        .coerceIn(0.05f, 1f)

                    allConceptStats += ConceptStat(
                        moduleId = mod.id,
                        moduleTitle = mod.title,
                        conceptId = concept.id,
                        conceptTitle = concept.title,
                        accuracyPercent = acc,
                        attempts = attempts.coerceAtLeast(card.reps),
                        lapses = card.lapses,
                        unsureCount = unsureCount,
                        stabilityDays = card.stability,
                        strengthScore = combinedScore
                    )
                }
            }
        }

        val pillars = listOf(
            GrammarCategory.ASPECT to "Aspekt",
            GrammarCategory.PASSIVE to "Passiv",
            GrammarCategory.CASES to "Fälle",
            GrammarCategory.CLITICS to "Pronomen",
            GrammarCategory.SYNTAX to "Satzbau"
        )

        val categoryStrengths = pillars.map { (cat, shortLabel) ->
            val catModules = modules.filter { it.category == cat }
            val catConceptIds = catModules.flatMap { it.concepts }.map { it.id }.toSet()
            val stats = allConceptStats.filter { it.conceptId in catConceptIds }
            val avgScore = if (catConceptIds.isEmpty()) {
                0f
            } else {
                // Blend practiced concept strength with coverage
                val sumScore = stats.sumOf { it.strengthScore.toDouble() }
                (sumScore / catConceptIds.size).toFloat().coerceIn(0f, 1f)
            }
            val avgAcc = if (stats.isEmpty()) null else stats.map { it.accuracyPercent }.average().roundToInt()
            CategoryStrength(
                category = cat,
                shortLabel = shortLabel,
                score = avgScore,
                accuracyPercent = avgAcc,
                practicedConcepts = stats.size,
                totalConcepts = catConceptIds.size
            )
        }

        val topWeaknesses = allConceptStats
            .sortedWith(
                compareBy<ConceptStat> { it.strengthScore }
                    .thenByDescending { it.lapses + it.unsureCount }
            )
            .take(3)

        val topStrengths = allConceptStats
            .filter { it.strengthScore >= 0.65f && it.accuracyPercent >= 70 }
            .sortedWith(
                compareByDescending<ConceptStat> { it.stabilityDays }
                    .thenByDescending { it.accuracyPercent }
            )
            .take(3)

        // Last 14 days activity breakdown
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val formatter = DateTimeFormatter.ofPattern("dd.MM", Locale.GERMAN)
        val logsByDay = logs.groupBy {
            Instant.ofEpochMilli(it.reviewedAt).atZone(zoneId).toLocalDate()
        }

        val last14Days = (13 downTo 0).map { offset ->
            val date: LocalDate = today.minusDays(offset.toLong())
            val dayLogs = logsByDay[date].orEmpty()
            val unsureDay = dayLogs.count { it.markedUnsure }
            val wrongDay = dayLogs.count { it.wasAutoRated && it.rating == SrsRating.AGAIN }
            val goodDay = (dayLogs.count { it.wasAutoRated && it.rating != SrsRating.AGAIN } - unsureDay).coerceAtLeast(0)
            DailyActivity(
                dayLabel = date.format(formatter),
                goodCount = goodDay,
                unsureCount = unsureDay,
                wrongCount = wrongDay
            )
        }

        return LearningStatsSnapshot(
            totalReviews = totalReviews,
            accuracyPercent = overallAccuracy,
            practicedConcepts = allConceptStats.size,
            masteredConcepts = masteredConcepts,
            totalConcepts = totalConcepts,
            categoryStrengths = categoryStrengths,
            topWeaknesses = topWeaknesses,
            topStrengths = topStrengths,
            last14Days = last14Days
        )
    }
}
