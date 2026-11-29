package de.kleinski.greek4geeks.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import de.kleinski.greek4geeks.domain.model.ContentUpdateInfo
import de.kleinski.greek4geeks.domain.model.GrammarCategory
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsItemType
import de.kleinski.greek4geeks.domain.usecase.QuickDrillFocus
import kotlin.math.max
import kotlin.math.min

@Composable
fun HomeScreen(
    modules: List<GrammarModule>,
    allCards: List<SrsCard>,
    readModuleIds: Set<String>,
    nowMillis: Long,
    availableUpdate: ContentUpdateInfo?,
    isSyncingContent: Boolean,
    onSyncContent: () -> Unit,
    onStartDueReview: () -> Unit,
    onStartQuickDrill: (QuickDrillFocus) -> Unit,
    onOpenStats: () -> Unit,
    onOpenModule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dueCards = allCards.filter { it.dueAt <= nowMillis }
    val dueCount = dueCards.size
    val estimatedMinutes = max(2, (dueCount + 1) / 2)
    val recommendedModule = modules.firstOrNull { it.id !in readModuleIds } ?: modules.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Optional Banner: New GitHub Content Available
        if (availableUpdate?.isUpdateAvailable == true) {
            item {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Neue Lerninhalte verfügbar (v${availableUpdate.remoteVersion})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Direkt ohne APK-Update von GitHub laden.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        FilledTonalButton(
                            onClick = onSyncContent,
                            enabled = !isSyncingContent,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(if (isSyncingContent) "Lädt…" else "Laden")
                        }
                    }
                }
            }
        }

        // Hero Card: FSRS Review
        item {
            Surface(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (dueCount > 0) {
                            "$dueCount Konzepte fällig · ca. $estimatedMinutes Min."
                        } else {
                            "Alles aktuell · Bereit für das nächste Training"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = if (dueCount > 0) {
                            "Dein FSRS-Plan hat gezielte Übungen zu deinen fälligen Grammatik-Regeln zusammengestellt."
                        } else {
                            "Starte eine gemischte Übungsrunde oder lies ein neues Grammatik-Modul."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(2.dp))
                    Button(
                        onClick = onStartDueReview,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text(if (dueCount > 0) "Wiederholung starten" else "Freies Training starten")
                    }
                }
            }
        }

        // Quick-Drill Card (Interleaved rapid-fire repetition)
        item {
            Surface(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Schnell-Drill (10 Karten)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Gemischte Endungs- und Stamm-Automatisierung mit Auto-Vorlesen & Nachsprechen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickDrillFocus.entries.forEach { focus ->
                            AssistChip(
                                onClick = { onStartQuickDrill(focus) },
                                label = { Text(focus.labelDe) }
                            )
                        }
                    }
                }
            }
        }

        // Recommended Next Step
        if (recommendedModule != null) {
            item {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenModule(recommendedModule.id) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Empfohlener nächster Schritt",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = recommendedModule.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = recommendedModule.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Modul öffnen",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Mastery Overview per Core Grammar Pillar
        item {
            Surface(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Grammatik-Schwerpunkte",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(onClick = onOpenStats) {
                            Text("Statistik →")
                        }
                    }

                    val coreCategories = listOf(
                        GrammarCategory.ASPECT,
                        GrammarCategory.PASSIVE,
                        GrammarCategory.CASES,
                        GrammarCategory.CLITICS,
                        GrammarCategory.SYNTAX
                    )
                    coreCategories.forEach { category ->
                        val catModules = modules.filter { it.category == category }
                        val mod = catModules.firstOrNull()
                        val conceptIds = catModules.flatMap { it.concepts }.map { it.id }.toSet()
                        val cards = allCards.filter {
                            it.itemType == SrsItemType.CONCEPT && it.itemId in conceptIds
                        }
                        val progress = if (conceptIds.isEmpty()) {
                            0f
                        } else {
                            val avgStability = cards.sumOf { min(14.0, it.stability) / 14.0 } / conceptIds.size
                            avgStability.toFloat().coerceIn(0f, 1f)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = mod != null) { mod?.let { onOpenModule(it.id) } }
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = category.displayNameDe,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${(progress * 100).toInt()} %",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        }
                    }
                }
            }
        }
    }
}
