package de.kleinski.greek4geeks.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.kleinski.greek4geeks.AppContainer
import de.kleinski.greek4geeks.data.local.backup.LearningBackupImportResult
import de.kleinski.greek4geeks.data.local.backup.LearningBackupPreview
import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.domain.model.ContentManifest
import de.kleinski.greek4geeks.domain.model.ContentSyncResult
import de.kleinski.greek4geeks.domain.model.ContentUpdateInfo
import de.kleinski.greek4geeks.domain.model.GlossaryEntry
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.SrsItemType
import de.kleinski.greek4geeks.domain.model.VocabEntry
import de.kleinski.greek4geeks.domain.model.VocabSet
import de.kleinski.greek4geeks.domain.usecase.LearningStatsCalculator
import de.kleinski.greek4geeks.domain.usecase.PracticeItem
import de.kleinski.greek4geeks.domain.usecase.QuickDrillCard
import de.kleinski.greek4geeks.domain.usecase.QuickDrillFocus
import de.kleinski.greek4geeks.domain.usecase.SpecialTrainerType
import de.kleinski.greek4geeks.ui.components.SpeakPracticeDialog
import de.kleinski.greek4geeks.ui.components.SpeakPracticeRequest
import de.kleinski.greek4geeks.ui.drill.QuickDrillScreen
import de.kleinski.greek4geeks.ui.home.HomeScreen
import de.kleinski.greek4geeks.ui.learn.LearnScreen
import de.kleinski.greek4geeks.ui.onboarding.OnboardingWizardDialog
import de.kleinski.greek4geeks.ui.practice.PracticeScreen
import de.kleinski.greek4geeks.ui.praxis.PraxisScreen
import de.kleinski.greek4geeks.ui.reference.GlossaryDialog
import de.kleinski.greek4geeks.ui.reference.ReferenceScreen
import de.kleinski.greek4geeks.ui.settings.SettingsDialog
import de.kleinski.greek4geeks.ui.stats.StatsScreen
import de.kleinski.greek4geeks.ui.vocab.VocabPracticeMode
import de.kleinski.greek4geeks.ui.vocab.VocabScreen
import de.kleinski.greek4geeks.ui.vocab.VocabSessionScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class TopTab(val label: String, val icon: ImageVector) {
    HOME("Start", Icons.Rounded.Home),
    LEARN("Lernen", Icons.Rounded.School),
    VOCAB("Vokabeln", Icons.Rounded.Style),
    PRAXIS("Praxis", Icons.Rounded.Bolt),
    REFERENCE("Referenz", Icons.AutoMirrored.Rounded.MenuBook)
}

private data class ActiveQuickDrillSession(
    val title: String,
    val cards: List<QuickDrillCard>,
    val regenerate: () -> List<QuickDrillCard>
)

