package de.kleinski.greek4geeks.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kleinski.greek4geeks.domain.model.Exercise
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.TableCellCoordinate
import de.kleinski.greek4geeks.domain.usecase.PracticeItem
import de.kleinski.greek4geeks.domain.usecase.RecordedReviewSnapshot
import de.kleinski.greek4geeks.ui.components.buildStyledCellText
import de.kleinski.greek4geeks.ui.theme.GreekSentenceStyle
import de.kleinski.greek4geeks.ui.theme.LocalExtendedColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class AnswerEvaluation(
    val isCorrect: Boolean,
    val usedHint: Boolean,
    val customFeedback: String?,
    val speakableSolution: String?,
    val snapshot: RecordedReviewSnapshot?,
    val markedUnsure: Boolean = false,
    val nextIntervalDays: Double? = null
)

@Composable
fun PracticeScreen(
    items: List<PracticeItem>,
    tablesById: Map<String, GrammarTable>,
    deepDiveDefault: Boolean,
    onRecordAnswer: suspend (
        moduleId: String,
        conceptId: String,
        exerciseId: String,
        isCorrect: Boolean,
        usedHint: Boolean,
        responseTimeMs: Long
    ) -> RecordedReviewSnapshot,
    onMarkUnsure: suspend (RecordedReviewSnapshot) -> Double,
    onSpeak: (String, String?) -> Unit,
    onPracticeSpeak: (String, String?) -> Unit,
    onPlayFeedbackSfx: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val scope = rememberCoroutineScope()
    val queue = remember(items) { mutableStateListOf<PracticeItem>().apply { addAll(items) } }
    var currentIndex by remember(items) { mutableIntStateOf(0) }
    var solvedCount by remember(items) { mutableIntStateOf(0) }
    var firstTryCorrectCount by remember(items) { mutableIntStateOf(0) }
    val retriedIds = remember(items) { mutableStateListOf<String>() }
    val completedIntervals = remember(items) { mutableStateMapOf<String, Double>() }

    if (queue.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Text("Keine passenden Übungen gefunden.", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onClose) { Text("Zurück") }
            }
        }
        return
    }

    if (currentIndex >= queue.size) {
        SessionSummaryScreen(
            totalSolved = solvedCount,
            firstTryCorrect = firstTryCorrectCount,
            conceptIntervals = completedIntervals.toMap(),
            onDone = onClose,
            modifier = modifier
        )
        return
    }

    val currentItem = queue[currentIndex]
    val exercise = currentItem.exercise
    var showHint by remember(currentIndex, exercise.id) { mutableStateOf(false) }
    var evaluation by remember(currentIndex, exercise.id) { mutableStateOf<AnswerEvaluation?>(null) }
    val startedAt = remember(currentIndex, exercise.id) { System.currentTimeMillis() }

    // Per-type interactive state
    var selectedOptionIdx by remember(currentIndex, exercise.id) { mutableStateOf<Int?>(null) }
    val orderedTokens = remember(currentIndex, exercise.id) { mutableStateListOf<String>() }
    val tableAnswers = remember(currentIndex, exercise.id) { mutableStateMapOf<TableCellCoordinate, String>() }
    var activeBlankCell by remember(currentIndex, exercise.id) {
        mutableStateOf((exercise as? Exercise.TableDrill)?.blankCells?.firstOrNull())
    }

    fun submitEvaluation(isCorrect: Boolean, customFeedback: String?, speakable: String?) {
        if (evaluation != null) return
        val elapsed = System.currentTimeMillis() - startedAt
        onPlayFeedbackSfx(isCorrect)
        val isRetry = exercise.id in retriedIds
        if (isCorrect) {
            solvedCount++
            if (!isRetry) firstTryCorrectCount++
        } else if (!isRetry) {
            retriedIds.add(exercise.id)
            queue.add(currentItem)
        }

        // Optimistically show banner immediately, then persist FSRS result
        evaluation = AnswerEvaluation(
            isCorrect = isCorrect,
            usedHint = showHint,
            customFeedback = customFeedback,
            speakableSolution = speakable,
            snapshot = null
        )

        if (!isRetry) {
            scope.launch {
                val snap = onRecordAnswer(
                    currentItem.moduleId,
                    exercise.conceptId,
                    exercise.id,
                    isCorrect,
                    showHint,
                    elapsed
                )
                completedIntervals[currentItem.conceptTitle] = snap.conceptOutcome.intervalDays
                evaluation = evaluation?.copy(
                    snapshot = snap,
                    nextIntervalDays = snap.conceptOutcome.intervalDays
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
        ) {
            // Focus Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Übung beenden",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                LinearProgressIndicator(
                    progress = { (currentIndex.toFloat() / queue.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                if (!exercise.hintDe.isNullOrBlank()) {
                    IconButton(onClick = { showHint = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = "Hinweis anzeigen",
                            tint = if (showHint) LocalExtendedColors.current.unsure else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Spacer(Modifier.width(48.dp))
                }
            }

            // Exercise Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "${currentItem.moduleTitle} · ${currentItem.conceptTitle}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = exercise.promptDe,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (showHint && !exercise.hintDe.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LocalExtendedColors.current.unsureContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Hinweis: ${exercise.hintDe}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                when (exercise) {
                    is Exercise.ClozeMc -> ClozeMcBody(
                        exercise = exercise,
                        selectedIndex = selectedOptionIdx,
                        evaluated = evaluation != null,
                        onSelect = { idx ->
                            selectedOptionIdx = idx
                            val ok = idx == exercise.correctOptionIndex
                            submitEvaluation(ok, null, exercise.solvedSentenceEl)
                        }
                    )

                    is Exercise.ContrastChoice -> ContrastChoiceBody(
                        exercise = exercise,
                        selectedIndex = selectedOptionIdx,
                        evaluated = evaluation != null,
                        onSpeak = onSpeak,
                        onSelect = { idx ->
                            selectedOptionIdx = idx
                            val chosen = exercise.choices[idx]
                            submitEvaluation(chosen.isCorrect, chosen.feedbackDe, exercise.sentenceEl)
                        }
                    )

                    is Exercise.SentenceOrder -> SentenceOrderBody(
                        exercise = exercise,
                        orderedTokens = orderedTokens,
                        evaluated = evaluation != null,
                        onAddToken = { orderedTokens.add(it) },
                        onRemoveTokenAt = { orderedTokens.removeAt(it) }
                    )

                    is Exercise.TableDrill -> {
                        val table = tablesById[exercise.tableRef]
                        if (table != null) {
                            TableDrillBody(
                                exercise = exercise,
                                table = table,
                                answers = tableAnswers,
                                activeCell = activeBlankCell,
                                evaluated = evaluation != null,
                                onSelectBlankCell = { activeBlankCell = it },
                                onPickChip = { chipText ->
                                    val target = activeBlankCell
                                        ?: exercise.blankCells.firstOrNull { it !in tableAnswers }
                                    if (target != null) {
                                        tableAnswers[target] = chipText
                                        activeBlankCell = exercise.blankCells.firstOrNull { it !in tableAnswers }
                                    }
                                },
                                onClearCell = { coord ->
                                    tableAnswers.remove(coord)
                                    activeBlankCell = coord
                                }
                            )
                        }
                    }

                    is Exercise.FreeText -> {
                        Text("Freies Tippen folgt in Version 0.2.0.")
                    }
                }
            }

            // Bottom Action Bar OR Feedback Banner
            val currentEval = evaluation
            if (currentEval == null) {
                val canCheck = when (exercise) {
                    is Exercise.SentenceOrder -> orderedTokens.isNotEmpty()
                    is Exercise.TableDrill -> tableAnswers.size == exercise.blankCells.size
                    else -> false
                }
                if (exercise is Exercise.SentenceOrder || exercise is Exercise.TableDrill) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 2.dp) {
                        Button(
                            onClick = {
                                when (exercise) {
                                    is Exercise.SentenceOrder -> {
                                        val user = orderedTokens.toList()
                                        val valid = user == exercise.correctTokens ||
                                            exercise.alternativeOrders.any { it == user }
                                        submitEvaluation(valid, null, exercise.solvedSentenceEl)
                                    }
                                    is Exercise.TableDrill -> {
                                        val tbl = tablesById[exercise.tableRef]
                                        val allRight = tbl != null && exercise.blankCells.all { coord ->
                                            val expected = tbl.rows.firstOrNull { it.id == coord.rowId }
                                                ?.cells?.get(coord.colId)?.text
                                            tableAnswers[coord] == expected
                                        }
                                        submitEvaluation(allRight, null, null)
                                    }
                                    else -> Unit
                                }
                            },
                            enabled = canCheck,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            Text("Prüfen")
                        }
                    }
                }
            } else {
                FeedbackBanner(
                    eval = currentEval,
                    explanationDe = exercise.explanationDe,
                    deepExplanationDe = if (deepDiveDefault) exercise.deepExplanationDe else null,
                    onSpeak = {
                        currentEval.speakableSolution?.let { onSpeak(it, exercise.audioRef) }
                    },
                    onPracticeSpeak = {
                        currentEval.speakableSolution?.let { onPracticeSpeak(it, null) }
                    },
                    onMarkUnsure = {
                        val snap = currentEval.snapshot
                        if (snap != null && !currentEval.markedUnsure) {
                            scope.launch {
                                val newDays = onMarkUnsure(snap)
                                completedIntervals[currentItem.conceptTitle] = newDays
                                evaluation = evaluation?.copy(
                                    markedUnsure = true,
                                    nextIntervalDays = newDays
                                )
                            }
                        }
                    },
                    onContinue = {
                        currentIndex++
                    }
                )
            }
        }
    }
}

