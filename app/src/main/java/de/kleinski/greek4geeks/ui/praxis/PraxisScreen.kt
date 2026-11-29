package de.kleinski.greek4geeks.ui.praxis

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
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Euro
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import de.kleinski.greek4geeks.domain.usecase.SpecialTrainerType

@Composable
fun PraxisScreen(
    onStartTrainer: (SpecialTrainerType, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var cardCount by remember { mutableIntStateOf(10) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Spezial-Trainer (Praxis)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Trainiere Alltagsmuster, Zahlen, Uhrzeiten, Artikel und Flexionen im schnellen Rhythmus mit Auto-Vorlesen & Nachsprechen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 20).forEach { count ->
                        FilterChip(
                            selected = cardCount == count,
                            onClick = { cardCount = count },
                            label = { Text("$count Karten") }
                        )
                    }
                }
            }
        }

        items(SpecialTrainerType.entries, key = { it.name }) { trainer ->
            Surface(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onStartTrainer(trainer, cardCount) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = trainerIcon(trainer),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = trainer.titleDe,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = trainer.subtitleDe,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Starten",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun trainerIcon(type: SpecialTrainerType): ImageVector = when (type) {
    SpecialTrainerType.ALPHABET -> Icons.Rounded.SortByAlpha
    SpecialTrainerType.TIME -> Icons.Rounded.AccessTime
    SpecialTrainerType.NUMBERS -> Icons.Rounded.Numbers
    SpecialTrainerType.UNITS -> Icons.Rounded.Scale
    SpecialTrainerType.CONJUGATION_DECLENSION -> Icons.Rounded.AutoStories
    SpecialTrainerType.ARTICLE_BLITZ -> Icons.Rounded.Spellcheck
    SpecialTrainerType.CALENDAR -> Icons.Rounded.CalendarMonth
    SpecialTrainerType.PRICES_SHOPPING -> Icons.Rounded.Euro
    SpecialTrainerType.DIRECTIONS -> Icons.Rounded.Explore
    SpecialTrainerType.PRONOUNS -> Icons.Rounded.People
}