private data class ActiveVocabSession(
    val title: String,
    val entries: List<VocabEntry>,
    val allPool: List<VocabEntry>,
    val mode: VocabPracticeMode
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Greek4GeeksRoot(
    container: AppContainer,
    windowWidthSizeClass: WindowWidthSizeClass
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val allCards by container.srsRepository.observeAllCards().collectAsStateWithLifecycle(initialValue = emptyList())
    val allLogs by container.srsRepository.observeAllLogs().collectAsStateWithLifecycle(initialValue = emptyList())
    val readModuleIds by container.progressRepository.observeReadModuleIds().collectAsStateWithLifecycle(initialValue = emptySet())
    val ttsAvailability by container.speechPlayer.availability.collectAsStateWithLifecycle()

    var manifest by remember { mutableStateOf<ContentManifest?>(null) }
    var modules by remember { mutableStateOf<List<GrammarModule>>(emptyList()) }
    var tables by remember { mutableStateOf<List<GrammarTable>>(emptyList()) }
    var glossary by remember { mutableStateOf<List<GlossaryEntry>>(emptyList()) }
    var vocabSets by remember { mutableStateOf<List<VocabSet>>(emptyList()) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var currentTab by remember { mutableStateOf(TopTab.HOME) }
    var selectedModuleId by remember { mutableStateOf<String?>(null) }
    var selectedTableId by remember { mutableStateOf<String?>(null) }
    var activePracticeItems by remember { mutableStateOf<List<PracticeItem>?>(null) }
    var activeQuickDrill by remember { mutableStateOf<ActiveQuickDrillSession?>(null) }
    var activeVocabSession by remember { mutableStateOf<ActiveVocabSession?>(null) }
    var speakPracticeRequest by remember { mutableStateOf<SpeakPracticeRequest?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showStatsScreen by remember { mutableStateOf(false) }
    var showGlossaryDialog by remember { mutableStateOf(false) }
    var forceShowOnboarding by remember { mutableStateOf(false) }
    var isUsingCachedContent by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<ContentUpdateInfo?>(null) }
    var isSyncingContent by remember { mutableStateOf(false) }
    var syncStatusMessage by remember { mutableStateOf<String?>(null) }
    var isProcessingBackup by remember { mutableStateOf(false) }
    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var pendingImportPreview by remember { mutableStateOf<LearningBackupPreview?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingBackup = true
            backupStatusMessage = null
            runCatching {
                val exported = container.learningBackupManager.exportBackup()
                withContext(Dispatchers.IO) {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("Ausgabedatei konnte nicht geöffnet werden.")
                    out.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(exported.json)
                    }
                }
                exported
            }.onSuccess { exported ->
                backupStatusMessage =
                    "Exportiert: ${exported.cardCount} Karten, ${exported.reviewLogCount} Verlaufseinträge, ${exported.readModuleCount} gelesene Module."
            }.onFailure { err ->
                backupStatusMessage = "Export fehlgeschlagen: ${err.message ?: "Unbekannter Fehler"}"
            }
            isProcessingBackup = false
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingBackup = true
            backupStatusMessage = null
            runCatching {
                val rawJson = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: error("Backup-Datei konnte nicht geöffnet werden.")
                    val maxBytes = 20 * 1024 * 1024
                    input.use { stream ->
                        val bytes = stream.readNBytes(maxBytes + 1)
                        if (bytes.size > maxBytes) {
                            error("Backup-Datei ist größer als 20 MB.")
                        }
                        bytes.toString(Charsets.UTF_8)
                    }
                }
                container.learningBackupManager.parseAndPreview(rawJson).getOrThrow()
            }.onSuccess { preview ->
                pendingImportPreview = preview
            }.onFailure { err ->
                backupStatusMessage = "Import fehlgeschlagen: ${err.message ?: "Ungültige Backup-Datei"}"
            }
            isProcessingBackup = false
        }
    }

    suspend fun reloadContentFromRepo() {
        val m = container.contentRepository.getManifest()
        val mods = container.contentRepository.getAllModules()
        val tbls = container.contentRepository.getAllTables()
        val glos = container.contentRepository.getGlossary()
        val vocs = container.contentRepository.getAllVocabSets()
        val cached = container.contentRepository.isUsingCachedContent()
        manifest = m
        modules = mods
        tables = tbls
        glossary = glos
        vocabSets = vocs
        isUsingCachedContent = cached
    }

    fun triggerContentSync() {
        if (isSyncingContent) return
        scope.launch {
            isSyncingContent = true
            syncStatusMessage = null
            when (val res = container.contentRepository.syncContent(force = false)) {
                is ContentSyncResult.UpToDate -> {
                    syncStatusMessage = "Bereits auf dem neuesten Stand (v${res.version})."
                    availableUpdate = null
                }
                is ContentSyncResult.Updated -> {
                    reloadContentFromRepo()
                    availableUpdate = null
                    syncStatusMessage = "Aktualisiert auf v${res.newVersion} (${res.moduleCount} Module, ${res.tableCount} Tabellen)."
                }
                is ContentSyncResult.IncompatibleSchema -> {
                    syncStatusMessage = "Neue Inhalte erfordern ein App-Update (Schema v${res.remoteSchemaVersion})."
                }
                is ContentSyncResult.Error -> {
                    syncStatusMessage = "Update fehlgeschlagen: ${res.message}"
                }
            }
            isSyncingContent = false
        }
    }

    LaunchedEffect(settings.ttsSpeechRate) {
        container.speechPlayer.setSpeechRate(settings.ttsSpeechRate)
    }

    LaunchedEffect(Unit) {
        runCatching {
            reloadContentFromRepo()
        }.onFailure { err ->
            loadError = err.message ?: "Fehler beim Laden der Lerninhalte."
        }
        // Non-blocking background check for newer GitHub content
        availableUpdate = container.contentRepository.checkForContentUpdate()
    }

    val tablesById = remember(tables) { tables.associateBy { it.id } }
    val isExpanded = windowWidthSizeClass != WindowWidthSizeClass.Compact

    // Focus Mode: Vocab Session Screen
    val vocabSession = activeVocabSession
    if (vocabSession != null) {
        VocabSessionScreen(
            sessionTitle = vocabSession.title,
            entries = vocabSession.entries,
            allPool = vocabSession.allPool,
            mode = vocabSession.mode,
            onRecordVocabRating = { vocabId, rating, wasAutoRated, markedUnsure ->
                val now = System.currentTimeMillis()
                val key = SrsCard.key(SrsItemType.VOCAB, vocabId)
                val existing = container.srsRepository.getCard(key) ?: SrsCard(
                    cardKey = key,
                    itemType = SrsItemType.VOCAB,
                    itemId = vocabId,
                    moduleId = null
                )
                val outcome = container.srsScheduler.schedule(existing, rating, now)
                container.srsRepository.upsertCard(outcome.updatedCard)
                container.srsRepository.logReview(
                    cardKey = key,
                    rating = rating,
                    wasAutoRated = wasAutoRated,
                    markedUnsure = markedUnsure,
                    responseTimeMs = 0L,
                    reviewedAt = now
                )
            },
            onSpeak = { text -> container.speechPlayer.speak(text) },
            onPracticeSpeak = { el, de -> speakPracticeRequest = SpeakPracticeRequest(el, de) },
            onPlayFeedbackSfx = { ok ->
                if (ok) container.sfxPlayer.playCorrect(settings.sfxEnabled)
                else container.sfxPlayer.playWrong(settings.sfxEnabled)
            },
            onClose = { activeVocabSession = null }
        )
        speakPracticeRequest?.let { req ->
            SpeakPracticeDialog(
                request = req,
                onSpeakTarget = { container.speechPlayer.speak(it) },
                onPlayFeedbackSfx = { ok ->
                    if (ok) container.sfxPlayer.playCorrect(settings.sfxEnabled)
                    else container.sfxPlayer.playWrong(settings.sfxEnabled)
                },
                onDismiss = { speakPracticeRequest = null }
            )
        }
        return
    }

    // Focus Mode: Quick Drill / Praxis Special Trainer Screen
    val quickDrillState = activeQuickDrill
    if (quickDrillState != null) {
        QuickDrillScreen(
            title = quickDrillState.title,
            cards = quickDrillState.cards,
            onSpeak = { text -> container.speechPlayer.speak(text) },
            onPracticeSpeak = { el, de -> speakPracticeRequest = SpeakPracticeRequest(el, de) },
            onPlayFeedbackSfx = { ok ->
                if (ok) container.sfxPlayer.playCorrect(settings.sfxEnabled)
                else container.sfxPlayer.playWrong(settings.sfxEnabled)
            },
            onRestart = {
                activeQuickDrill = quickDrillState.copy(cards = quickDrillState.regenerate())
            },
            onClose = { activeQuickDrill = null }
        )
        speakPracticeRequest?.let { req ->
            SpeakPracticeDialog(
                request = req,
                onSpeakTarget = { container.speechPlayer.speak(it) },
                onPlayFeedbackSfx = { ok ->
                    if (ok) container.sfxPlayer.playCorrect(settings.sfxEnabled)
                    else container.sfxPlayer.playWrong(settings.sfxEnabled)
                },
                onDismiss = { speakPracticeRequest = null }
            )
        }
        return
    }

    // Focus Mode: Practice Screen takes full viewport without navigation chrome
    val practiceItems = activePracticeItems
    if (practiceItems != null) {
        PracticeScreen(
            items = practiceItems,
            tablesById = tablesById,
            deepDiveDefault = settings.deepDiveByDefault,
            onRecordAnswer = { moduleId, conceptId, exerciseId, isCorrect, usedHint, responseTimeMs ->
                container.recordExerciseOutcomeUseCase.recordAnswer(
                    moduleId = moduleId,
                    conceptId = conceptId,
                    exerciseId = exerciseId,
                    isCorrect = isCorrect,
                    usedHint = usedHint,
                    responseTimeMs = responseTimeMs,
                    nowMillis = System.currentTimeMillis()
                )
            },
            onMarkUnsure = { snapshot ->
                container.recordExerciseOutcomeUseCase.downgradeToUnsure(
                    snapshot = snapshot,
                    nowMillis = System.currentTimeMillis()
                ).intervalDays
            },
            onSpeak = { text, audioRef -> container.speechPlayer.speak(text, audioRef) },
            onPracticeSpeak = { el, de -> speakPracticeRequest = SpeakPracticeRequest(el, de) },
            onPlayFeedbackSfx = { ok ->
                if (ok) container.sfxPlayer.playCorrect(settings.sfxEnabled)
                else container.sfxPlayer.playWrong(settings.sfxEnabled)
            },
            onClose = { activePracticeItems = null }
        )
        speakPracticeRequest?.let { req ->
            SpeakPracticeDialog(
                request = req,
                onSpeakTarget = { container.speechPlayer.speak(it) },
                onPlayFeedbackSfx = { ok ->
                    if (ok) container.sfxPlayer.playCorrect(settings.sfxEnabled)
                    else container.sfxPlayer.playWrong(settings.sfxEnabled)
                },
                onDismiss = { speakPracticeRequest = null }
            )
        }
        return
    }

    // Fullscreen Stats / Learning Profile
    if (showStatsScreen && manifest != null) {
        val statsCalculator = remember(container.srsScheduler) { LearningStatsCalculator(container.srsScheduler) }
        val statsSnapshot = remember(modules, allCards, allLogs) {
            statsCalculator.compute(
                modules = modules,
                cards = allCards,
                logs = allLogs,
                nowMillis = System.currentTimeMillis()
            )
        }
        StatsScreen(
            stats = statsSnapshot,
            onTrainModule = { modId ->
                showStatsScreen = false
                scope.launch {
                    activePracticeItems = container.buildPracticeSessionUseCase.buildModuleSession(modId)
                }
            },
            onClose = { showStatsScreen = false }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (currentTab) {
                            TopTab.HOME -> "greek4geeks"
                            TopTab.LEARN -> "Lernen"
                            TopTab.VOCAB -> "Vokabeln"
                            TopTab.PRAXIS -> "Praxis"
                            TopTab.REFERENCE -> "Referenz"
                        }
                    )
                },
                actions = {
                    IconButton(onClick = { showStatsScreen = true }) {
                        Icon(Icons.Rounded.BarChart, contentDescription = "Lernprofil & Statistik")
                    }
                    IconButton(onClick = { showGlossaryDialog = true }) {
                        Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "Glossar")
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Einstellungen")
                    }
                }
            )
        },
        bottomBar = {
            if (!isExpanded) {
                NavigationBar {
                    TopTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isExpanded) {
                NavigationRail {
                    TopTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                when {
                    loadError != null -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(loadError!!)
                        }
                    }
                    manifest == null -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    else -> {
                        when (currentTab) {
                            TopTab.HOME -> HomeScreen(
                                modules = modules,
                                allCards = allCards,
                                readModuleIds = readModuleIds,
                                nowMillis = System.currentTimeMillis(),
                                availableUpdate = availableUpdate,
                                isSyncingContent = isSyncingContent,
                                onSyncContent = { triggerContentSync() },
                                onStartDueReview = {
                                    scope.launch {
                                        activePracticeItems = container.buildPracticeSessionUseCase
                                            .buildDueSession(System.currentTimeMillis())
                                    }
                                },
                                onStartQuickDrill = { focus ->
                                    val gen = {
                                        container.quickDrillGenerator.generate(
                                            tables = tables,
                                            focus = focus,
                                            srsCards = allCards,
                                            count = 10
                                        )
                                    }
                                    activeQuickDrill = ActiveQuickDrillSession(focus.labelDe, gen(), gen)
                                },
                                onOpenStats = { showStatsScreen = true },
                                onOpenModule = { modId ->
                                    selectedModuleId = modId
                                    currentTab = TopTab.LEARN
                                }
                            )

                            TopTab.LEARN -> LearnScreen(
                                modules = modules,
                                tablesById = tablesById,
                                selectedModuleId = selectedModuleId,
                                readModuleIds = readModuleIds,
                                deepDiveDefault = settings.deepDiveByDefault,
                                isTwoPane = isExpanded,
                                onSelectModule = { selectedModuleId = it },
                                onMarkTheoryRead = { modId ->
                                    scope.launch {
                                        container.progressRepository.markTheoryRead(modId, System.currentTimeMillis())
                                    }
                                },
                                onStartModulePractice = { modId ->
                                    scope.launch {
                                        activePracticeItems = container.buildPracticeSessionUseCase
                                            .buildModuleSession(modId)
                                    }
                                },
                                onSpeak = { text, audioRef -> container.speechPlayer.speak(text, audioRef) },
                                onSpeakSpeaker = { text, speakerIdx -> container.speechPlayer.speak(text, speakerIndex = speakerIdx) },
                                onPlayDialogue = { lines -> container.speechPlayer.speakDialogue(lines) },
                                onPracticeSpeak = { el, de -> speakPracticeRequest = SpeakPracticeRequest(el, de) }
                            )

                            TopTab.VOCAB -> VocabScreen(
                                vocabSets = vocabSets,
                                allCards = allCards,
                                nowMillis = System.currentTimeMillis(),
                                onStartVocabSession = { title, entries, allPool, mode ->
                                    activeVocabSession = ActiveVocabSession(title, entries, allPool, mode)
                                }
                            )

                            TopTab.PRAXIS -> PraxisScreen(
                                onStartTrainer = { trainerType: SpecialTrainerType, count: Int ->
                                    val gen = {
                                        container.specialTrainerGenerator.generate(
                                            type = trainerType,
                                            tables = tables,
                                            vocabSets = vocabSets,
                                            srsCards = allCards,
                                            count = count
                                        )
                                    }
                                    activeQuickDrill = ActiveQuickDrillSession(trainerType.titleDe, gen(), gen)
                                }
                            )

                            TopTab.REFERENCE -> ReferenceScreen(
                                tables = tables,
                                glossary = glossary,
                                selectedTableId = selectedTableId,
                                deepDiveDefault = settings.deepDiveByDefault,
                                isTwoPane = isExpanded,
                                onSelectTable = { selectedTableId = it },
                                onStartTableDrill = { tableId ->
                                    scope.launch {
                                        activePracticeItems = container.buildPracticeSessionUseCase
                                            .buildTableDrillSession(tableId)
                                    }
                                },
                                onSpeak = { text, audioRef -> container.speechPlayer.speak(text, audioRef) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            settings = settings,
            ttsAvailability = ttsAvailability,
            contentVersion = manifest?.contentVersion ?: "0.1.0",
            schemaVersion = manifest?.schemaVersion ?: "0.1.0",
            isUsingCachedContent = isUsingCachedContent,
            isSyncingContent = isSyncingContent,
            syncStatusMessage = syncStatusMessage,
            isProcessingBackup = isProcessingBackup,
            backupStatusMessage = backupStatusMessage,
            onSetThemeSource = { src -> scope.launch { container.settingsRepository.setThemeSource(src) } },
            onSetDarkMode = { pref -> scope.launch { container.settingsRepository.setDarkMode(pref) } },
            onSetDeepDiveDefault = { en -> scope.launch { container.settingsRepository.setDeepDiveByDefault(en) } },
            onSetTtsRate = { rate -> scope.launch { container.settingsRepository.setTtsSpeechRate(rate) } },
            onSetSfxEnabled = { en -> scope.launch { container.settingsRepository.setSfxEnabled(en) } },
            onTestTts = { container.speechPlayer.speak("Καλημέρα! Καλώς ήρθες στο greek4geeks.") },
            onSyncContent = { triggerContentSync() },
            onExportBackup = {
                if (!isProcessingBackup) {
                    exportBackupLauncher.launch("greek4geeks-backup-${LocalDate.now()}.json")
                }
            },
            onImportBackup = {
                if (!isProcessingBackup) {
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
            },
            onReplayOnboarding = {
                showSettings = false
                forceShowOnboarding = true
            },
            onDismiss = { showSettings = false }
        )
    }

    pendingImportPreview?.let { preview ->
        val dateLabel = preview.backup.exportedAt.take(10).ifBlank { "unbekannt" }
        val settingsInfo = if (preview.hasSettings) "inkl. App-Einstellungen" else "ohne App-Einstellungen"
        AlertDialog(
            onDismissRequest = {
                if (!isProcessingBackup) pendingImportPreview = null
            },
            title = { Text("Lernstand wiederherstellen?") },
            text = {
                Text(
                    "Backup vom $dateLabel ($settingsInfo):\n" +
                        "• ${preview.cardCount} SRS-Karten\n" +
                        "• ${preview.reviewLogCount} Verlaufseinträge\n" +
                        "• ${preview.readModuleCount} gelesene Module\n\n" +
                        "Der aktuelle lokale Lernstand wird dabei vollständig ersetzt."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isProcessingBackup,
                    onClick = {
                        scope.launch {
                            isProcessingBackup = true
                            when (val res = container.learningBackupManager.importBackup(preview.backup)) {
                                is LearningBackupImportResult.Success -> {
                                    backupStatusMessage =
                                        "Importiert: ${res.cardCount} Karten, ${res.reviewLogCount} Verlaufseinträge, ${res.readModuleCount} gelesene Module."
                                }
                                is LearningBackupImportResult.Error -> {
                                    backupStatusMessage = "Import fehlgeschlagen: ${res.message}"
                                }
                            }
                            pendingImportPreview = null
                            isProcessingBackup = false
                        }
                    }
                ) {
                    Text("Wiederherstellen")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isProcessingBackup,
                    onClick = { pendingImportPreview = null }
                ) {
                    Text("Abbrechen")
                }
            }
        )
    }

    if (showGlossaryDialog && glossary.isNotEmpty()) {
        GlossaryDialog(
            entries = glossary,
            onSpeak = { text -> container.speechPlayer.speak(text) },
            onDismiss = { showGlossaryDialog = false }
        )
    }

    if (manifest != null && (!settings.hasCompletedOnboarding || forceShowOnboarding)) {
        OnboardingWizardDialog(
            onFinish = {
                forceShowOnboarding = false
                scope.launch { container.settingsRepository.setOnboardingCompleted(true) }
            }
        )
    }

    speakPracticeRequest?.let { req ->
        SpeakPracticeDialog(
            request = req,
            onSpeakTarget = { container.speechPlayer.speak(it) },
            onPlayFeedbackSfx = { ok ->
                if (ok) container.sfxPlayer.playCorrect(settings.sfxEnabled)
                else container.sfxPlayer.playWrong(settings.sfxEnabled)
            },
            onDismiss = { speakPracticeRequest = null }
        )
    }
}
