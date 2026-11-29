package de.kleinski.greek4geeks.domain.usecase

import de.kleinski.greek4geeks.domain.model.Exercise
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsItemType
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.model.SrsScheduleOutcome
import de.kleinski.greek4geeks.domain.repository.ContentRepository
import de.kleinski.greek4geeks.domain.repository.SrsRepository
import de.kleinski.greek4geeks.domain.srs.SrsScheduler

data class PracticeItem(
    val moduleId: String,
    val moduleTitle: String,
    val conceptTitle: String,
    val exercise: Exercise
)

enum class PracticeMode {
    DUE_REVIEW,
    MODULE,
    TABLE_DRILL
}

class BuildPracticeSessionUseCase(
    private val contentRepository: ContentRepository,
    private val srsRepository: SrsRepository
) {
    suspend fun buildDueSession(nowMillis: Long, maxItems: Int = 10): List<PracticeItem> {
        val modules = contentRepository.getAllModules()
        val dueCards = srsRepository.getDueCards(nowMillis)
        val allPractice = modules.flatMap { mod ->
            val conceptMap = mod.concepts.associateBy { it.id }
            mod.exercises.filterNot { it is Exercise.FreeText }.map { ex ->
                PracticeItem(
                    moduleId = mod.id,
                    moduleTitle = mod.title,
                    conceptTitle = conceptMap[ex.conceptId]?.title ?: mod.title,
                    exercise = ex
                )
            }
        }

        if (dueCards.isEmpty()) {
            return allPractice.shuffled().take(maxItems)
        }

        val picked = LinkedHashMap<String, PracticeItem>()

        // 1. Prioritize due EXERCISE cards directly
        val dueExerciseIds = dueCards
            .filter { it.itemType == SrsItemType.EXERCISE }
            .map { it.itemId }
            .toSet()
        allPractice.filter { it.exercise.id in dueExerciseIds }.forEach {
            picked[it.exercise.id] = it
        }

        // 2. For due CONCEPT cards, draw up to 2 exercises per concept
        val dueConceptIds = dueCards
            .filter { it.itemType == SrsItemType.CONCEPT }
            .map { it.itemId }
        for (conceptId in dueConceptIds) {
            val matching = allPractice
                .filter { it.exercise.conceptId == conceptId && it.exercise.id !in picked }
                .shuffled()
                .take(2)
            matching.forEach { picked[it.exercise.id] = it }
            if (picked.size >= maxItems) break
        }

        if (picked.isEmpty()) {
            return allPractice.shuffled().take(maxItems)
        }
        return picked.values.take(maxItems)
    }

    suspend fun buildModuleSession(moduleId: String): List<PracticeItem> {
        val mod = contentRepository.getModule(moduleId) ?: return emptyList()
        val conceptMap = mod.concepts.associateBy { it.id }
        return mod.exercises
            .filterNot { it is Exercise.FreeText }
            .map { ex ->
                PracticeItem(
                    moduleId = mod.id,
                    moduleTitle = mod.title,
                    conceptTitle = conceptMap[ex.conceptId]?.title ?: mod.title,
                    exercise = ex
                )
            }
    }

    suspend fun buildTableDrillSession(tableId: String): List<PracticeItem> {
        val modules = contentRepository.getAllModules()
        val items = mutableListOf<PracticeItem>()
        for (mod in modules) {
            val conceptMap = mod.concepts.associateBy { it.id }
            mod.exercises
                .filterIsInstance<Exercise.TableDrill>()
                .filter { it.tableRef == tableId }
                .forEach { ex ->
                    items += PracticeItem(
                        moduleId = mod.id,
                        moduleTitle = mod.title,
                        conceptTitle = conceptMap[ex.conceptId]?.title ?: mod.title,
                        exercise = ex
                    )
                }
        }
        return items
    }
}

data class RecordedReviewSnapshot(
    val previousConceptCard: SrsCard,
    val conceptOutcome: SrsScheduleOutcome,
    val previousExerciseCard: SrsCard?,
    val moduleId: String,
    val conceptId: String,
    val exerciseId: String
)

class RecordExerciseOutcomeUseCase(
    private val srsRepository: SrsRepository,
    private val scheduler: SrsScheduler
) {
    suspend fun recordAnswer(
        moduleId: String,
        conceptId: String,
        exerciseId: String,
        isCorrect: Boolean,
        usedHint: Boolean,
        responseTimeMs: Long,
        nowMillis: Long
    ): RecordedReviewSnapshot {
        val rating = when {
            !isCorrect -> SrsRating.AGAIN
            usedHint -> SrsRating.HARD
            else -> SrsRating.GOOD
        }

        val conceptKey = SrsCard.key(SrsItemType.CONCEPT, conceptId)
        val prevConcept = srsRepository.getCard(conceptKey) ?: SrsCard(
            cardKey = conceptKey,
            itemType = SrsItemType.CONCEPT,
            itemId = conceptId,
            moduleId = moduleId
        )
        val conceptOutcome = scheduler.schedule(prevConcept, rating, nowMillis)
        srsRepository.upsertCard(conceptOutcome.updatedCard)
        srsRepository.logReview(
            cardKey = conceptKey,
            rating = rating,
            wasAutoRated = true,
            markedUnsure = false,
            responseTimeMs = responseTimeMs,
            reviewedAt = nowMillis
        )

        // Item-level SRS: track failed exercises explicitly so they come back soon,
        // and advance existing exercise cards when solved cleanly.
        val exKey = SrsCard.key(SrsItemType.EXERCISE, exerciseId)
        val prevExercise = srsRepository.getCard(exKey)
        if (!isCorrect || prevExercise != null) {
            val baseEx = prevExercise ?: SrsCard(
                cardKey = exKey,
                itemType = SrsItemType.EXERCISE,
                itemId = exerciseId,
                moduleId = moduleId
            )
            val exOutcome = scheduler.schedule(baseEx, rating, nowMillis)
            srsRepository.upsertCard(exOutcome.updatedCard)
        }

        return RecordedReviewSnapshot(
            previousConceptCard = prevConcept,
            conceptOutcome = conceptOutcome,
            previousExerciseCard = prevExercise,
            moduleId = moduleId,
            conceptId = conceptId,
            exerciseId = exerciseId
        )
    }

    /**
     * Implements the "War unsicher" compromise button:
     * Re-schedules the just-answered concept from its pre-answer state using HARD instead of GOOD.
     */
    suspend fun downgradeToUnsure(
        snapshot: RecordedReviewSnapshot,
        nowMillis: Long
    ): SrsScheduleOutcome {
        val hardOutcome = scheduler.schedule(snapshot.previousConceptCard, SrsRating.HARD, nowMillis)
        srsRepository.upsertCard(hardOutcome.updatedCard)
        srsRepository.logReview(
            cardKey = snapshot.previousConceptCard.cardKey,
            rating = SrsRating.HARD,
            wasAutoRated = false,
            markedUnsure = true,
            responseTimeMs = 0L,
            reviewedAt = nowMillis
        )
        return hardOutcome
    }
}
