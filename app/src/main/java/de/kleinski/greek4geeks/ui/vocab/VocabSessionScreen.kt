package de.kleinski.greek4geeks.ui.vocab

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import de.kleinski.greek4geeks.domain.model.SrsRating
import de.kleinski.greek4geeks.domain.model.VocabEntry
import de.kleinski.greek4geeks.ui.theme.GreekSentenceStyle
import de.kleinski.greek4geeks.ui.theme.LocalExtendedColors
import kotlinx.coroutines.launch

@Composable
fun VocabSessionScreen(
    sessionTitle: String,
    entries: List<VocabEntry>,
    allPool: List<VocabEntry>,
    mode: VocabPracticeMode,
    onRecordVocabRating: suspend (vocabId: String, rating: SrsRating, wasAutoRated: Boolean, markedUnsure: Boolean) -> Unit,
    onSpeak: (String) -> Unit,
    onPracticeSpeak: (String, String?) -> Unit,
    onPlayFeedbackSfx: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val scope = rememberCoroutineScope()
    val extended = LocalExtendedColors.current
    var currentIndex by remember(entries) { mutableIntStateOf(0) }
    var correctCount by remember(entries) { mutableIntStateOf(0) }
    var autoSpeak by remember { mutableStateOf(true) }

    if (entries.isEmpty() || currentIndex >= entries.size) {
        val total = entries.size.coerceAtLeast(1)
        val pct = (correctCount * 100) / total
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(20.dp),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Vokabelrunde fertig!",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "$correctCount von ${entries.size} sicher gewusst ($pct %) · $sessionTitle",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Alle Wiederholungsintervalle wurden per FSRS in Room gespeichert.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onClose,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Fertig")
                    }
                }
            }
        }
        return
    }

    val entry = entries[currentIndex]
    val askGreekToGerman = remember(currentIndex, entry.id) { currentIndex % 2 == 0 }
    var revealed by remember(currentIndex, entry.id) { mutableStateOf(false) }
    var selectedMcOption by remember(currentIndex, entry.id) { mutableStateOf<String?>(null) }
    var markedUnsure by remember(currentIndex, entry.id) { mutableStateOf(false) }

    val mcOptions = remember(currentIndex, entry.id, askGreekToGerman) {
        val correctText = if (askGreekToGerman) entry.de else entry.displayEl
        val distractors = allPool
            .filter { it.id != entry.id }
            .map { if (askGreekToGerman) it.de else it.displayEl }
            .distinct()
            .filter { it != correctText }
            .shuffled()
            .take(3)
        (distractors + correctText).shuffled()
    }

    LaunchedEffect(currentIndex, entry.id, autoSpeak) {
        if (autoSpeak && (mode == VocabPracticeMode.FLASHCARD || askGreekToGerman)) {
            onSpeak(entry.displayEl)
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
            modifier = Modifier.widthIn(max = 640.dp).fillMaxSize()
        ) {
            // Focus Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Beenden",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                LinearProgressIndicator(
                    progress = { (currentIndex.toFloat() / entries.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${currentIndex + 1}/${entries.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(onClick = { autoSpeak = !autoSpeak }) {
                    Icon(
                        imageVector = if (autoSpeak) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Auto-Vorlesen",
                        tint = if (autoSpeak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "$sessionTitle · ${mode.labelDe}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                if (mode == VocabPracticeMode.FLASHCARD) {
                    // --- Classic Anki Flip-Card ---
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = entry.partOfSpeech,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = entry.displayEl,
                                style = GreekSentenceStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(onClick = { onSpeak(entry.displayEl) }) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Vorlesen", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onPracticeSpeak(entry.displayEl, entry.de) }) {
                                    Icon(Icons.Rounded.Mic, contentDescription = "Nachsprechen", tint = MaterialTheme.colorScheme.tertiary)
                                }
                            }

                            if (revealed) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = entry.de,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                                if (!entry.extraForm.isNullOrBlank()) {
                                    Text(
                                        text = entry.extraForm,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                if (!entry.exampleEl.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = entry.exampleEl,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (!entry.exampleDe.isNullOrBlank()) {
                                                    Text(
                                                        text = entry.exampleDe,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { onSpeak(entry.exampleEl) }) {
                                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Beispiel vorlesen", tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // --- 4er-Auswahl Mode ---
                    val correctText = if (askGreekToGerman) entry.de else entry.displayEl
                    val answered = selectedMcOption != null

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (askGreekToGerman) "Was bedeutet dieses Wort?" else "Wie heißt das auf Griechisch?",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (askGreekToGerman) entry.displayEl else entry.de,
                                style = GreekSentenceStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            if (askGreekToGerman) {
                                IconButton(onClick = { onSpeak(entry.displayEl) }) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Vorlesen", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    val rows = mcOptions.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { option ->
                                    val isSel = selectedMcOption == option
                                    val isRight = option == correctText
                                    val bg = when {
                                        !answered -> MaterialTheme.colorScheme.surfaceContainerLow
                                        isRight -> extended.correctContainer
                                        isSel -> extended.wrongContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                    val border = when {
                                        !answered -> MaterialTheme.colorScheme.outlineVariant
                                        isRight -> extended.correct
                                        isSel -> extended.wrong
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable(enabled = !answered) {
                                                selectedMcOption = option
                                                val ok = option == correctText
                                                if (ok) correctCount++
                                                onPlayFeedbackSfx(ok)
                                                if (autoSpeak && !askGreekToGerman) onSpeak(entry.displayEl)
                                                scope.launch {
                                                    onRecordVocabRating(
                                                        entry.id,
                                                        if (ok) SrsRating.GOOD else SrsRating.AGAIN,
                                                        true,
                                                        false
                                                    )
                                                }
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        color = bg,
                                        border = BorderStroke(if (isSel || (answered && isRight)) 2.dp else 1.dp, border)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 18.dp, horizontal = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = option,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Bottom Action Bar
            if (mode == VocabPracticeMode.FLASHCARD) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 2.dp) {
                    if (!revealed) {
                        Button(
                            onClick = { revealed = true },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            Text("Antwort aufdecken")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val ratings = listOf(
                                Triple(SrsRating.AGAIN, "Nochmal", extended.wrong),
                                Triple(SrsRating.HARD, "Schwer", extended.unsure),
                                Triple(SrsRating.GOOD, "Gut", extended.correct),
                                Triple(SrsRating.EASY, "Leicht", MaterialTheme.colorScheme.primary)
                            )
                            ratings.forEach { (rating, label, color) ->
                                Button(
                                    onClick = {
                                        if (rating != SrsRating.AGAIN) correctCount++
                                        onPlayFeedbackSfx(rating != SrsRating.AGAIN)
                                        scope.launch {
                                            onRecordVocabRating(entry.id, rating, false, rating == SrsRating.HARD)
                                        }
                                        currentIndex++
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = color),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(label, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            } else if (selectedMcOption != null) {
                val correctText = if (askGreekToGerman) entry.de else entry.displayEl
                val ok = selectedMcOption == correctText
                val bg = if (ok) extended.correctContainer else extended.wrongContainer
                val fg = if (ok) extended.onCorrectContainer else extended.onWrongContainer
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (ok) Icons.Rounded.Check else Icons.Rounded.Close, contentDescription = null, tint = fg)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${entry.displayEl} = ${entry.de}",
                                style = MaterialTheme.typography.titleMedium,
                                color = fg,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onSpeak(entry.displayEl) }) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Vorlesen", tint = fg)
                            }
                            IconButton(onClick = { onPracticeSpeak(entry.displayEl, entry.de) }) {
                                Icon(Icons.Rounded.Mic, contentDescription = "Nachsprechen", tint = fg)
                            }
                        }
                        if (!entry.extraForm.isNullOrBlank()) {
                            Text(text = entry.extraForm, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.9f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            if (ok) {
                                OutlinedButton(
                                    onClick = {
                                        if (!markedUnsure) {
                                            markedUnsure = true
                                            scope.launch {
                                                onRecordVocabRating(entry.id, SrsRating.HARD, false, true)
                                            }
                                        }
                                    },
                                    enabled = !markedUnsure,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (markedUnsure) "Kürzer geplant" else "War unsicher", maxLines = 1, softWrap = false)
                                }
                            }
                            Button(
                                onClick = { currentIndex++ },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Weiter")
                            }
                        }
                    }
                }
            }
        }
    }
}
