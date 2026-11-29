package de.kleinski.greek4geeks.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kleinski.greek4geeks.domain.model.AudioChip
import de.kleinski.greek4geeks.domain.model.ExampleSentence
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.MiniDialogue
import de.kleinski.greek4geeks.domain.model.TableCategory
import de.kleinski.greek4geeks.domain.model.TableCell
import de.kleinski.greek4geeks.ui.theme.GreekSentenceStyle
import de.kleinski.greek4geeks.ui.theme.LocalExtendedColors

/**
 * Renders lightweight Markdown (**bold**, *italic*, `code`) cleanly without external libraries.
 */
@Composable
fun FormattedMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    val highlightColor = LocalExtendedColors.current.endingHighlight
    val annotated = remember(markdown, highlightColor) {
        parseSimpleMarkdown(markdown, highlightColor)
    }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = modifier
    )
}

private fun parseSimpleMarkdown(input: String, accentColor: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < input.length) {
        when {
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(input.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(input[i++])
                }
            }
            input[i] == '*' -> {
                val end = input.indexOf('*', i + 1)
                if (end != -1 && !input.startsWith("* ", i)) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(input.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(input[i++])
                }
            }
            input[i] == '`' -> {
                val end = input.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = accentColor)) {
                        append(input.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(input[i++])
                }
            }
            else -> append(input[i++])
        }
    }
}

