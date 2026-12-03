package de.kleinski.greek4geeks.data.dto

import de.kleinski.greek4geeks.domain.model.AudioChip
import de.kleinski.greek4geeks.domain.model.CompactTheory
import de.kleinski.greek4geeks.domain.model.ContentManifest
import de.kleinski.greek4geeks.domain.model.ContrastOption
import de.kleinski.greek4geeks.domain.model.DeepDiveTheory
import de.kleinski.greek4geeks.domain.model.DialogueLine
import de.kleinski.greek4geeks.domain.model.ExampleSentence
import de.kleinski.greek4geeks.domain.model.Exercise
import de.kleinski.greek4geeks.domain.model.GlossaryEntry
import de.kleinski.greek4geeks.domain.model.GrammarCategory
import de.kleinski.greek4geeks.domain.model.GrammarConcept
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.MiniDialogue
import de.kleinski.greek4geeks.domain.model.ModuleSummary
import de.kleinski.greek4geeks.domain.model.TableCategory
import de.kleinski.greek4geeks.domain.model.TableCell
import de.kleinski.greek4geeks.domain.model.TableCellCoordinate
import de.kleinski.greek4geeks.domain.model.TableColumn
import de.kleinski.greek4geeks.domain.model.TableLemma
import de.kleinski.greek4geeks.domain.model.TableRow
import de.kleinski.greek4geeks.domain.model.TableSummary
import de.kleinski.greek4geeks.domain.model.TerminologyEntry
import de.kleinski.greek4geeks.domain.model.TheorySection
import de.kleinski.greek4geeks.domain.model.VocabEntry
import de.kleinski.greek4geeks.domain.model.VocabSet
import de.kleinski.greek4geeks.domain.model.VocabSetSummary
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ManifestDto(
    val schemaVersion: String,
    val contentVersion: String,
    val updatedAt: String? = null,
    val language: String,
    val targetLanguage: String,
    val modules: List<ModuleSummaryDto>,
    val tables: List<TableSummaryDto>,
    val vocabSets: List<VocabSetSummaryDto> = emptyList()
)

@Serializable
data class VocabSetSummaryDto(
    val id: String,
    val path: String,
    val title: String
)

@Serializable
data class VocabEntryDto(
    val id: String,
    val el: String,
    val de: String,
    val partOfSpeech: String,
    val article: String? = null,
    val extraForm: String? = null,
    val exampleEl: String? = null,
    val exampleDe: String? = null,
    val audioRef: String? = null
)

@Serializable
data class VocabSetDto(
    val schemaVersion: String,
    val id: String,
    val title: String,
    val subtitle: String = "",
    val entries: List<VocabEntryDto> = emptyList(),
    val sharedEntryIds: List<String> = emptyList()
)

@Serializable
data class ModuleSummaryDto(
    val id: String,
    val path: String,
    val order: Int,
    val category: String,
    val title: String,
    val subtitle: String,
    val estimatedMinutes: Int = 5,
    val recommendedPrerequisites: List<String> = emptyList()
)

@Serializable
data class TableSummaryDto(
    val id: String,
    val path: String,
    val category: String,
    val title: String,
    val tags: List<String> = emptyList()
)

@Serializable
data class DialogueLineDto(
    val speaker: String,
    val speakerIndex: Int = 0,
    val el: String,
    val de: String,
    val highlight: String? = null
)

@Serializable
data class MiniDialogueDto(
    val id: String,
    val title: String,
    val situationDe: String,
    val lines: List<DialogueLineDto>
)

@Serializable
data class GrammarModuleDto(
    val schemaVersion: String,
    val id: String,
    val category: String,
    val title: String,
    val summary: String,
    val concepts: List<ConceptDto>,
    val theorySections: List<TheorySectionDto>,
    val exercises: List<ExerciseDto>,
    val dialogues: List<MiniDialogueDto> = emptyList()
)

@Serializable
data class ConceptDto(
    val id: String,
    val title: String,
    val shortRule: String
)

@Serializable
data class AudioChipDto(
    val label: String,
    val speakEl: String,
    val caption: String? = null
)

@Serializable
data class GlossaryFileDto(
    val schemaVersion: String,
    val entries: List<GlossaryEntryDto>
)

@Serializable
data class GlossaryEntryDto(
    val id: String,
    val term: String,
    val everydayLabel: String,
    val explanationDe: String,
    val exampleEl: String? = null,
    val exampleDe: String? = null
)

