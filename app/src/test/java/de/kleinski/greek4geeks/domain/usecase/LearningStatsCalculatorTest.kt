package de.kleinski.greek4geeks.domain.usecase

import de.kleinski.greek4geeks.domain.model.GrammarCategory
import de.kleinski.greek4geeks.domain.model.GrammarConcept
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.ReviewLog
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsItemType
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.model.SrsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class LearningStatsCalculatorTest {

    @Test
    fun compute_ranksWeaknessesAndStrengthsAndBuilds14DaySeries() {
        val now = 1_700_000_000_000L
        val modules = listOf(
            GrammarModule(
                id = "mod_aspect_01",
                category = GrammarCategory.ASPECT,
                title = "Verb-Aspekt",
                summary = "",
                concepts = listOf(
                    GrammarConcept("c_strong", "Imperfektiv vs. Perfektiv", ""),
                    GrammarConcept("c_weak", "Aorist-Stamm", "")
                ),
                theorySections = emptyList(),
                exercises = emptyList()
            )
        )

        val cards = listOf(
            SrsCard(
                cardKey = SrsCard.key(SrsItemType.CONCEPT, "c_strong"),
                itemType = SrsItemType.CONCEPT,
                itemId = "c_strong",
                moduleId = "mod_aspect_01",
                state = SrsState.REVIEW,
                stability = 12.0,
                difficulty = 4.0,
                reps = 4,
                lapses = 0,
                lastReviewAt = now - 86_400_000L,
                dueAt = now + 86_400_000L * 10
            ),
            SrsCard(
                cardKey = SrsCard.key(SrsItemType.CONCEPT, "c_weak"),
                itemType = SrsItemType.CONCEPT,
                itemId = "c_weak",
                moduleId = "mod_aspect_01",
                state = SrsState.RELEARNING,
                stability = 0.8,
                difficulty = 8.0,
                reps = 3,
                lapses = 2,
                lastReviewAt = now - 3_600_000L,
                dueAt = now
            )
        )

        val logs = listOf(
            ReviewLog(1, SrsCard.key(SrsItemType.CONCEPT, "c_strong"), SrsRating.GOOD, true, false, 1500, now - 1000),
            ReviewLog(2, SrsCard.key(SrsItemType.CONCEPT, "c_strong"), SrsRating.GOOD, true, false, 1200, now - 500),
            ReviewLog(3, SrsCard.key(SrsItemType.CONCEPT, "c_weak"), SrsRating.AGAIN, true, false, 3000, now - 400),
            ReviewLog(4, SrsCard.key(SrsItemType.CONCEPT, "c_weak"), SrsRating.AGAIN, true, false, 2500, now - 200)
        )

        val snapshot = LearningStatsCalculator().compute(modules, cards, logs, now, ZoneOffset.UTC)

        assertEquals(4, snapshot.totalReviews)
        assertEquals(50, snapshot.accuracyPercent)
        assertEquals(1, snapshot.masteredConcepts)
        assertEquals(5, snapshot.categoryStrengths.size)
        assertEquals(14, snapshot.last14Days.size)
        assertEquals("c_weak", snapshot.topWeaknesses.first().conceptId)
        assertEquals("c_strong", snapshot.topStrengths.first().conceptId)
        assertTrue(snapshot.last14Days.last().total == 4)
    }
}
