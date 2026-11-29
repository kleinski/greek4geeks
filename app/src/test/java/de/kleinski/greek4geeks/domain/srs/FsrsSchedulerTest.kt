package de.kleinski.greek4geeks.domain.srs

import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsItemType
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.model.SrsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsSchedulerTest {

    private val scheduler = FsrsScheduler()
    private val dayMs = 86_400_000L

    private fun newConceptCard() = SrsCard(
        cardKey = SrsCard.key(SrsItemType.CONCEPT, "concept_aspect_contrast"),
        itemType = SrsItemType.CONCEPT,
        itemId = "concept_aspect_contrast",
        moduleId = "mod_aspect_01"
    )

    @Test
    fun newCard_ratedGood_schedulesReviewAndGrowsStability() {
        val now = 1_700_000_000_000L
        val first = scheduler.schedule(newConceptCard(), SrsRating.GOOD, now)

        assertEquals(SrsState.REVIEW, first.updatedCard.state)
        assertEquals(1, first.updatedCard.reps)
        assertTrue("Expected positive interval >= 1 day", first.intervalDays >= 1.0)
        assertTrue(first.updatedCard.dueAt > now)

        val secondReviewTime = first.updatedCard.dueAt
        val second = scheduler.schedule(first.updatedCard, SrsRating.GOOD, secondReviewTime)
        assertTrue(
            "Stability should grow after successful recall",
            second.updatedCard.stability > first.updatedCard.stability
        )
        assertTrue(
            "Second interval should exceed first interval",
            second.intervalDays > first.intervalDays
        )
    }

    @Test
    fun newCard_ratedAgain_entersLearningWithShortInterval() {
        val now = 1_700_000_000_000L
        val outcome = scheduler.schedule(newConceptCard(), SrsRating.AGAIN, now)

        assertEquals(SrsState.LEARNING, outcome.updatedCard.state)
        assertEquals(1, outcome.updatedCard.lapses)
        assertTrue("AGAIN should schedule within minutes, not days", outcome.intervalDays < 0.05)
    }

    @Test
    fun hardRating_producesShorterIntervalThanGood() {
        val now = 1_700_000_000_000L
        val good = scheduler.schedule(newConceptCard(), SrsRating.GOOD, now)
        val hard = scheduler.schedule(newConceptCard(), SrsRating.HARD, now)

        assertTrue(
            "HARD interval (${hard.intervalDays}) should be shorter than GOOD (${good.intervalDays})",
            hard.intervalDays < good.intervalDays
        )
    }

    @Test
    fun reviewCard_lapseIncreasesLapsesAndEntersRelearning() {
        val now = 1_700_000_000_000L
        val first = scheduler.schedule(newConceptCard(), SrsRating.GOOD, now)
        val lapsed = scheduler.schedule(first.updatedCard, SrsRating.AGAIN, now + 5 * dayMs)

        assertEquals(SrsState.RELEARNING, lapsed.updatedCard.state)
        assertEquals(1, lapsed.updatedCard.lapses)
        assertTrue(lapsed.updatedCard.stability <= first.updatedCard.stability)
    }
}
