package de.kleinski.greek4geeks.ui.learn

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.TheorySection
import de.kleinski.greek4geeks.ui.components.AudioChipsCard
import de.kleinski.greek4geeks.ui.components.DialogueCard
import de.kleinski.greek4geeks.ui.components.ExampleSentenceCard
import de.kleinski.greek4geeks.ui.components.FormattedMarkdownText
import de.kleinski.greek4geeks.ui.components.GrammarTableCard
import de.kleinski.greek4geeks.ui.theme.LocalExtendedColors

@Composable
fun LearnScreen(
    modules: List<GrammarModule>,
    tablesById: Map<String, GrammarTable>,
    selectedModuleId: String?,
    readModuleIds: Set<String>,
    deepDiveDefault: Boolean,
    isTwoPane: Boolean,
    onSelectModule: (String?) -> Unit,
    onMarkTheoryRead: (String) -> Unit,
    onStartModulePractice: (String) -> Unit,
    onSpeak: (String, String?) -> Unit,
    onSpeakSpeaker: (String, Int) -> Unit,
    onPlayDialogue: (List<Pair<Int, String>>) -> Unit,
    onPracticeSpeak: (String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeModule = modules.firstOrNull { it.id == selectedModuleId }
        ?: if (isTwoPane) modules.firstOrNull() else null

    if (isTwoPane) {
        Row(modifier = modifier.fillMaxSize()) {
            ModuleListPane(
                modules = modules,
                selectedModuleId = activeModule?.id,
                readModuleIds = readModuleIds,
                onSelect = { onSelectModule(it) },
                modifier = Modifier
                    .width(330.dp)
                    .fillMaxHeight()
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
            if (activeModule != null) {
                ModuleTheoryPane(
                    module = activeModule,
                    tablesById = tablesById,
                    deepDiveDefault = deepDiveDefault,
                    showBackButton = false,
                    onBack = {},
                    onMarkTheoryRead = { onMarkTheoryRead(activeModule.id) },
                    onStartPractice = { onStartModulePractice(activeModule.id) },
                    onSpeak = onSpeak,
                    onSpeakSpeaker = onSpeakSpeaker,
                    onPlayDialogue = onPlayDialogue,
                    onPracticeSpeak = onPracticeSpeak,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    } else {
        if (activeModule == null) {
            ModuleListPane(
                modules = modules,
                selectedModuleId = null,
                readModuleIds = readModuleIds,
                onSelect = { onSelectModule(it) },
                modifier = modifier.fillMaxSize()
            )
        } else {
            ModuleTheoryPane(
                module = activeModule,
                tablesById = tablesById,
                deepDiveDefault = deepDiveDefault,
                showBackButton = true,
                onBack = { onSelectModule(null) },
                onMarkTheoryRead = { onMarkTheoryRead(activeModule.id) },
                onStartPractice = { onStartModulePractice(activeModule.id) },
                onSpeak = onSpeak,
                onSpeakSpeaker = onSpeakSpeaker,
                onPlayDialogue = onPlayDialogue,
                onPracticeSpeak = onPracticeSpeak,
                modifier = modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ModuleListPane(
    modules: List<GrammarModule>,
    selectedModuleId: String?,
    readModuleIds: Set<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Empfohlener Lernpfad",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Alle Themen sind frei zugänglich – wähle dein Ziel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        itemsIndexed(modules, key = { _, m -> m.id }) { index, module ->
            val isSelected = module.id == selectedModuleId
            val isRead = module.id in readModuleIds
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(module.id) },
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = String.format("%02d", index + 1),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = module.category.displayNameDe,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            if (isRead) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Gelesen",
                                    tint = extended.correct,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = module.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = module.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleTheoryPane(
    module: GrammarModule,
    tablesById: Map<String, GrammarTable>,
    deepDiveDefault: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onMarkTheoryRead: () -> Unit,
    onStartPractice: () -> Unit,
    onSpeak: (String, String?) -> Unit,
    onSpeakSpeaker: (String, Int) -> Unit,
    onPlayDialogue: (List<Pair<Int, String>>) -> Unit,
    onPracticeSpeak: (String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeepDive by remember(module.id, deepDiveDefault) { mutableStateOf(deepDiveDefault) }

    LaunchedEffect(module.id) {
        onMarkTheoryRead()
    }

    Column(modifier = modifier) {
        // Header Bar with Deep-Dive Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBackButton) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zurück")
                }
            }
            Text(
                text = module.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            )
            FilterChip(
                selected = showDeepDive,
                onClick = { showDeepDive = !showDeepDive },
                label = { Text("Vertiefung") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = module.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            module.theorySections.forEach { section ->
                item(key = section.id) {
                    TheorySectionBlock(
                        section = section,
                        showDeepDive = showDeepDive,
                        tablesById = tablesById,
                        onSpeak = onSpeak,
                        onPracticeSpeak = onPracticeSpeak
                    )
                }
            }

            module.dialogues.forEach { dialogue ->
                item(key = dialogue.id) {
                    DialogueCard(
                        dialogue = dialogue,
                        onPlayDialogue = onPlayDialogue,
                        onSpeakLine = onSpeakSpeaker,
                        onPracticeSpeak = onPracticeSpeak
                    )
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
            }
        }

        // Bottom Sticky CTA
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp
        ) {
            Button(
                onClick = onStartPractice,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Icon(Icons.Rounded.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Modul trainieren (${module.exercises.size} Aufgaben)")
            }
        }
    }
}

@Composable
private fun TheorySectionBlock(
    section: TheorySection,
    showDeepDive: Boolean,
    tablesById: Map<String, GrammarTable>,
    onSpeak: (String, String?) -> Unit,
    onPracticeSpeak: (String, String?) -> Unit
) {
    var showPitfalls by remember(section.id) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Compact Theory Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                FormattedMarkdownText(markdown = section.compact.bodyMarkdown)

                if (section.compact.keyTakeaways.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Merksätze",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            section.compact.keyTakeaways.forEach { tip ->
                                Text(
                                    text = "• $tip",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (section.compact.commonPitfalls.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LocalExtendedColors.current.unsureContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showPitfalls = !showPitfalls }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = LocalExtendedColors.current.unsure,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Typische Stolperfallen",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (showPitfalls) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            AnimatedVisibility(visible = showPitfalls) {
                                Column(
                                    modifier = Modifier.padding(top = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    section.compact.commonPitfalls.forEach { pitfall ->
                                        Text(
                                            text = "• $pitfall",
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
        }

        // Optional Deep-Dive Layer
        AnimatedVisibility(visible = showDeepDive && section.deepDive != null) {
            section.deepDive?.let { dd ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp)) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = dd.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            FormattedMarkdownText(markdown = dd.bodyMarkdown)
                            dd.terminology.forEach { term ->
                                Text(
                                    text = buildString {
                                        append(term.term)
                                        if (!term.greekTerm.isNullOrBlank()) append(" (${term.greekTerm})")
                                        append(": ${term.explanation}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Clickable Audio Chips (e.g. consonant merges)
        if (section.audioChips.isNotEmpty()) {
            AudioChipsCard(
                chips = section.audioChips,
                onSpeak = { speakEl -> onSpeak(speakEl, null) }
            )
        }

        // Examples
        section.examples.forEach { ex ->
            ExampleSentenceCard(
                example = ex,
                onSpeak = onSpeak,
                onPracticeSpeak = onPracticeSpeak
            )
        }

        // Embedded Tables
        section.tableRefs.forEach { tblId ->
            tablesById[tblId]?.let { tbl ->
                GrammarTableCard(table = tbl, onSpeak = onSpeak)
            }
        }
    }
}