@Serializable
data class TheorySectionDto(
    val id: String,
    val title: String,
    val conceptIds: List<String>,
    val compact: CompactTheoryDto,
    val deepDive: DeepDiveTheoryDto? = null,
    val tableRefs: List<String> = emptyList(),
    val examples: List<ExampleSentenceDto> = emptyList(),
    val audioChips: List<AudioChipDto> = emptyList()
)

@Serializable
data class CompactTheoryDto(
    val bodyMarkdown: String,
    val keyTakeaways: List<String> = emptyList(),
    val commonPitfalls: List<String> = emptyList()
)

@Serializable
data class DeepDiveTheoryDto(
    val title: String = "Linguistische Vertiefung",
    val bodyMarkdown: String,
    val terminology: List<TerminologyEntryDto> = emptyList()
)

@Serializable
data class TerminologyEntryDto(
    val term: String,
    val greekTerm: String? = null,
    val explanation: String
)

@Serializable
data class ExampleSentenceDto(
    val el: String,
    val de: String,
    val literalDe: String? = null,
    val highlight: String? = null,
    val note: String? = null,
    val audioRef: String? = null
)

@Serializable
data class BlankCellDto(
    val rowId: String,
    val colId: String
)

@Serializable
data class ContrastOptionDto(
    val label: String,
    val sublabel: String? = null,
    val isCorrect: Boolean,
    val feedbackDe: String? = null
)

@Serializable
sealed class ExerciseDto {
    abstract val id: String
    abstract val conceptId: String
    abstract val difficulty: Int
    abstract val promptDe: String
    abstract val hintDe: String?
    abstract val explanationDe: String
    abstract val deepExplanationDe: String?
    abstract val audioRef: String?

    @Serializable
    @SerialName("CLOZE_MC")
    data class ClozeMcDto(
        override val id: String,
        override val conceptId: String,
        override val difficulty: Int,
        override val promptDe: String,
        override val hintDe: String? = null,
        override val explanationDe: String,
        override val deepExplanationDe: String? = null,
        override val audioRef: String? = null,
        val sentenceTemplateEl: String,
        val translationDe: String,
        val options: List<String>,
        val correctOptionIndex: Int
    ) : ExerciseDto()

    @Serializable
    @SerialName("SENTENCE_ORDER")
    data class SentenceOrderDto(
        override val id: String,
        override val conceptId: String,
        override val difficulty: Int,
        override val promptDe: String,
        override val hintDe: String? = null,
        override val explanationDe: String,
        override val deepExplanationDe: String? = null,
        override val audioRef: String? = null,
        val translationDe: String,
        val correctTokens: List<String>,
        val distractorTokens: List<String> = emptyList(),
        val alternativeOrders: List<List<String>> = emptyList()
    ) : ExerciseDto()

    @Serializable
    @SerialName("TABLE_DRILL")
    data class TableDrillDto(
        override val id: String,
        override val conceptId: String,
        override val difficulty: Int,
        override val promptDe: String,
        override val hintDe: String? = null,
        override val explanationDe: String,
        override val deepExplanationDe: String? = null,
        override val audioRef: String? = null,
        val tableRef: String,
        val blankCells: List<BlankCellDto>,
        val extraDistractors: List<String> = emptyList()
    ) : ExerciseDto()

    @Serializable
    @SerialName("CONTRAST_CHOICE")
    data class ContrastChoiceDto(
        override val id: String,
        override val conceptId: String,
        override val difficulty: Int,
        override val promptDe: String,
        override val hintDe: String? = null,
        override val explanationDe: String,
        override val deepExplanationDe: String? = null,
        override val audioRef: String? = null,
        val contextDe: String,
        val sentenceEl: String? = null,
        val choices: List<ContrastOptionDto>
    ) : ExerciseDto()

    @Serializable
    @SerialName("FREE_TEXT")
    data class FreeTextDto(
        override val id: String,
        override val conceptId: String,
        override val difficulty: Int,
        override val promptDe: String,
        override val hintDe: String? = null,
        override val explanationDe: String,
        override val deepExplanationDe: String? = null,
        override val audioRef: String? = null,
        val translationDe: String,
        val acceptedAnswersEl: List<String>,
        val tonosStrictDefault: Boolean = false
    ) : ExerciseDto()
}

