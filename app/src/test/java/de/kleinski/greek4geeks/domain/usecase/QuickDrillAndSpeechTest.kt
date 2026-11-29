package de.kleinski.greek4geeks.domain.usecase

import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.TableCategory
import de.kleinski.greek4geeks.domain.model.TableCell
import de.kleinski.greek4geeks.domain.model.TableColumn
import de.kleinski.greek4geeks.domain.model.TableRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuickDrillAndSpeechTest {

    @Test
    fun speechEvaluator_matchesGreekIgnoringTonosAndPunctuation() {
        val result = SpeechMatchEvaluator.evaluate(
            targetEl = "Μου το έδωσε χθες!",
            recognizedEl = "μου το εδωσε χθες"
        )
        assertTrue(result.passed)
        assertEquals(1.0f, result.score, 0.001f)
        assertTrue(result.wordMatches.all { it.matched })
    }

    @Test
    fun speechEvaluator_detectsMissingOrWrongWords() {
        val result = SpeechMatchEvaluator.evaluate(
            targetEl = "Θέλω να πιω έναν καφέ.",
            recognizedEl = "Θέλω ένα τσάι"
        )
        assertFalse(result.passed)
        assertTrue(result.wordMatches.first().matched)
        assertFalse(result.wordMatches.last().matched)
    }

    @Test
    fun quickDrillGenerator_producesDistinctOptionsIncludingCorrectAnswer() {
        val table = GrammarTable(
            id = "tbl_test",
            category = TableCategory.VERBS,
            title = "Test",
            subtitle = null,
            lemma = null,
            columns = listOf(TableColumn("pres", "Präsens", "Präsens")),
            rows = listOf(
                TableRow("1sg", "εγώ", "εγώ", mapOf("pres" to TableCell("γράφω", "ich schreibe", null, null, null, null, true, null))),
                TableRow("2sg", "εσύ", "εσύ", mapOf("pres" to TableCell("γράφεις", "du schreibst", null, null, null, null, true, null))),
                TableRow("3sg", "αυτός", "αυτός", mapOf("pres" to TableCell("γράφει", "er schreibt", null, null, null, null, true, null))),
                TableRow("1pl", "εμείς", "εμείς", mapOf("pres" to TableCell("γράφουμε", "wir schreiben", null, null, null, null, true, null)))
            ),
            compactNotes = emptyList(),
            deepDiveNotes = emptyList(),
            relatedConceptIds = emptyList()
        )

        val cards = QuickDrillGenerator(Random(42)).generate(
            tables = listOf(table),
            focus = QuickDrillFocus.VERBS,
            count = 4
        )
        assertEquals(4, cards.size)
        cards.forEach { card ->
            assertEquals(4, card.options.size)
            assertEquals(4, card.options.toSet().size)
            assertTrue(card.correctAnswer in card.options)
        }
    }
}
