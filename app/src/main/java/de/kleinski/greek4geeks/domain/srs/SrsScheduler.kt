package de.kleinski.greek4geeks.domain.srs

import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.model.SrsScheduleOutcome

interface SrsScheduler {
    fun schedule(
        card: SrsCard,
        rating: SrsRating,
        nowMillis: Long
    ): SrsScheduleOutcome

    fun retrievability(card: SrsCard, nowMillis: Long): Double
}