@Serializable
data class GrammarTableDto(
    val schemaVersion: String,
    val id: String,
    val category: String,
    val title: String,
    val subtitle: String? = null,
    val lemma: TableLemmaDto? = null,
    val columns: List<TableColumnDto>,
    val rows: List<TableRowDto>,
    val compactNotes: List<String> = emptyList(),
    val deepDiveNotes: List<String> = emptyList(),
    val relatedConceptIds: List<String> = emptyList()
)

@Serializable
data class TableLemmaDto(
    val el: String,
    val de: String,
    val grammarClass: String? = null
)

@Serializable
data class TableColumnDto(
    val id: String,
    val label: String,
    val shortLabel: String? = null
)

@Serializable
data class TableRowDto(
    val id: String,
    val label: String,
    val shortLabel: String? = null,
    val cells: Map<String, TableCellDto>
)

@Serializable
data class TableCellDto(
    val text: String,
    val de: String? = null,
    val speakText: String? = null,
    val stem: String? = null,
    val ending: String? = null,
    val note: String? = null,
    val speakable: Boolean = true,
    val audioRef: String? = null
)

// --- Mappers ---

fun ManifestDto.toDomain() = ContentManifest(
    schemaVersion = schemaVersion,
    contentVersion = contentVersion,
    updatedAt = updatedAt,
    modules = modules.sortedBy { it.order }.map {
        ModuleSummary(
            id = it.id,
            path = it.path,
            order = it.order,
            category = runCatching { GrammarCategory.valueOf(it.category) }.getOrDefault(GrammarCategory.OTHER),
            title = it.title,
            subtitle = it.subtitle,
            estimatedMinutes = it.estimatedMinutes,
            recommendedPrerequisites = it.recommendedPrerequisites
        )
    },
    tables = tables.map {
        TableSummary(
            id = it.id,
            path = it.path,
            category = runCatching { TableCategory.valueOf(it.category) }.getOrDefault(TableCategory.OTHER),
            title = it.title,
            tags = it.tags
        )
    },
    vocabSets = vocabSets.map { VocabSetSummary(it.id, it.path, it.title) }
)

fun VocabSetDto.toDomain() = VocabSet(
    id = id,
    title = title,
    subtitle = subtitle,
    entries = entries.map {
        VocabEntry(
            id = it.id,
            el = it.el,
            de = it.de,
            partOfSpeech = it.partOfSpeech,
            article = it.article,
            extraForm = it.extraForm,
            exampleEl = it.exampleEl,
            exampleDe = it.exampleDe,
            audioRef = it.audioRef
        )
    }
)

fun List<VocabSetDto>.toResolvedDomainSets(): List<VocabSet> {
    val canonicalById = mutableMapOf<String, VocabEntry>()
    val baseSets = map { dto ->
        val domain = dto.toDomain()
        domain.entries.forEach { entry ->
            canonicalById.putIfAbsent(entry.id, entry)
        }
        dto to domain
    }
    return baseSets.map { (dto, domain) ->
        if (dto.sharedEntryIds.isEmpty()) {
            domain
        } else {
            val seenIds = domain.entries.map { it.id }.toMutableSet()
            val sharedEntries = dto.sharedEntryIds.mapNotNull { entryId ->
                if (seenIds.add(entryId)) canonicalById[entryId] else null
            }
            domain.copy(entries = domain.entries + sharedEntries)
        }
    }
}

fun GrammarModuleDto.toDomain() = GrammarModule(
    id = id,
    category = runCatching { GrammarCategory.valueOf(category) }.getOrDefault(GrammarCategory.OTHER),
    title = title,
    summary = summary,
    concepts = concepts.map { GrammarConcept(it.id, it.title, it.shortRule) },
    theorySections = theorySections.map { sec ->
        TheorySection(
            id = sec.id,
            title = sec.title,
            conceptIds = sec.conceptIds,
            compact = CompactTheory(
                bodyMarkdown = sec.compact.bodyMarkdown,
                keyTakeaways = sec.compact.keyTakeaways,
                commonPitfalls = sec.compact.commonPitfalls
            ),
            deepDive = sec.deepDive?.let { dd ->
                DeepDiveTheory(
                    title = dd.title,
                    bodyMarkdown = dd.bodyMarkdown,
                    terminology = dd.terminology.map { TerminologyEntry(it.term, it.greekTerm, it.explanation) }
                )
            },
            tableRefs = sec.tableRefs,
            examples = sec.examples.map {
                ExampleSentence(it.el, it.de, it.literalDe, it.highlight, it.note, it.audioRef)
            },
            audioChips = sec.audioChips.map {
                AudioChip(it.label, it.speakEl, it.caption)
            }
        )
    },
    exercises = exercises.map { it.toDomain() },
    dialogues = dialogues.map { dlg ->
        MiniDialogue(
            id = dlg.id,
            title = dlg.title,
            situationDe = dlg.situationDe,
            lines = dlg.lines.map { DialogueLine(it.speaker, it.speakerIndex, it.el, it.de, it.highlight) }
        )
    }
)

