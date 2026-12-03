package de.kleinski.greek4geeks.ui.vocab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsItemType
import de.kleinski.greek4geeks.domain.model.VocabEntry
import de.kleinski.greek4geeks.domain.model.VocabSet

enum class VocabPracticeMode(val labelDe: String) {
    MULTIPLE_CHOICE("4er-Auswahl"),
    FLASHCARD("Karteikarte (Anki)")
}

@Composable
fun VocabScreen(
    vocabSets: List<VocabSet>,
    allCards: List<SrsCard>,
    nowMillis: Long,
    onStartVocabSession: (title: String, entries: List<VocabEntry>, allPool: List<VocabEntry>, mode: VocabPracticeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf(VocabPracticeMode.MULTIPLE_CHOICE) }

    val allEntries = remember(vocabSets) { vocabSets.flatMap { it.entries }.distinctBy { it.id } }
    val vocabCardsById = remember(allCards) {
        allCards.filter { it.itemType == SrsItemType.VOCAB }.associateBy { it.itemId }
    }
    val dueEntries = remember(allEntries, vocabCardsById, nowMillis) {
        allEntries.filter { entry ->
            val card = vocabCardsById[entry.id]
            card != null && card.dueAt <= nowMillis
        }
    }
    val learnedCount = remember(allEntries, vocabCardsById) {
        allEntries.count { (vocabCardsById[it.id]?.reps ?: 0) > 0 }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Card: Vocab FSRS + Mode Selector
        item {
            Surface(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (dueEntries.isNotEmpty()) {
                            "${dueEntries.size} Vokabeln fällig · $learnedCount/${allEntries.size} geübt"
                        } else {
                            "Vokabeltrainer · $learnedCount/${allEntries.size} geübt"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Jedes Wort wird über FSRS einzeln eingeplant – inklusive Artikel, Plural/Aorist und Aussprache.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedMode == VocabPracticeMode.MULTIPLE_CHOICE,
                            onClick = { selectedMode = VocabPracticeMode.MULTIPLE_CHOICE },
                            label = { Text(VocabPracticeMode.MULTIPLE_CHOICE.labelDe) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                        FilterChip(
                            selected = selectedMode == VocabPracticeMode.FLASHCARD,
                            onClick = { selectedMode = VocabPracticeMode.FLASHCARD },
                            label = { Text(VocabPracticeMode.FLASHCARD.labelDe) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }

                    Button(
                        onClick = {
                            val sessionWords = if (dueEntries.isNotEmpty()) {
                                dueEntries.shuffled().take(12)
                            } else {
                                // Prioritize unseen words first
                                val unseen = allEntries.filter { it.id !in vocabCardsById }.shuffled()
                                (unseen + allEntries.shuffled()).distinctBy { it.id }.take(10)
                            }
                            onStartVocabSession(
                                if (dueEntries.isNotEmpty()) "Fällige Vokabeln" else "Gemischte Vokabeln",
                                sessionWords,
                                allEntries,
                                selectedMode
                            )
                        },
                        enabled = allEntries.isNotEmpty(),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (dueEntries.isNotEmpty()) "Wiederholung starten" else "10 Vokabeln starten")
                    }
                }
            }
        }

        // Thematic Vocab Sets
        item {
            Text(
                text = "Themen-Sets (${vocabSets.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
            )
        }

        items(vocabSets, key = { it.id }) { set ->
            val setLearned = set.entries.count { (vocabCardsById[it.id]?.reps ?: 0) > 0 }
            val progress = if (set.entries.isEmpty()) 0f else setLearned.toFloat() / set.entries.size

            Surface(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        val batch = set.entries
                            .sortedBy { vocabCardsById[it.id]?.reps ?: 0 }
                            .take(10)
                            .shuffled()
                        onStartVocabSession(set.title, batch, allEntries, selectedMode)
                    },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = set.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (set.subtitle.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = set.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$setLearned von ${set.entries.size} geübt",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = selectedMode.labelDe,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Set starten",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
