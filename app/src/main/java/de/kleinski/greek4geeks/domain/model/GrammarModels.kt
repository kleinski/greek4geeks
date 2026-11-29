package de.kleinski.greek4geeks.domain.model

enum class GrammarCategory(val displayNameDe: String) {
    ASPECT("Verb-Aspekt"),
    PASSIVE("Passiv / Mediopassiv"),
    CASES("Deklination & Fälle"),
    CLITICS("Klitische Pronomen"),
    SYNTAX("Satzbau"),
    OTHER("Sonstiges")
}

enum class TableCategory(val displayNameDe: String) {
    VERBS("Verben"),
    NOUNS("Nomen"),
    ADJECTIVES("Adjektive"),
    PRONOUNS("Pronomen"),
    ARTICLES("Artikel"),
    ALPHABET("Alphabet & Laute"),
    OTHER("Sonstiges")
}

data class GlossaryEntry(
    val id: String,
    val term: String,
    val everydayLabel: String,
    val explanationDe: String,
    val exampleEl: String?,
    val exampleDe: String?
)

data class AudioChip(
    val label: String,
    val speakEl: String,
    val caption: String?
)

data class DialogueLine(
    val speaker: String,
    val speakerIndex: Int,
    val el: String,
    val de: String,
    val highlight: String? = null
)

data class MiniDialogue(
    val id: String,
    val title: String,
    val situationDe: String,
    val lines: List<DialogueLine>
)

data class ContentManifest(
    val schemaVersion: String,
    val contentVersion: String,
    val updatedAt: String?,
    val modules: List<ModuleSummary>,
    val tables: List<TableSummary>,
    val vocabSets: List<VocabSetSummary> = emptyList()
)

data class VocabSetSummary(
    val id: String,
    val path: String,
    val title: String
)

data class VocabEntry(
    val id: String,
    val el: String,
    val de: String,
    val partOfSpeech: String,
    val article: String? = null,
    val extraForm: String? = null,
    val exampleEl: String? = null,
    val exampleDe: String? = null,
    val audioRef: String? = null
) {
    val displayEl: String
        get() = if (!article.isNullOrBlank()) "$article $el" else el
}

data class VocabSet(
    val id: String,
    val title: String,
    val subtitle: String,
    val entries: List<VocabEntry>
)

data class ModuleSummary(
    val id: String,
    val path: String,
    val order: Int,
    val category: GrammarCategory,
    val title: String,
    val subtitle: String,
    val estimatedMinutes: Int,
    val recommendedPrerequisites: List<String>
)

data class TableSummary(
    val id: String,
    val path: String,
    val category: TableCategory,
    val title: String,
    val tags: List<String>
)

data class GrammarModule(
    val id: String,
    val category: GrammarCategory,
    val title: String,
    val summary: String,
    val concepts: List<GrammarConcept>,
    val theorySections: List<TheorySection>,
    val exercises: List<Exercise>,
    val dialogues: List<MiniDialogue> = emptyList()
)

data class GrammarConcept(
    val id: String,
    val title: String,
    val shortRule: String
)

data class TheorySection(
    val id: String,
    val title: String,
    val conceptIds: List<String>,
    val compact: CompactTheory,
    val deepDive: DeepDiveTheory?,
    val tableRefs: List<String>,
    val examples: List<ExampleSentence>,
    val audioChips: List<AudioChip> = emptyList()
)

data class CompactTheory(
    val bodyMarkdown: String,
    val keyTakeaways: List<String>,
    val commonPitfalls: List<String>
)

data class DeepDiveTheory(
    val title: String,
    val bodyMarkdown: String,
    val terminology: List<TerminologyEntry>
)

data class TerminologyEntry(
    val term: String,
    val greekTerm: String?,
    val explanation: String
)

data class ExampleSentence(
    val el: String,
    val de: String,
    val literalDe: String?,
    val highlight: String?,
    val note: String?,
    val audioRef: String?
)

data class GrammarTable(
    val id: String,
    val category: TableCategory,
    val title: String,
    val subtitle: String?,
    val lemma: TableLemma?,
    val columns: List<TableColumn>,
    val rows: List<TableRow>,
    val compactNotes: List<String>,
    val deepDiveNotes: List<String>,
    val relatedConceptIds: List<String>
)

data class TableLemma(
    val el: String,
    val de: String,
    val grammarClass: String?
)

data class TableColumn(
    val id: String,
    val label: String,
    val shortLabel: String
)

data class TableRow(
    val id: String,
    val label: String,
    val shortLabel: String,
    val cells: Map<String, TableCell>
)

data class TableCell(
    val text: String,
    val de: String? = null,
    val speakText: String? = null,
    val stem: String?,
    val ending: String?,
    val note: String?,
    val speakable: Boolean,
    val audioRef: String?
)

data class TableCellCoordinate(
    val rowId: String,
    val colId: String
)

data class ContrastOption(
    val label: String,
    val sublabel: String?,
    val isCorrect: Boolean,
    val feedbackDe: String?
)

sealed interface Exercise {
    val id: String
    val conceptId: String
    val difficulty: Int
    val promptDe: String
    val hintDe: String?
    val explanationDe: String
    val deepExplanationDe: String?
    val audioRef: String?

    data class ClozeMc(
        override val id: String,
        override val conceptId: String,
        override val difficulty: Int,
        override val promptDe: String,
        override val hintDe: String?,
        override val explanationDe: String,
        override val deepExplanationDe: String?,
        override val audioRef: String?,
        val sentenceTemplateEl: String,
        val translationDe: String,
        val options: List<String>,
        val correctOptionIndex: Int
    ) : Exercise {
        val solvedSentenceEl: String
            get() = sentenceTemplateEl.replace("___", options.getOrElse(correctOptionIndex) { "" })
    }

    data class SentenceOrder(
        override val id: String,
        override val conceptId: String,
        override val difficulty: Int,
        override val promptDe: String,
        override val hintDe: String?,
        override val explanationDe: String,
        override val deepExplanationDe: String?,
        override val audioRef: String?,
        val translationDe: String,
        val correctTokens: List<String>,
        val distractorTokens: List<String>,
        val alternativeOrders: List<List<String>>
    ) : Exercise {
        val solvedSentenceEl: String
            get() = correctTokens.joinToString(" ")
    }

    data class TableDrill(
        override val id: String,
        override val conceptId: String,
        override val difficulty: Int,
        override val promptDe: String,
        override val hintDe: String?,
        override val explanationDe: String,
        override val deepExplanationDe: String?,
        override val audioRef: String?,
        val tableRef: String,
        val blankCells: List<TableCellCoordinate>,
        val extraDistractors: List<String>
    ) : Exercise

    data class ContrastChoice(
        override val id: String,
        override val conceptId: String,
        override val difficulty: Int,
        override val promptDe: String,
        override val hintDe: String?,
        override val explanationDe: String,
        override val deepExplanationDe: String?,
        override val audioRef: String?,
        val contextDe: String,
        val sentenceEl: String?,
        val choices: List<ContrastOption>
    ) : Exercise

    data class FreeText(
        override val id: String,
        override val conceptId: String,
        override val difficulty: Int,
        override val promptDe: String,
        override val hintDe: String?,
        override val explanationDe: String,
        override val deepExplanationDe: String?,
        override val audioRef: String?,
        val translationDe: String,
        val acceptedAnswersEl: List<String>,
        val tonosStrictDefault: Boolean
    ) : Exercise
}