fun ExerciseDto.toDomain(): Exercise = when (this) {
    is ExerciseDto.ClozeMcDto -> Exercise.ClozeMc(
        id = id,
        conceptId = conceptId,
        difficulty = difficulty,
        promptDe = promptDe,
        hintDe = hintDe,
        explanationDe = explanationDe,
        deepExplanationDe = deepExplanationDe,
        audioRef = audioRef,
        sentenceTemplateEl = sentenceTemplateEl,
        translationDe = translationDe,
        options = options,
        correctOptionIndex = correctOptionIndex
    )
    is ExerciseDto.SentenceOrderDto -> Exercise.SentenceOrder(
        id = id,
        conceptId = conceptId,
        difficulty = difficulty,
        promptDe = promptDe,
        hintDe = hintDe,
        explanationDe = explanationDe,
        deepExplanationDe = deepExplanationDe,
        audioRef = audioRef,
        translationDe = translationDe,
        correctTokens = correctTokens,
        distractorTokens = distractorTokens,
        alternativeOrders = alternativeOrders
    )
    is ExerciseDto.TableDrillDto -> Exercise.TableDrill(
        id = id,
        conceptId = conceptId,
        difficulty = difficulty,
        promptDe = promptDe,
        hintDe = hintDe,
        explanationDe = explanationDe,
        deepExplanationDe = deepExplanationDe,
        audioRef = audioRef,
        tableRef = tableRef,
        blankCells = blankCells.map { TableCellCoordinate(it.rowId, it.colId) },
        extraDistractors = extraDistractors
    )
    is ExerciseDto.ContrastChoiceDto -> Exercise.ContrastChoice(
        id = id,
        conceptId = conceptId,
        difficulty = difficulty,
        promptDe = promptDe,
        hintDe = hintDe,
        explanationDe = explanationDe,
        deepExplanationDe = deepExplanationDe,
        audioRef = audioRef,
        contextDe = contextDe,
        sentenceEl = sentenceEl,
        choices = choices.map { ContrastOption(it.label, it.sublabel, it.isCorrect, it.feedbackDe) }
    )
    is ExerciseDto.FreeTextDto -> Exercise.FreeText(
        id = id,
        conceptId = conceptId,
        difficulty = difficulty,
        promptDe = promptDe,
        hintDe = hintDe,
        explanationDe = explanationDe,
        deepExplanationDe = deepExplanationDe,
        audioRef = audioRef,
        translationDe = translationDe,
        acceptedAnswersEl = acceptedAnswersEl,
        tonosStrictDefault = tonosStrictDefault
    )
}

fun GrammarTableDto.toDomain() = GrammarTable(
    id = id,
    category = runCatching { TableCategory.valueOf(category) }.getOrDefault(TableCategory.OTHER),
    title = title,
    subtitle = subtitle,
    lemma = lemma?.let { TableLemma(it.el, it.de, it.grammarClass) },
    columns = columns.map { TableColumn(it.id, it.label, it.shortLabel ?: it.label) },
    rows = rows.map { row ->
        TableRow(
            id = row.id,
            label = row.label,
            shortLabel = row.shortLabel ?: row.label,
            cells = row.cells.mapValues { (_, c) ->
                TableCell(c.text, c.de, c.speakText, c.stem, c.ending, c.note, c.speakable, c.audioRef)
            }
        )
    },
    compactNotes = compactNotes,
    deepDiveNotes = deepDiveNotes,
    relatedConceptIds = relatedConceptIds
)

fun GlossaryFileDto.toDomain(): List<GlossaryEntry> = entries.map {
    GlossaryEntry(
        id = it.id,
        term = it.term,
        everydayLabel = it.everydayLabel,
        explanationDe = it.explanationDe,
        exampleEl = it.exampleEl,
        exampleDe = it.exampleDe
    )
}
