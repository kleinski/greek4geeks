package de.kleinski.greek4geeks.domain.usecase

import de.kleinski.greek4geeks.domain.model.VocabEntry
import de.kleinski.greek4geeks.domain.model.VocabSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SpecialTrainerGeneratorTest {

    private val generator = SpecialTrainerGenerator(random = Random(7))

    @Test
    fun greekNumbers_formatCoreEdgeCasesCorrectly() {
        assertEquals("μηδέν", generator.greekNumberNeuter(0))
        assertEquals("δώδεκα", generator.greekNumberNeuter(12))
        assertEquals("είκοσι τέσσερα", generator.greekNumberNeuter(24))
        assertEquals("εκατό", generator.greekNumberNeuter(100))
        assertEquals("εκατόν πενήντα", generator.greekNumberNeuter(150))
        assertEquals("διακόσια πενήντα", generator.greekNumberNeuter(250))
    }

    @Test
    fun allNonTableSpecialTrainers_generateValidCards() {
        val vocabSets = listOf(
            VocabSet(
                id = "v1",
                title = "Test",
                subtitle = "",
                entries = listOf(
                    VocabEntry("1", "καφές", "Kaffee", "Nomen", "ο"),
                    VocabEntry("2", "πόρτα", "Tür", "Nomen", "η"),
                    VocabEntry("3", "βιβλίο", "Buch", "Nomen", "το")
                )
            )
        )

        val types = listOf(
            SpecialTrainerType.TIME,
            SpecialTrainerType.NUMBERS,
            SpecialTrainerType.UNITS,
            SpecialTrainerType.ARTICLE_BLITZ,
            SpecialTrainerType.CALENDAR,
            SpecialTrainerType.PRICES_SHOPPING,
            SpecialTrainerType.DIRECTIONS,
            SpecialTrainerType.PRONOUNS
        )

        types.forEach { type ->
            val cards = generator.generate(type, emptyList(), vocabSets, count = 5)
            assertTrue("Expected cards for $type", cards.isNotEmpty())
            cards.forEach { card ->
                assertTrue("Correct answer missing in options for $type", card.correctAnswer in card.options)
                assertTrue("Expected >= 3 options for $type", card.options.size >= 3)
            }
        }
    }
}
