package de.kleinski.greek4geeks.domain.srs

import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.model.SrsScheduleOutcome
import de.kleinski.greek4geeks.domain.model.SrsState
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure-Kotlin FSRS-4.5 scheduler implementation.
 * Uses standard open-source FSRS default weights and power-law forgetting curve.
 */
class FsrsScheduler(
    private val desiredRetention: Double = 0.90,
    private val maximumIntervalDays: Double = 365.0,
    private val w: DoubleArray = DEFAULT_WEIGHTS
) : SrsScheduler {

    override fun schedule(
        card: SrsCard,
        rating: SrsRating,
        nowMillis: Long
    ): SrsScheduleOutcome {
        val elapsedDays = if (card.lastReviewAt == null) {
            0.0
        } else {
            max(0.0, (nowMillis - card.lastReviewAt).toDouble() / MILLIS_PER_DAY)
        }

        val nextState: SrsState
        val nextStability: Double
        val nextDifficulty: Double
        val nextLapses: Int
        val scheduledDays: Double

        if (card.state == SrsState.NEW || card.reps == 0) {
            nextDifficulty = initDifficulty(rating)
            nextStability = initStability(rating)
            nextLapses = if (rating == SrsRating.AGAIN) card.lapses + 1 else card.lapses
            nextState = when (rating) {
                SrsRating.AGAIN -> SrsState.LEARNING
                SrsRating.HARD -> SrsState.LEARNING
                SrsRating.GOOD -> SrsState.REVIEW
                SrsRating.EASY -> SrsState.REVIEW
            }
            scheduledDays = when (rating) {
                SrsRating.AGAIN -> 10.0 / 1440.0 // 10 minutes
                SrsRating.HARD -> max(0.5, nextInterval(nextStability) * 0.5)
                SrsRating.GOOD -> max(1.0, nextInterval(nextStability))
                SrsRating.EASY -> max(3.0, nextInterval(nextStability))
            }
        } else {
            val r = forgettingCurve(elapsedDays, max(0.1, card.stability))
            nextDifficulty = nextDifficulty(card.difficulty, rating)
            if (rating == SrsRating.AGAIN) {
                nextLapses = card.lapses + 1
                nextState = SrsState.RELEARNING
                nextStability = nextForgetStability(nextDifficulty, max(0.1, card.stability), r)
                scheduledDays = 10.0 / 1440.0 // 10 minutes
            } else {
                nextLapses = card.lapses
                nextState = SrsState.REVIEW
                nextStability = nextRecallStability(nextDifficulty, max(0.1, card.stability), r, rating)
                val rawInterval = nextInterval(nextStability)
                scheduledDays = when (rating) {
                    SrsRating.HARD -> max(1.0, min(rawInterval, max(1.0, card.scheduledDays * 1.2)))
                    SrsRating.GOOD -> max(1.0, rawInterval)
                    SrsRating.EASY -> max(rawInterval, card.scheduledDays + 1.0)
                    SrsRating.AGAIN -> 10.0 / 1440.0
                }
            }
        }

        val clampedDays = min(maximumIntervalDays, scheduledDays)
        val dueAt = nowMillis + (clampedDays * MILLIS_PER_DAY).toLong()

        val updated = card.copy(
            state = nextState,
            stability = nextStability,
            difficulty = nextDifficulty,
            elapsedDays = elapsedDays,
            scheduledDays = clampedDays,
            reps = card.reps + 1,
            lapses = nextLapses,
            lastReviewAt = nowMillis,
            dueAt = dueAt
        )
        return SrsScheduleOutcome(
            updatedCard = updated,
            rating = rating,
            intervalDays = clampedDays
        )
    }

    override fun retrievability(card: SrsCard, nowMillis: Long): Double {
        if (card.state == SrsState.NEW || card.lastReviewAt == null || card.stability <= 0.0) {
            return 0.0
        }
        val elapsedDays = max(0.0, (nowMillis - card.lastReviewAt).toDouble() / MILLIS_PER_DAY)
        return forgettingCurve(elapsedDays, card.stability)
    }

    private fun initStability(rating: SrsRating): Double {
        return max(0.1, w[rating.value - 1])
    }

    private fun initDifficulty(rating: SrsRating): Double {
        val d = w[4] - exp(w[5] * (rating.value - 1)) + 1.0
        return d.coerceIn(1.0, 10.0)
    }

    private fun nextDifficulty(currentD: Double, rating: SrsRating): Double {
        val delta = -w[6] * (rating.value - 3.0)
        val nextD = currentD + delta
        val meanReverted = w[7] * initDifficulty(SrsRating.GOOD) + (1.0 - w[7]) * nextD
        return meanReverted.coerceIn(1.0, 10.0)
    }

    private fun nextRecallStability(
        d: Double,
        s: Double,
        r: Double,
        rating: SrsRating
    ): Double {
        val hardPenalty = if (rating == SrsRating.HARD) w[15] else 1.0
        val easyBonus = if (rating == SrsRating.EASY) w[16] else 1.0
        val growth = exp(w[8]) *
            (11.0 - d) *
            s.pow(-w[9]) *
            (exp(w[10] * (1.0 - r)) - 1.0) *
            hardPenalty *
            easyBonus
        return max(0.1, s * (1.0 + growth))
    }

    private fun nextForgetStability(d: Double, s: Double, r: Double): Double {
        val nextS = w[11] *
            d.pow(-w[12]) *
            ((s + 1.0).pow(w[13]) - 1.0) *
            exp(w[14] * (1.0 - r))
        return max(0.1, min(s, nextS))
    }

    private fun forgettingCurve(elapsedDays: Double, stability: Double): Double {
        return (1.0 + FACTOR * elapsedDays / stability).pow(DECAY)
    }

    private fun nextInterval(stability: Double): Double {
        val interval = (stability / FACTOR) * (desiredRetention.pow(1.0 / DECAY) - 1.0)
        return max(1.0, interval.roundToInt().toDouble())
    }

    companion object {
        private const val DECAY = -0.5
        private const val FACTOR = 19.0 / 81.0
        private const val MILLIS_PER_DAY = 86_400_000.0

        val DEFAULT_WEIGHTS = doubleArrayOf(
            0.4072, 1.1829, 3.1262, 15.4722,
            7.2102, 0.5316, 1.0651, 0.0234,
            1.616, 0.1544, 1.0824, 1.9813,
            0.0953, 0.2975, 2.2042, 0.2407,
            2.9466
        )
    }
}
