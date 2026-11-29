package de.kleinski.greek4geeks.ui.reference

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.kleinski.greek4geeks.domain.model.GlossaryEntry
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.TableCategory
import de.kleinski.greek4geeks.ui.components.GrammarTableCard

@Composable
fun ReferenceScreen(
    tables: List<GrammarTable>,
    glossary: List<GlossaryEntry>,
    selectedTableId: String?,
    deepDiveDefault: Boolean,
    isTwoPane: Boolean,
    onSelectTable: (String?) -> Unit,
    onStartTableDrill: (String) -> Unit,
    onSpeak: (String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<TableCategory?>(null) }
    var showGlossaryTab by remember { mutableStateOf(false) }

    val filteredGlossary = remember(glossary, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) glossary else glossary.filter {
            it.term.lowercase().contains(q) ||
                it.everydayLabel.lowercase().contains(q) ||
                it.explanationDe.lowercase().contains(q)
        }
    }

    val filteredTables = remember(tables, query, selectedCategory) {
        val q = query.trim().lowercase()
        tables.filter { tbl ->
            val catOk = selectedCategory == null || tbl.category == selectedCategory
            val qOk = q.isEmpty() ||
                tbl.title.lowercase().contains(q) ||
                (tbl.lemma?.el?.lowercase()?.contains(q) == true) ||
                (tbl.lemma?.de?.lowercase()?.contains(q) == true)
            catOk && qOk
        }
    }

    val activeTable = filteredTables.firstOrNull { it.id == selectedTableId }
        ?: tables.firstOrNull { it.id == selectedTableId }
        ?: if (isTwoPane) filteredTables.firstOrNull() else null

    if (isTwoPane) {
        Row(modifier = modifier.fillMaxSize()) {
            TableListPane(
                tables = filteredTables,
                glossary = filteredGlossary,
                selectedTableId = activeTable?.id,
                query = query,
                selectedCategory = selectedCategory,
                showGlossaryTab = showGlossaryTab,
                onQueryChange = { query = it },
                onCategoryChange = {
                    showGlossaryTab = false
                    selectedCategory = it
                },
                onSelectGlossaryTab = {
                    showGlossaryTab = true
                    selectedCategory = null
                },
                onSelect = {
                    showGlossaryTab = false
                    onSelectTable(it)
                },
                onSpeak = { onSpeak(it, null) },
                modifier = Modifier
                    .width(340.dp)
                    .fillMaxHeight()
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
            if (showGlossaryTab) {
                GlossaryListPane(
                    entries = filteredGlossary,
                    onSpeak = { onSpeak(it, null) },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            } else if (activeTable != null) {
                TableDetailPane(
                    table = activeTable,
                    showDeepDive = deepDiveDefault,
                    showBackButton = false,
                    onBack = {},
                    onDrill = { onStartTableDrill(activeTable.id) },
                    onSpeak = onSpeak,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    } else {
        if (activeTable == null || showGlossaryTab) {
            TableListPane(
                tables = filteredTables,
                glossary = filteredGlossary,
                selectedTableId = null,
                query = query,
                selectedCategory = selectedCategory,
                showGlossaryTab = showGlossaryTab,
                onQueryChange = { query = it },
                onCategoryChange = {
                    showGlossaryTab = false
                    selectedCategory = it
                },
                onSelectGlossaryTab = {
                    showGlossaryTab = true
                    selectedCategory = null
                    onSelectTable(null)
                },
                onSelect = {
                    showGlossaryTab = false
                    onSelectTable(it)
                },
                onSpeak = { onSpeak(it, null) },
                modifier = modifier.fillMaxSize()
            )
        } else {
            TableDetailPane(
                table = activeTable,
                showDeepDive = deepDiveDefault,
                showBackButton = true,
                onBack = { onSelectTable(null) },
                onDrill = { onStartTableDrill(activeTable.id) },
                onSpeak = onSpeak,
                modifier = modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun TableListPane(
    tables: List<GrammarTable>,
    glossary: List<GlossaryEntry>,
    selectedTableId: String?,
    query: String,
    selectedCategory: TableCategory?,
    showGlossaryTab: Boolean,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (TableCategory?) -> Unit,
    onSelectGlossaryTab: () -> Unit,
    onSelect: (String) -> Unit,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Tabellen, Alphabet, Glossar…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !showGlossaryTab && selectedCategory == null,
                onClick = { onCategoryChange(null) },
                label = { Text("Alle") }
            )
            FilterChip(
                selected = showGlossaryTab,
                onClick = onSelectGlossaryTab,
                label = { Text("Glossar") }
            )
            listOf(
                TableCategory.ALPHABET,
                TableCategory.VERBS,
                TableCategory.NOUNS,
                TableCategory.PRONOUNS
            ).forEach { cat ->
                FilterChip(
                    selected = !showGlossaryTab && selectedCategory == cat,
                    onClick = { onCategoryChange(if (selectedCategory == cat) null else cat) },
                    label = { Text(cat.displayNameDe) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (showGlossaryTab) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(glossary, key = { it.id }) { entry ->
                    GlossaryEntryCard(entry = entry, onSpeak = onSpeak)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(tables, key = { it.id }) { tbl ->
                    val isSelected = tbl.id == selectedTableId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(tbl.id) },
                        shape = RoundedCornerShape(14.dp),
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
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = tbl.category.displayNameDe,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tbl.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            tbl.lemma?.let {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${it.el} · ${it.de}",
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
}

@Composable
private fun TableDetailPane(
    table: GrammarTable,
    showDeepDive: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onDrill: () -> Unit,
    onSpeak: (String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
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
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = table.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                table.subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GrammarTableCard(table = table, onSpeak = onSpeak, showHeader = true)
            }
            if (table.compactNotes.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Wichtige Regeln",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            table.compactNotes.forEach { note ->
                                Text(
                                    text = "• $note",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
            if (table.deepDiveNotes.isNotEmpty() && showDeepDive) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Linguistische Vertiefung",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            table.deepDiveNotes.forEach { note ->
                                Text(
                                    text = "• $note",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (table.category != TableCategory.ALPHABET) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp
            ) {
                Button(
                    onClick = onDrill,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Rounded.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tabelle jetzt drillen")
                }
            }
        }
    }
}
