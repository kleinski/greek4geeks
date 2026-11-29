package de.kleinski.greek4geeks.domain.usecase

import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsItemType
import de.kleinski.greek4geeks.domain.model.TableCategory
import kotlin.random.Random

enum class QuickDrillFocus(val labelDe: String) {
    MIXED("Gemischt"),
    VERBS("Verben"),
    IRREGULAR("Unregelmäßige"),
    NOUNS("Fälle & Nomen"),
    PRONOUNS("Pronomen"),
    WEAK_SPOTS("Schwachstellen")
}

data class QuickDrillCard(
    val id: String,
    val tableTitle: String,
    val lemmaHeader: String,
    val promptLine: String,
    val germanCue: String?,
    val correctAnswer: String,
    val speakText: String,
    val options: List<String>,
    val note: String?,
    val audioPromptText: String? = null
)

/**
 * Generates varied, interleaved rapid-fire drill cards directly from GrammarTables.
 * Zero extra JSON authoring required; prioritizes weak FSRS concepts when requested.
 */
class QuickDrillGenerator(
    private val random: Random = Random.Default
) {
    fun generate(
        tables: List<GrammarTable>,
        focus: QuickDrillFocus,
        srsCards: List<SrsCard> = emptyList(),
        count: Int = 10
    ): List<QuickDrillCard> {
        val drillableTables = tables.filter {
            it.category != TableCategory.ALPHABET && it.category != TableCategory.OTHER
        }

        val candidateTables = when (focus) {
            QuickDrillFocus.MIXED -> drillableTables
            QuickDrillFocus.VERBS -> drillableTables.filter { it.category == TableCategory.VERBS }
            QuickDrillFocus.IRREGULAR -> drillableTables.filter { it.id == "tbl_irregular_verbs" }
            QuickDrillFocus.NOUNS -> drillableTables.filter { it.category == TableCategory.NOUNS }
            QuickDrillFocus.PRONOUNS -> drillableTables.filter { it.category == TableCategory.PRONOUNS }
            QuickDrillFocus.WEAK_SPOTS -> {
                val weakConceptIds = srsCards
                    .filter { it.itemType == SrsItemType.CONCEPT && (it.lapses > 0 || it.stability < 3.0) }
                    .sortedByDescending { it.lapses * 10.0 - it.stability }
                    .map { it.itemId }
                    .toSet()
                val matching = drillableTables.filter { tbl ->
                    tbl.relatedConceptIds.any { it in weakConceptIds }
                }
                if (matching.isNotEmpty()) matching else drillableTables
            }
        }.ifEmpty { drillableTables }

        val allCandidates = mutableListOf<QuickDrillCard>()

        for (table in candidateTables) {
            val allCellTexts = table.rows
                .flatMap { it.cells.values }
                .filter { it.speakable && it.text.isNotBlank() }
                .map { it.text }
                .distinct()

            if (allCellTexts.size < 4) continue

            for (row in table.rows) {
                for (col in table.columns) {
                    val cell = row.cells[col.id] ?: continue
                    if (!cell.speakable || cell.text.isBlank()) continue

                    val distractors = allCellTexts
                        .filter { it != cell.text }
                        .shuffled(random)
                        .take(3)
                    if (distractors.size < 3) continue

                    val options = (distractors + cell.text).shuffled(random)
                    val lemmaHeader = table.lemma?.let { "${it.el} (${it.de})" } ?: table.title

                    allCandidates += QuickDrillCard(
                        id = "${table.id}:${row.id}:${col.id}",
                        tableTitle = table.title,
                        lemmaHeader = lemmaHeader,
                        promptLine = "${row.label} · ${col.shortLabel}",
                        germanCue = cell.de,
                        correctAnswer = cell.text,
                        speakText = cell.speakText ?: cell.text,
                        options = options,
                        note = cell.note
                    )
                }
            }
        }

        return allCandidates.shuffled(random).take(count)
    }
}
