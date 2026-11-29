package de.kleinski.greek4geeks.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.kleinski.greek4geeks.AppContainer
import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.domain.model.ContentManifest
import de.kleinski.greek4geeks.domain.model.ContentSyncResult
import de.kleinski.greek4geeks.domain.model.ContentUpdateInfo
import de.kleinski.greek4geeks.domain.model.GlossaryEntry
import de.kleinski.greek4geeks.domain.model.GrammarModule
import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.usecase.LearningStatsCalculator
import de.kleinski.greek4geeks.domain.usecase.PracticeItem
import de.kleinski.greek4geeks.domain.usecase.QuickDrillCard
import de.kleinski.greek4geeks.domain.usecase.QuickDrillFocus
import de.kleinski.greek4geeks.ui.components.SpeakPracticeDialog
import de.kleinski.greek4geeks.ui.components.SpeakPracticeRequest
import de.kleinski.greek4geeks.ui.drill.QuickDrillScreen
import de.kleinski.greek4geeks.ui.home.HomeScreen
import de.kleinski.greek4geeks.ui.learn.LearnScreen
import de.kleinski.greek4geeks.ui.onboarding.OnboardingWizardDialog
import de.kleinski.greek4geeks.ui.practice.PracticeScreen
import de.kleinski.greek4geeks.ui.reference.GlossaryDialog
import de.kleinski.greek4geeks.ui.reference.ReferenceScreen
import de.kleinski.greek4geeks.ui.settings.SettingsDialog
import de.kleinski.greek4geeks.ui.stats.StatsScreen
import kotlinx.coroutines.launch

enum class TopTab(val label: String, val icon: ImageVector) {
    HOME("Start", Icons.Rounded.Home),
    LEARN("Lernen", Icons.Rounded.School),
    REFERENCE("Nachschlagen", Icons.AutoMirrored.Rounded.MenuBook)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Greek4GeeksRoot(
    container: AppContainer,
    windowWidthSizeClass: WindowWidthSizeClass
) {
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val allCards by container.srsRepository.observeAllCards().collectAsStateWithLifecycle(initialValue = emptyList())
    val allLogs by container.srsRepository.observeAllLogs().collectAsStateWithLifecycle(initialValue = emptyList())
    val readModuleIds by container.progressRepository.observeReadModuleIds().collectAsStateWithLifecycle(initialValue = emptySet())
    val ttsAvailability by container.speechPlayer.availability.collectAsStateWithLifecycle()

    var manifest by remember { mutableStateOf<ContentManifest?>(null) }
    var modules by remember { mutableStateOf<List<GrammarModule>>(emptyList()) }
    var tables by remember { mutableStateOf<List<GrammarTable>>(emptyList()) }
    var glossary by remember { mutableStateOf<List<GlossaryEntry>>(emptyList()) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var currentTab by remember { mutableStateOf(TopTab.HOME) }
    var selectedModuleId by remember { mutableStateOf<String?>(null) }
    var selectedTableId by remember { mutableStateOf<String?>(null) }
    var activePracticeItems by remember { mutableStateOf<List<PracticeItem>?>(null) }
    var activeQuickDrill by remember { mutableStateOf<Pair<QuickDrillFocus, List<QuickDrillCard>>?>(null) }
    var speakPracticeRequest by remember { mutableStateOf<SpeakPracticeRequest?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showStatsScreen by remember { mutableStateOf(false) }
    var showGlossaryDialog by remember { mutableStateOf(false) }
    var forceShowOnboarding by remember { mutableStateOf(false) }
    var isUsingCachedContent by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<ContentUpdateInfo?>(null) }
    var isSyncingContent by remember { mutableStateOf(false) }
    var syncStatusMessage by remember { mutableStateOf<String?>(null) }

    suspend fun reloadContentFromRepo() {
        val m = container.contentRepository.getManifest()
        val mods = container.contentRepository.getAllModules()
        val tbls = container.contentRepository.getAllTables()
        val glos = container.contentRepository.getGlossary()
        val cached = container.contentRepository.isUsingCachedContent()
        manifest = m
        modules = mods
        tables = tbls
        glossary = glos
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

    // Focus Mode: Quick Drill Screen
    val quickDrillState = activeQuickDrill
    if (quickDrillState != null) {
        val (drillFocus, drillCards) = quickDrillState
        QuickDrillScreen(
            focus = drillFocus,
            cards = drillCards,
            onSpeak = { text -> container.speechPlayer.speak(text) },
            onPracticeSpeak = { el, de -> speakPracticeRequest = SpeakPracticeRequest(el, de) },
            onPlayFeedbackSfx = { ok ->
                if (ok) container.sfxPlayer.playCorrect(settings.sfxEnabled)
                else container.sfxPlayer.playWrong(settings.sfxEnabled)
            },
            onRestart = {
                val fresh = container.quickDrillGenerator.generate(
                    tables = tables,
                    focus = drillFocus,
                    srsCards = allCards,
                    count = 10
                )
                activeQuickDrill = drillFocus to fresh
            },
            onClose = { activeQuickDrill = null }
        )
        speakPracticeRequest?.let { req ->
            SpeakPracticeDialog(
                request = req,
                onSpeakTarget = { container.speechPlayer.speak(it) },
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
                            TopTab.REFERENCE -> "Nachschlagen"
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
                                    val cards = container.quickDrillGenerator.generate(
                                        tables = tables,
                                        focus = focus,
                                        srsCards = allCards,
                                        count = 10
                                    )
                                    activeQuickDrill = focus to cards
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
            onSetThemeSource = { src -> scope.launch { container.settingsRepository.setThemeSource(src) } },
            onSetDarkMode = { pref -> scope.launch { container.settingsRepository.setDarkMode(pref) } },
            onSetDeepDiveDefault = { en -> scope.launch { container.settingsRepository.setDeepDiveByDefault(en) } },
            onSetTtsRate = { rate -> scope.launch { container.settingsRepository.setTtsSpeechRate(rate) } },
            onSetSfxEnabled = { en -> scope.launch { container.settingsRepository.setSfxEnabled(en) } },
            onTestTts = { container.speechPlayer.speak("Καλημέρα! Καλώς ήρθες στο greek4geeks.") },
            onSyncContent = { triggerContentSync() },
            onReplayOnboarding = {
                showSettings = false
                forceShowOnboarding = true
            },
            onDismiss = { showSettings = false }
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
            onDismiss = { speakPracticeRequest = null }
        )
    }
}