@Composable
private fun ClozeMcBody(
    exercise: Exercise.ClozeMc,
    selectedIndex: Int?,
    evaluated: Boolean,
    onSelect: (Int) -> Unit
) {
    val extended = LocalExtendedColors.current
    val displaySentence = if (selectedIndex != null) {
        exercise.sentenceTemplateEl.replace("___", "[ ${exercise.options[selectedIndex]} ]")
    } else {
        exercise.sentenceTemplateEl.replace("___", "[ ___ ]")
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = displaySentence,
                style = GreekSentenceStyle,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = exercise.translationDe,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // 2-column grid of choice cards
    val rows = exercise.options.chunked(2)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEachIndexed { colIdx, option ->
                    val optionIdx = rowIdx * 2 + colIdx
                    val isSelected = selectedIndex == optionIdx
                    val isCorrectOption = optionIdx == exercise.correctOptionIndex
                    val bgColor = when {
                        !evaluated -> MaterialTheme.colorScheme.surfaceContainerLow
                        isCorrectOption -> extended.correctContainer
                        isSelected -> extended.wrongContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                    val borderColor = when {
                        !evaluated -> MaterialTheme.colorScheme.outlineVariant
                        isCorrectOption -> extended.correct
                        isSelected -> extended.wrong
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !evaluated) { onSelect(optionIdx) },
                        shape = RoundedCornerShape(14.dp),
                        color = bgColor,
                        border = BorderStroke(if (isSelected || (evaluated && isCorrectOption)) 2.dp else 1.dp, borderColor)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 18.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option,
                                style = GreekSentenceStyle.copy(fontWeight = FontWeight.Medium),
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ContrastChoiceBody(
    exercise: Exercise.ContrastChoice,
    selectedIndex: Int?,
    evaluated: Boolean,
    onSpeak: (String, String?) -> Unit,
    onSelect: (Int) -> Unit
) {
    val extended = LocalExtendedColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = exercise.contextDe,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!exercise.sentenceEl.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = exercise.sentenceEl,
                        style = GreekSentenceStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onSpeak(exercise.sentenceEl, exercise.audioRef) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Vorlesen",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        exercise.choices.forEachIndexed { idx, choice ->
            val isSelected = selectedIndex == idx
            val bg = when {
                !evaluated -> MaterialTheme.colorScheme.surfaceContainerLow
                choice.isCorrect -> extended.correctContainer
                isSelected -> extended.wrongContainer
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            val border = when {
                !evaluated -> MaterialTheme.colorScheme.outlineVariant
                choice.isCorrect -> extended.correct
                isSelected -> extended.wrong
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !evaluated) { onSelect(idx) },
                shape = RoundedCornerShape(14.dp),
                color = bg,
                border = BorderStroke(if (isSelected || (evaluated && choice.isCorrect)) 2.dp else 1.dp, border)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = choice.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!choice.sublabel.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = choice.sublabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SentenceOrderBody(
    exercise: Exercise.SentenceOrder,
    orderedTokens: List<String>,
    evaluated: Boolean,
    onAddToken: (String) -> Unit,
    onRemoveTokenAt: (Int) -> Unit
) {
    val pool = remember(exercise.id) {
        (exercise.correctTokens + exercise.distractorTokens).shuffled()
    }
    val remainingPool = remember(pool, orderedTokens.toList()) {
        val used = orderedTokens.toMutableList()
        pool.filter { token ->
            val idx = used.indexOf(token)
            if (idx >= 0) {
                used.removeAt(idx)
                false
            } else {
                true
            }
        }
    }

    Text(
        text = exercise.translationDe,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface
    )

    // Target answer slot area (grows dynamically when chips wrap to multiple lines)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
    ) {
        if (orderedTokens.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp)
                    .padding(12.dp)
            ) {
                Text(
                    text = "Tippe unten auf die Wörter, um den Satz zu bauen",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            FlowRow(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                orderedTokens.forEachIndexed { idx, token ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !evaluated) { onRemoveTokenAt(idx) }
                    ) {
                        Text(
                            text = token,
                            style = GreekSentenceStyle.copy(fontSize = 17.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    // Word Chip Pool
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        remainingPool.forEach { token ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !evaluated) { onAddToken(token) }
            ) {
                Text(
                    text = token,
                    style = GreekSentenceStyle.copy(fontSize = 17.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TableDrillBody(
    exercise: Exercise.TableDrill,
    table: GrammarTable,
    answers: Map<TableCellCoordinate, String>,
    activeCell: TableCellCoordinate?,
    evaluated: Boolean,
    onSelectBlankCell: (TableCellCoordinate) -> Unit,
    onPickChip: (String) -> Unit,
    onClearCell: (TableCellCoordinate) -> Unit
) {
    val extended = LocalExtendedColors.current
    val blankSet = remember(exercise.id) { exercise.blankCells.toSet() }
    val chipOptions = remember(exercise.id, table.id) {
        val correctTexts = exercise.blankCells.mapNotNull { coord ->
            table.rows.firstOrNull { it.id == coord.rowId }?.cells?.get(coord.colId)?.text
        }
        (correctTexts + exercise.extraDistractors).distinct().shuffled()
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        val hScroll = rememberScrollState()
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Form",
                    modifier = Modifier.width(68.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
                    table.columns.forEach { col ->
                        Text(
                            text = col.shortLabel,
                            modifier = Modifier.width(126.dp).padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            table.rows.forEachIndexed { idx, row ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.shortLabel,
                        modifier = Modifier.width(68.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(hScroll),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        table.columns.forEach { col ->
                            val coord = TableCellCoordinate(row.id, col.id)
                            val cell = row.cells[col.id]
                            if (coord in blankSet && cell != null) {
                                val filled = answers[coord]
                                val isActive = coord == activeCell && !evaluated
                                val isCorrect = evaluated && filled == cell.text
                                val slotBg = when {
                                    evaluated && isCorrect -> extended.correctContainer
                                    evaluated && !isCorrect -> extended.wrongContainer
                                    isActive -> MaterialTheme.colorScheme.primaryContainer
                                    filled != null -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val slotBorder = when {
                                    evaluated && isCorrect -> extended.correct
                                    evaluated && !isCorrect -> extended.wrong
                                    isActive -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = slotBg,
                                    border = BorderStroke(if (isActive) 2.dp else 1.dp, slotBorder),
                                    modifier = Modifier
                                        .width(126.dp)
                                        .padding(horizontal = 3.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = !evaluated) {
                                            if (filled != null) onClearCell(coord) else onSelectBlankCell(coord)
                                        }
                                ) {
                                    Text(
                                        text = filled ?: "___",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp)
                                    )
                                }
                            } else {
                                Box(modifier = Modifier.width(126.dp).padding(horizontal = 4.dp)) {
                                    if (cell != null) {
                                        Text(
                                            text = buildStyledCellText(cell, extended.endingHighlight),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Text(
        text = "Wähle eine Lücke und tippe auf die passende Form:",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        chipOptions.forEach { chip ->
            val alreadyUsed = chip in answers.values
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (alreadyUsed) {
                    MaterialTheme.colorScheme.surfaceContainerLow
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !evaluated && !alreadyUsed) { onPickChip(chip) }
            ) {
                Text(
                    text = chip,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (alreadyUsed) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun FeedbackBanner(
    eval: AnswerEvaluation,
    explanationDe: String,
    deepExplanationDe: String?,
    onSpeak: () -> Unit,
    onPracticeSpeak: () -> Unit,
    onMarkUnsure: () -> Unit,
    onContinue: () -> Unit
) {
    val extended = LocalExtendedColors.current
    val bg = if (eval.isCorrect) extended.correctContainer else extended.wrongContainer
    val titleColor = if (eval.isCorrect) extended.onCorrectContainer else extended.onWrongContainer

    Surface(
        color = bg,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (eval.isCorrect) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    tint = titleColor
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (eval.isCorrect) "Richtig" else "Nicht ganz",
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    modifier = Modifier.weight(1f)
                )
                if (!eval.speakableSolution.isNullOrBlank()) {
                    IconButton(onClick = onSpeak) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Lösung vorlesen",
                            tint = titleColor
                        )
                    }
                    IconButton(onClick = onPracticeSpeak) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Lösung nachsprechen",
                            tint = titleColor
                        )
                    }
                }
            }

            Text(
                text = eval.customFeedback ?: explanationDe,
                style = MaterialTheme.typography.bodyMedium,
                color = titleColor
            )

            if (!deepExplanationDe.isNullOrBlank()) {
                Text(
                    text = deepExplanationDe,
                    style = MaterialTheme.typography.bodySmall,
                    color = titleColor.copy(alpha = 0.85f)
                )
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (eval.isCorrect && !eval.usedHint && eval.snapshot != null) {
                    OutlinedButton(
                        onClick = onMarkUnsure,
                        enabled = !eval.markedUnsure,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (eval.markedUnsure) "Kürzer geplant" else "War unsicher")
                    }
                }
                Button(
                    onClick = onContinue,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Weiter")
                }
            }
        }
    }
}

@Composable
private fun SessionSummaryScreen(
    totalSolved: Int,
    firstTryCorrect: Int,
    conceptIntervals: Map<String, Double>,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(20.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Übungsrunde abgeschlossen",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "$firstTryCorrect von $totalSolved Aufgaben direkt im ersten Versuch gelöst.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (conceptIntervals.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Nächste FSRS-Wiederholungen",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    conceptIntervals.forEach { (concept, days) ->
                        val label = when {
                            days < 0.1 -> "heute (kurzes Intervall)"
                            days < 1.5 -> "morgen (1 Tag)"
                            else -> "in ${days.roundToInt()} Tagen"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = concept,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Fertig")
                }
            }
        }
    }
}