@Composable
fun ExampleSentenceCard(
    example: ExampleSentence,
    onSpeak: (String, String?) -> Unit,
    onPracticeSpeak: ((String, String?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val greekAnnotated = remember(example.el, example.highlight, extended.endingHighlight) {
                    buildAnnotatedString {
                        val hl = example.highlight
                        if (!hl.isNullOrBlank()) {
                            val idx = example.el.indexOf(hl)
                            if (idx >= 0) {
                                append(example.el.substring(0, idx))
                                withStyle(
                                    SpanStyle(
                                        color = extended.endingHighlight,
                                        fontWeight = FontWeight.Bold
                                    )
                                ) {
                                    append(hl)
                                }
                                append(example.el.substring(idx + hl.length))
                            } else {
                                append(example.el)
                            }
                        } else {
                            append(example.el)
                        }
                    }
                }
                Text(
                    text = greekAnnotated,
                    style = GreekSentenceStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onSpeak(example.el, example.audioRef) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Vorlesen",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (onPracticeSpeak != null) {
                    IconButton(onClick = { onPracticeSpeak(example.el, example.de) }) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Nachsprechen",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
            if (!example.literalDe.isNullOrBlank()) {
                Text(
                    text = example.literalDe,
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
            }
            Text(
                text = example.de,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!example.note.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = example.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioChipsCard(
    chips: List<AudioChip>,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (chips.isEmpty()) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Hörbeispiele (antippen zum Anhören)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                chips.forEach { chip ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSpeak(chip.speakEl) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Anhören",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = chip.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (!chip.caption.isNullOrBlank()) {
                                    Text(
                                        text = chip.caption,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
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

@Composable
fun DialogueCard(
    dialogue: MiniDialogue,
    onPlayDialogue: (List<Pair<Int, String>>) -> Unit,
    onSpeakLine: (String, Int) -> Unit,
    onPracticeSpeak: (String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    var showGerman by remember(dialogue.id) { mutableStateOf(true) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Forum,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dialogue.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = dialogue.situationDe,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { onPlayDialogue(dialogue.lines.map { it.speakerIndex to it.el }) },
                    label = { Text("Dialog abspielen") },
                    leadingIcon = {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                FilterChip(
                    selected = showGerman,
                    onClick = { showGerman = !showGerman },
                    label = { Text("Deutsch") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
            }

            dialogue.lines.forEach { line ->
                val isSpeakerA = line.speakerIndex % 2 == 0
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSpeakerA) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (isSpeakerA) 0.dp else 18.dp,
                            end = if (isSpeakerA) 18.dp else 0.dp
                        )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = line.speaker,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSpeakerA) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val styledEl = remember(line.el, line.highlight, extended.endingHighlight) {
                                buildAnnotatedString {
                                    val hl = line.highlight
                                    if (!hl.isNullOrBlank()) {
                                        val idx = line.el.indexOf(hl)
                                        if (idx >= 0) {
                                            append(line.el.substring(0, idx))
                                            withStyle(
                                                SpanStyle(
                                                    color = extended.endingHighlight,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            ) {
                                                append(hl)
                                            }
                                            append(line.el.substring(idx + hl.length))
                                        } else {
                                            append(line.el)
                                        }
                                    } else {
                                        append(line.el)
                                    }
                                }
                            }
                            Text(
                                text = styledEl,
                                style = GreekSentenceStyle.copy(fontSize = 17.sp, lineHeight = 24.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onSpeakLine(line.el, line.speakerIndex) }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Zeile anhören",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { onPracticeSpeak(line.el, line.de) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Zeile nachsprechen",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (showGerman) {
                            Text(
                                text = line.de,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GrammarTableCard(
    table: GrammarTable,
    onSpeak: (String, String?) -> Unit,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true
) {
    val extended = LocalExtendedColors.current
    var activeNote by remember(table.id) { mutableStateOf<String?>(null) }
    val hasGerman = remember(table.id) {
        table.rows.any { row -> row.cells.values.any { !it.de.isNullOrBlank() } }
    }
    var showGermanInline by remember(table.id) {
        mutableStateOf(table.category == TableCategory.ALPHABET)
    }
    var showGermanOverlay by remember(table.id) { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (showHeader) {
                Text(
                    text = table.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                table.lemma?.let { lemma ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${lemma.el} — ${lemma.de}" +
                            (lemma.grammarClass?.let { " ($it)" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (hasGerman && table.category != TableCategory.ALPHABET) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = showGermanInline,
                            onClick = { showGermanInline = !showGermanInline },
                            label = { Text("Deutsch einblenden") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                        AssistChip(
                            onClick = { showGermanOverlay = true },
                            label = { Text("DE-Übersicht") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.TableChart,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            val hScroll = rememberScrollState()
            Column {
                // Header Row (row label pinned left)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (table.category == TableCategory.ALPHABET) "Zeichen" else "Form",
                        modifier = Modifier.width(74.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
                        table.columns.forEach { col ->
                            Text(
                                text = col.shortLabel,
                                modifier = Modifier.width(138.dp).padding(horizontal = 4.dp),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                table.rows.forEachIndexed { idx, row ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = row.shortLabel,
                            modifier = Modifier.width(74.dp),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(hScroll),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            table.columns.forEach { col ->
                                val cell = row.cells[col.id]
                                Box(
                                    modifier = Modifier
                                        .width(138.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(enabled = cell != null) {
                                            if (cell != null) {
                                                if (cell.speakable) {
                                                    onSpeak(cell.speakText ?: cell.text, cell.audioRef)
                                                }
                                                activeNote = cell.note
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    if (cell != null) {
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = buildStyledCellText(cell, extended.endingHighlight),
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (!cell.note.isNullOrBlank()) {
                                                    Spacer(Modifier.width(3.dp))
                                                    Icon(
                                                        imageVector = Icons.Rounded.Info,
                                                        contentDescription = "Hinweis",
                                                        modifier = Modifier.size(13.dp),
                                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                                    )
                                                }
                                            }
                                            if (showGermanInline && !cell.de.isNullOrBlank()) {
                                                Text(
                                                    text = cell.de,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

            if (!activeNote.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = activeNote!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tipp: Tippe auf eine Zelle zum Vorlesen (TTS) und für Hinweise.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showGermanOverlay) {
        GermanTableOverlayDialog(
            table = table,
            onDismiss = { showGermanOverlay = false }
        )
    }
}

@Composable
private fun GermanTableOverlayDialog(
    table: GrammarTable,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Deutsche Entsprechungen")
                table.lemma?.let {
                    Text(
                        text = "${it.el} = ${it.de}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                table.rows.forEach { row ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = row.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            table.columns.forEach { col ->
                                val cell = row.cells[col.id]
                                if (cell != null && !cell.de.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${col.shortLabel}:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${cell.de} (${cell.text})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Schließen")
            }
        }
    )
}

fun buildStyledCellText(cell: TableCell, endingColor: Color): AnnotatedString = buildAnnotatedString {
    val stem = cell.stem
    val ending = cell.ending
    if (!stem.isNullOrEmpty() && !ending.isNullOrEmpty() && cell.text == "$stem$ending") {
        append(stem)
        withStyle(SpanStyle(color = endingColor, fontWeight = FontWeight.SemiBold)) {
            append(ending)
        }
    } else if (!ending.isNullOrEmpty() && cell.text.endsWith(ending)) {
        append(cell.text.dropLast(ending.length))
        withStyle(SpanStyle(color = endingColor, fontWeight = FontWeight.SemiBold)) {
            append(ending)
        }
    } else {
        append(cell.text)
    }
}
