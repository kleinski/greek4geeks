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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.MiniDialogue
import de.kleinski.greek4geeks.domain.model.TheorySection
import de.kleinski.greek4geeks.ui.components.AudioChipsCard
import de.kleinski.greek4geeks.ui.components.DialogueCard
import de.kleinski.greek4geeks.ui.components.ExampleSentenceCard
import de.kleinski.greek4geeks.ui.components.FormattedMarkdownText
import de.kleinski.greek4geeks.ui.components.GrammarTableCard
import de.kleinski.greek4geeks.ui.theme.LocalExtendedColors
import kotlinx.coroutines.launch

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

private sealed interface ModuleStoryPage {
    val label: String

    data class Theory(
        val section: TheorySection,
        val isFirstPage: Boolean
    ) : ModuleStoryPage {
        override val label: String get() = section.title
    }

    data class Dialogue(
        val dialogue: MiniDialogue
    ) : ModuleStoryPage {
        override val label: String get() = dialogue.title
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
    val scope = rememberCoroutineScope()
    var showDeepDive by remember(module.id, deepDiveDefault) { mutableStateOf(deepDiveDefault) }

    val pages = remember(module.id, module.theorySections, module.dialogues) {
        buildList {
            module.theorySections.forEachIndexed { idx, sec ->
                add(ModuleStoryPage.Theory(section = sec, isFirstPage = idx == 0))
            }
            module.dialogues.forEach { dlg ->
                add(ModuleStoryPage.Dialogue(dialogue = dlg))
            }
        }
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size.coerceAtLeast(1) })

    LaunchedEffect(module.id) {
        pagerState.scrollToPage(0)
    }

    // Mark module as read once the user reaches the final substory page
    LaunchedEffect(module.id, pagerState.currentPage, pages.size) {
        if (pages.isNotEmpty() && pagerState.currentPage >= pages.lastIndex) {
            onMarkTheoryRead()
        }
    }

    Column(modifier = modifier) {
        // Header Bar with Quick-Train Icon & Deep-Dive Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            )
            IconButton(onClick = onStartPractice) {
                Icon(
                    imageVector = Icons.Rounded.FitnessCenter,
                    contentDescription = "Direkt trainieren",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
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

        // Tappable Story Progress Segments
        if (pages.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pages.indices.forEach { idx ->
                        val active = idx <= pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                }
                                .padding(vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                            )
                        }
                    }
                }
                val currentLabel = pages.getOrNull(pagerState.currentPage)?.label.orEmpty()
                Text(
                    text = "Abschnitt ${pagerState.currentPage + 1}/${pages.size} · $currentLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Substory HorizontalPager (Swipe always active; Zurück/Weiter at end of each page)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { pageIndex ->
            val page = pages.getOrNull(pageIndex)
            val isFirstPage = pageIndex == 0
            val isLastPage = pages.isEmpty() || pageIndex >= pages.lastIndex

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (page) {
                    is ModuleStoryPage.Theory -> {
                        if (page.isFirstPage) {
                            item(key = "summary_${module.id}") {
                                Text(
                                    text = module.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        item(key = page.section.id) {
                            TheorySectionBlock(
                                section = page.section,
                                showDeepDive = showDeepDive,
                                tablesById = tablesById,
                                onSpeak = onSpeak,
                                onPracticeSpeak = onPracticeSpeak
                            )
                        }
                    }

                    is ModuleStoryPage.Dialogue -> {
                        item(key = page.dialogue.id) {
                            DialogueCard(
                                dialogue = page.dialogue,
                                onPlayDialogue = onPlayDialogue,
                                onSpeakLine = onSpeakSpeaker,
                                onPracticeSpeak = onPracticeSpeak
                            )
                        }
                    }

                    null -> Unit
                }

                // Navigation buttons appear naturally at the end of the page
                item(key = "nav_footer_$pageIndex") {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (!isFirstPage) {
                                    scope.launch { pagerState.animateScrollToPage(pageIndex - 1) }
                                }
                            },
                            enabled = !isFirstPage,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Zurück", maxLines = 1, softWrap = false)
                        }

                        Button(
                            onClick = {
                                if (isLastPage) {
                                    onStartPractice()
                                } else {
                                    scope.launch { pagerState.animateScrollToPage(pageIndex + 1) }
                                }
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1.4f)
                        ) {
                            if (isLastPage) {
                                Icon(Icons.Rounded.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Trainieren (${module.exercises.size})", maxLines = 1, softWrap = false)
                            } else {
                                Text("Weiter", maxLines = 1, softWrap = false)
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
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
