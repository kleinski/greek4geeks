# greek4geeks – Spezifikation (v0.1.7)

> **Aktueller Stand:** App **`0.1.7`** · Content **`0.1.17`** · JSON-Schema **`0.1.0`**

## 1. Ziel & Leitbild

**greek4geeks** ist eine native Android-App (Kotlin, Jetpack Compose, Material 3) zum systematischen Vertiefen der neugriechischen Grammatik und des Alltagswortschatzes. Die App schließt die Lücke nach spielerischen Einstiegskursen (z. B. Duolingo), indem sie die zugrundeliegenden Regeln, Flexionssysteme, Kontraste und Alltagsroutinen transparent erklärt und aktiv trainiert.

Obwohl das Projekt aus eigenem Bedarf entsteht, ist es von Grund auf so konzipiert, dass es auch für andere Lernende nützlich und erweiterbar ist – inklusive Over-the-Air Content-Updates über GitHub für Module, Tabellen und Vokabel-Sets.

### Versionierungs-Konvention (entkoppelt)
- **App-Version (`VERSION`):** Startet bei `0.1.0` und bleibt im Zweig **`0.1.x`**, solange keine öffentlichen Schnittstellen, JSON-Schemas oder Room-Datenbankverträge inkompatibel geändert werden.
- **Inhalts-Version (`manifest.json → contentVersion`):** Wird unabhängig von der App-Version erhöht, sodass neue Module, Tabellen und Übungen ohne APK-Neuinstallation direkt von GitHub nachgeladen werden können.
- **Schema-Version (`schemaVersion`):** Aktuell `0.1.0`; schützt ältere App-Versionen beim Remote-Sync vor künftigen inkompatiblen Datenformaten.

---

## 2. Didaktisches Konzept

### 2.1 Sprache, Alltagsbegriffe & Zwei-Ebenen-Theorie
- **App- und Erklärungssprache:** Vollständig **Deutsch** (mit gezielten Vergleichen zur deutschen Grammatik, z. B. Kasussystem oder Zeitformen).
- **Alltagsbegriffe zuerst:** Grammatikalische Fachbegriffe (wie *Aorist*, *Imperfektiv*, *Augment*, *Mediopassiv*) werden in der Kompakt-Ansicht und in Tabellenköpfen immer mit alltagsnahen deutschen Bezeichnungen eingeführt (z. B. *Abgeschlossene Vergangenheit (Aorist)*, *Vorsilbe `έ-` (Augment)*).
- **Zwei Erklär-Ebenen (umschaltbar):**
  1. **Kompakt (Standard):** Pragmatische Faustregeln, Merksätze, aufklappbare Stolperfallen, anklickbare Hör-Chips und kurze Beispielsätze.
  2. **Vertiefung (optional einblendbar):** Linguistische Systematik (Verbklassen A / B1 / B2, Dreisilben-Betonungsgesetz, Terminologie, morphologische Hintergründe). Umschaltbar pro Modul oder als globale Voreinstellung.

### 2.2 Lernfluss (Hybrid, Substories) & Onboarding
- **4-stufiger Einführungs-Wizard** beim ersten App-Start (Zustand in Room gespeichert, jederzeit über die Einstellungen erneut aufrufbar).
- **Empfohlener Lernpfad** als strukturierte Orientierung (Kapitel 01–08 → Theorie → Training), ohne harte Sperren.
- **Kapitel-Substories (`HorizontalPager`):** Jedes Modul wird automatisch in kompakte Seiten (je 1 Theorie-Abschnitt + ggf. 1 Mini-Dialog) unterteilt. Swipen nach links/rechts ist jederzeit möglich; oben zeigen antippbare Story-Balken (`Abschnitt 1/N`) den Fortschritt, am Seitenende stehen **„Zurück“ / „Weiter“** (auf der letzten Seite **„Trainieren“**). Der „Gelesen“-Haken wird erst auf der letzten Seite gesetzt; oben rechts gibt es ein Schnellstart-Trainieren-Icon.

### 2.3 Grammatik-Module (Stand Content `0.1.3` – 8 Module, 56 Übungen, 5 Dialoge)

| Nr. | Modul-ID | Schwerpunkt | Inhaltlicher Fokus |
| :--- | :--- | :--- | :--- |
| 01 | `mod_aspect_01` | **Verb-Aspekt & Stammbildung** | Verlauf vs. Einmalig, Präsens- vs. Aorist-Stamm (Klasse A), `να`-Formen, Konsonanten-Verschmelzungen (`ψ/ξ/σ`) |
| 02 | `mod_aspect_02` | **Verbklasse B & unregelmäßige Verben** | Endungsbetonte Verben (`μιλάω` / `μπορώ`) & Top-12 unregelmäßige Vergangenheitsstämme (`είδα`, `είπα`, `πήγα`, `έφαγα` …) |
| 03 | `mod_aspect_03` | **Vergangenheit: Verlauf vs. Einmalig** | Imperfekt (`έγραφα`, Gewohnheit/Hintergrund) vs. Aorist (`έγραψα`, abgeschlossenes Ereignis) |
| 04 | `mod_passive_01` | **Passiv & Mediopassiv** | `-ομαι`-Verben in Gegenwart & Vergangenheit (`-θηκα` / `-τηκα`), Reflexiv & Deponentien (`έρχομαι`, `σκέφτομαι`) |
| 05 | `mod_cases_01` | **Deklination & Fälle** | Nominativ, Genitiv, Akkusativ, Vokativ bei Kernklassen (`-ος`, `-α/-η`, `-ο/-ι`) inkl. Akzentverschiebung |
| 06 | `mod_cases_02` | **Weitere Substantive & Adjektive** | Maskulina auf `-ας/-ης` (`ο πατέρας`, `ο μαθητής`), Neutra auf `-μα` (`το πρόβλημα → του προβλήματος`), Adjektiv-Angleichung (`καλός/καλή/καλό`) |
| 07 | `mod_clitics_01` | **Klitische Pronomen** | Kurze Personalpronomen (Genitiv + Akkusativ), Stellung vor dem Verb (`μου το έδωσε`) vs. nach Imperativ (`δώσε μου το!`) |
| 08 | `mod_syntax_01` | **Verneinung & Satzbau** | `δεν` (Fakten) vs. `μην` (nach `να` & Verbote), Relativsätze mit `που`, Bedingungen mit `αν` vs. zeitliches `όταν` |

### 2.4 Übungsformate (komplett per Tap bedienbar)
Alle vier Formate sind vollständig implementiert (auch auf Tablets mit angeschlossener Hardware-Tastatur):

1. **`CLOZE_MC` (Lückentext mit Auswahl):** Satz mit Lücke (`___`); Auswahl der korrekten Form aus plausiblen Distraktoren.
2. **`SENTENCE_ORDER` (Satzbau / Wort-Chips):** Vorgegebene Wort-Chips in die korrekte Reihenfolge tippen (inkl. optionaler `alternativeOrders` und Distraktor-Chips).
3. **`TABLE_DRILL` (Tabellen-Drill):** Interaktive Referenz-Tabelle mit fixierter linker Personen-/Kasus-Spalte und 2–4 ausgeblendeten Zellen; fehlende Formen werden per Tap aus Auswahl-Chips eingesetzt. Nutzt direkt die zentralen Tabellen-JSONs als Single Source of Truth.
4. **`CONTRAST_CHOICE` (Kontrast-Entscheidung):** Kurzer Kontext/Satz → Entscheidung zwischen 2–3 grammatikalischen Konzepten mit unmittelbarer Regel-Begründung im Feedback.

*Architektonische Vorbereitung für `0.2.0+`:* Das JSON-Schema reserviert bereits den Aufgabentyp `FREE_TEXT` (freies griechisches Tippen mit optionaler Tonos-Toleranz `tonosStrictDefault: Boolean`).

### 2.5 Nachschlage-Bereich, Alphabet & Glossar
- **9 Referenz-Tabellen** (filterbar nach Kategorie & Echtzeit-Suche):
  - **Alphabet & Aussprache (`tbl_alphabet_pronunciation`):** Alle 24 griechischen Buchstaben (`Α α` – `Ω ω`) plus die 8 wichtigsten Buchstabenpaare (`αι`, `ει/οι`, `ου`, `αυ/ευ`, `μπ`, `ντ`, `γκ/γγ`, `τσ/τζ`) – einzeln und im Beispielwort anklickbar zum Anhören.
  - **8 Grammatik-Tabellen** (Verben A/B/Unregelmäßige/Passiv, Nomen-Kernklassen & Erweiterung, Klitika, Verneinung/Satzbau) mit farbig hervorgehobenen Endungen, fixierter linker Zeilen-Spalte, Zell-Fußnoten, **„Deutsch einblenden“**-Inline-Toggle und **„DE-Übersicht“**-Overlay.
- **Begriffs-Glossar (`glossary.json`):** 12 zentrale Grammatik-Begriffe (u. a. *Aorist*, *Imperfektiv*, *Perfektiv*, *Augment*, *Konjunktiv*, *Mediopassiv*, *Deponens*, *Klitika*, *Tonos*, *Dreisilbenregel*) in Alltagssprache mit vorlesbaren Beispielen – erreichbar über den Filter **„Glossar“** in *Nachschlagen* sowie jederzeit über das **`?`-Icon** in der TopAppBar.

### 2.6 Vokabeltrainer (`Vokabeln`-Tab, Content `0.1.17`)
- **11 thematische Vokabel-Sets (550 Einträge, je 50 Wörter):** *Alltag & Café* (`vocset_everyday`), *Reisen, Wege & Orte* (`vocset_travel`), *Einkaufen, Essen & Maße* (`vocset_shopping`), *Kernverben & Eigenschaften* (`vocset_core_verbs`), *PC & Computer* (`vocset_pc_computer`), *Tiere* (`vocset_tiere`), *Pflanzen* (`vocset_pflanzen`), *Wetter* (`vocset_wetter`), *Körperteile* (`vocset_koerperteile`), *Musik* (`vocset_musik`) und *Sport* (`vocset_sport`), jeweils mit Artikel/Wortart, griechischem Begriff, deutscher Bedeutung und Beispielsatz (`el-GR` TTS + Mikrofon).
- **Zwei Modi pro Session:**
  1. **4er-Auswahl:** Griechisch ↔ Deutsch im Wechsel mit plausiblen Distraktoren, automatischer FSRS-Bewertung (`GOOD`/`AGAIN`) + **„War unsicher“** (`HARD`).
  2. **Anki-Karteikarte:** Vorderseite zeigen → umdrehen → manuelle FSRS-Bewertung (**Nochmal / Schwer / Gut / Leicht**).
- Vollständig lokal in Room unter `SrsItemType.VOCAB` gespeichert und über GitHub OTA erweiterbar.

### 2.7 Praxis-Spezialtrainer (`Praxis`-Tab)
10 dedizierte, prozedural generierte Alltags- und Grammatik-Drills (`SpecialTrainerGenerator`), wählbar mit **10, 15 oder 20 Karten** + Auto-Vorlesen:
1. **Buchstaben & Aussprache** (`ALPHABET`) – alle 24 Buchstaben (`Α α` – `Ω ω`), 8 Buchstabenpaare (`αι`, `ει/οι`, `ου`, `αυ/ευ`, `μπ`, `ντ`, `γκ/γγ`, `τσ/τζ`) & integrierte **Hör-Runde per TTS**
2. **Uhrzeiten** (`TIME`) – volle Stunden, `και μισή`, `και τέταρτο`, `παρά τέταρτο`, Minuten
3. **Zahlen 0–999** (`NUMBERS`) – inkl. Genus-Angleichung (`ένας/μία/ένα`, `τρεις/τρία`, `τέσσερις/τέσσερα`) & Hunderter
4. **Gewichte & Entfernungen** (`UNITS`) – Kilo, Gramm, Liter, Meter, Kilometer, `μισό κιλό`
5. **Konjugation & Deklination** (`CONJUGATION_DECLENSION`) – Endungs- & Stamm-Drills aus allen Tabellen
6. **Artikel-Blitz (`ο / η / το`)** (`ARTICLE_BLITZ`) – Genus- & Fall-Sicherheit
7. **Wochentage, Monate & Datum** (`CALENDAR`) – Tage, Monate, Jahreszeiten, Daten
8. **Preise & Einkaufen** (`PRICES_SHOPPING`) – `Πόσο κάνει;` / `Πόσο κάνουν;`, Euro & Cent
9. **Wegbeschreibung & Präpositionen** (`DIRECTIONS`) – Richtungen & `σε + Artikel` (`στο/στη/στον`)
10. **Pronomen-Trainer** (`PRONOUNS`) – klitische, starke, Besitz-, Frage- & Demonstrativpronomen

---

## 3. Spaced Repetition (FSRS)

### 3.1 Algorithmus
- **FSRS (Free Spaced Repetition Scheduler, v4.5-Standardparameter)** als lokal in Kotlin implementierte, reine Domain-Logik (`FsrsScheduler : SrsScheduler`).
- Vollständig unit-testbar ohne Android-Abhängigkeiten (`FsrsSchedulerTest`).

### 3.2 Duale Granularität (Konzept + Item)
Das SRS-System ist generisch über `(itemType, itemId)` modelliert und unterstützt alle Ebenen gleichzeitig:
- **`CONCEPT`** (Grammatik-Konzept, z. B. `concept_aorist_stem_a`): Bei Fälligkeit zieht `BuildPracticeSessionUseCase` passende Übungen aus dem zugehörigen Aufgaben-Pool – trainiert wird die Regel, nicht auswendig gelernte Sätze.
- **`EXERCISE`** (Einzelaufgabe, z. B. `ex_clitic_001`): Fehlbeantwortete Aufgaben werden gezielt nachgeplant.
- **`VOCAB`** (Vokabeltrainer, aktiv seit `0.1.5`): Jede Vokabel wird nativ als eigenes FSRS-Item verwaltet (sowohl im 4er-Auswahl- als auch im Anki-Karteikarten-Modus).

### 3.3 Bewertungs-UX (Automatisch + „War unsicher“)
- **1. Versuch richtig, ohne Hinweis:** Automatisch **`GOOD`**. Im Feedback-Banner erscheint der optionale Button **„War unsicher“**, der die Bewertung nachträglich aus dem Vor-Zustand auf **`HARD`** herabstuft (kürzeres Intervall, kein harter Reset).
- **Richtig nach Hinweis:** Automatisch **`HARD`**.
- **Falsch beantwortet:** Automatisch **`AGAIN`**; Aufgabe wird zusätzlich am Ende der laufenden Session noch einmal vorgelegt (ohne doppelte FSRS-Strafe).

---

## 4. Audio-, Dialog- & Sprech-Konzept

- **Griechische Aussprache & 2-Stimmen-Dialoge (`GreekSpeechPlayer`):** Lokales **Android Text-to-Speech (`Locale("el", "GR")`)** für Beispielsätze, gelöste Übungssätze, Tabellenzellen (mit optionalem `speakText`-Override) und anklickbare **Hör-Chips (`audioChips`)**. Für **Mini-Dialoge** (Sprecher A / B) wählt `GreekSpeechPlayer` automatisch zwei installierte `el-GR`-Stimmen (bzw. unterscheidet bei nur 1 Offline-Stimme per dezenter Tonhöhen-Variation) und spielt Dialoge sequentiell ab. Konfigurierbares Sprechtempo (`0.75×`, `0.92×`, `1.05×`) und Test-Button (*„Καλημέρα!“*) in den Einstellungen.
- **Optionales Mikrofon-Nachsprechen (`GreekSpeechRecognizer` + `SpeechMatchEvaluator`):** Über das Mikrofon-Icon neben Beispielsätzen, Dialogzeilen, Schnell-Drills, Vokabeln und gelösten Übungen (`RECORD_AUDIO` Runtime-Permission) lässt sich Griechisch laut nachsprechen. Die Erkennung (`el-GR`) wird Tonos- und Zeichensetzungs-normalisiert Wort für Wort gegen den Zielsatz geprüft (> 50 % Treffer gelten als bestanden) und spielt denselben positiven/negativen Quittierungston (`SfxPlayer`) wie getippte Antworten ab.
- **Spätere Sprachaufnahmen vorbereitet:** Jedes Beispiel/Item im JSON besitzt ein optionales Feld `audioRef`, sodass gebündelte oder nachgeladene `.ogg`-Dateien künftig Vorrang vor TTS erhalten können.
- **UI-Feedback-Sounds (`SfxPlayer`):** Dezente, in den Einstellungen abschaltbare Rückmeldetöne bei richtiger/falscher Antwort.

---

## 5. Technische Architektur

### 5.1 Tech-Stack & Zielplattform
- **Sprache:** Kotlin 2.1.0, Coroutines & Flow
- **UI:** Jetpack Compose + Material 3 + `material3-window-size-class` (Responsive Layouts für Phone & Tablet)
- **Persistenz:** Room 2.6.1 (SQLite, KSP) für SRS-Zustand, Review-Logs, Lektionsfortschritt, Einstellungen und Onboarding-Status
- **Serialisierung:** `kotlinx.serialization` (JSON)
- **DI:** Expliziter, leichtgewichtiger `AppContainer` in [Greek4GeeksApp.kt](app/src/main/java/de/kleinski/greek4geeks/Greek4GeeksApp.kt) (keine Annotations-Magie, kurze Build-Zeiten)
- **Architektur:** Clean Architecture + UDF (Unidirectional Data Flow)
- **Min-SDK:** **API 26 (Android 8.0)** · **Compile/Target-SDK:** **API 35 (Android 15)**

### 5.2 Schichtenmodell & Pakete
```text
app/src/main/java/de/kleinski/greek4geeks/
├── Greek4GeeksApp.kt          # Application + AppContainer (DI)
├── MainActivity.kt            # Edge-to-Edge + WindowSizeClass + Theme-Host
├── domain/
│   ├── model/                 # GrammarModels, SrsModels, ContentSyncModels
│   ├── repository/            # ContentRepository, SrsRepository, ProgressRepository, SettingsRepository
│   ├── srs/                   # SrsScheduler + FsrsScheduler (FSRS v4.5)
│   └── usecase/               # BuildPracticeSessionUseCase, RecordExerciseOutcomeUseCase, QuickDrillGenerator, SpecialTrainerGenerator, SpeechMatchEvaluator, LearningStatsCalculator
├── data/
│   ├── dto/                   # kotlinx.serialization DTOs & Domain-Mapper
│   ├── local/
│   │   ├── assets/            # AssetContentDataSource (liest assets/content/)
│   │   ├── db/                # GreekDatabase, DAOs, Entities (Room v2)
│   │   └── settings/          # RoomSettingsRepository und Übernahme alter DataStore-Einstellungen
│   ├── remote/                # ContentSyncManager + SemVerComparator (GitHub OTA Sync)
│   └── repository/            # ContentRepositoryImpl, SrsRepositoryImpl, ProgressRepositoryImpl
├── core/
│   └── audio/                 # GreekSpeechPlayer (Multi-Voice TTS el-GR), GreekSpeechRecognizer (STT el-GR), SfxPlayer
└── ui/
    ├── Greek4GeeksRoot.kt     # Adaptive Navigation (BottomBar / NavigationRail) & Root-State
    ├── theme/                 # Ägäis Light/Dark + Material You (API 31+) + ExtendedColors
    ├── components/            # FormattedMarkdownText, ExampleSentenceCard, AudioChipsCard, DialogueCard, GrammarTableCard (+ DE-Overlay), SpeakPracticeDialog
    ├── drill/                 # QuickDrillScreen (Schnell-Drill & Praxis-Spezialtrainer)
    ├── home/                  # Start-Dashboard: OTA-Banner, fällige FSRS-Karten, Schnell-Drill, Schwerpunkte
    ├── learn/                 # Modul-Liste & Theorie-Ansicht (Substories, Kompakt/Vertiefung, Dialoge, Two-Pane auf Tablet)
    ├── practice/              # Fokus-Übungs-Runner (4 Formate, Feedback-Banner + Mic, Session-Auswertung)
    ├── praxis/                # PraxisScreen (10 Spezial-Trainer mit 10/15/20-Karten-Auswahl)
    ├── reference/             # Referenz-Tab (Tabellen, Alphabet, Glossar-Tab & Glossar-Dialog)
    ├── onboarding/            # 4-stufiger Einführungs-Wizard
    ├── settings/              # Einstellungen (Theme, Helligkeit, Vertiefung, Audio, GitHub-Sync)
    ├── stats/                 # Visuelles Lernprofil (5-Achsen-Radar, Top-3-Schwachstellen/Stärken, 14-Tage-Chart)
    └── vocab/                 # VocabScreen & VocabSessionScreen (FSRS-Vokabeltrainer: 4er-Auswahl & Anki-Karteikarte)
```

### 5.3 Room-Datenmodell (Schema v2)
- **`SrsCardEntity`** (`srs_cards`)
  - `cardKey: String` (PK, Format `"<ITEM_TYPE>:<itemId>"`), `itemType`, `itemId`, `moduleId?`, `state`, `stability`, `difficulty`, `elapsedDays`, `scheduledDays`, `reps`, `lapses`, `lastReviewAt?`, `dueAt`
- **`ReviewLogEntity`** (`review_logs`)
  - `id: Long` (autoGenerate PK), `cardKey`, `rating`, `wasAutoRated`, `markedUnsure`, `responseTimeMs`, `reviewedAt`
- **`ModuleProgressEntity`** (`module_progress`)
  - `moduleId: String` (PK), `theoryReadAt: Long?`, `lastOpenedAt: Long`
- **`AppSettingsEntity`** (`app_settings`)
  - Einzelner Datensatz mit Darstellung, Lernansicht, Audio- und Onboarding-Einstellungen.

### 5.4 Modulare Content-Assets & GitHub Over-the-Air Sync
```text
app/src/main/assets/content/
├── manifest.json                 # Einstiegspunkt, schemaVersion, contentVersion, Index
├── glossary.json                 # 12 Kernbegriffe in Alltagssprache
├── modules/                      # 8 Grammatik-Module (mod_*.json)
├── tables/                       # 9 Referenz-Tabellen inkl. Alphabet (tbl_*.json)
└── vocab/                        # 11 thematische Vokabel-Sets (550 Einträge, vocset_*.json)
```

**Over-the-Air Update-Mechanik ([ContentSyncManager.kt](app/src/main/java/de/kleinski/greek4geeks/data/remote/ContentSyncManager.kt)):**
- Quelle: `https://raw.githubusercontent.com/kleinski/greek4geeks/main/app/src/main/assets/content/` (`INTERNET`-Berechtigung im Manifest).
- **Priorität beim Lesen:** Das aktive lokale Cache-Verzeichnis wird nur verwendet, wenn `schemaVersion` kompatibel (`0.1.x`) und `cache.contentVersion > bundled.contentVersion` ist – ein neueres APK wird also niemals durch alten Cache überschrieben.
- **Atomarer Download:** Die App lädt Module, Tabellen und Vokabelsets in das inaktive Cache-Verzeichnis und validiert sie mit `kotlinx.serialization`. Ein atomarer Wechsel der Zeigerdatei aktiviert den geprüften Stand. Bis dahin bleibt der bisherige Cache lesbar. Die UI übernimmt den neuen Stand ohne App-Neustart.
- **Stabilitäts-Regel:** Alle IDs (`module.id`, `concept.id`, `table.id`, `exercise.id`) sind immutable, sprechende Kennungen, sodass der lokale Room-Lernfortschritt bei Content-Updates dauerhaft erhalten bleibt.

Die formalen JSON-Schemas (Draft 2020-12) und die Beitrags-Anleitung für KI-Agenten & Beitragende liegen im Projekt unter:
- [CONTENTCONTRIBUTION.md](CONTENTCONTRIBUTION.md) *(Vorlagen, Regeln, ID-Konventionen & OTA-Checkliste zum direkten Ergänzen neuer Inhalte)*
- [manifest.schema.json](schemas/manifest.schema.json)
- [module.schema.json](schemas/module.schema.json)
- [table.schema.json](schemas/table.schema.json)

### 5.5 Build, Signierung & Release-Automation
- **Dynamische Versionierung:** `app/build.gradle.kts` liest `versionName` und berechnet `versionCode` (`major*10000 + minor*100 + patch`) direkt aus [VERSION](VERSION).
- **Zwei APK-Varianten:**
  - **Release-APK (`greek4geeks-<ver>-android-release.apk`):** R8-optimiert (`isMinifyEnabled = true`, `isShrinkResources = true`, ~1,5 MB), signiert über `GREEK4GEEKS_KEYSTORE_*` oder Fallback auf Debug-Keystore.
  - **Debug-APK (`greek4geeks-<ver>-android-debug.apk`):** Optional, über `applicationIdSuffix = ".debug"` parallel zur Release-App installierbar.
- **Skripte unter `scripts/`:**
  - [release.sh](scripts/release.sh): Tests → Release- & Debug-APK bauen → Commit & Tag → Push → GitHub Release mit beiden APKs & SHA-256 veröffentlichen.
  - [push_content.sh](scripts/push_content.sh): Validiert neue/geänderte JSON-Inhalte per Unit-Test und pusht direkt auf `main` (sofort als OTA-Update in installierten Apps verfügbar).

---

## 6. Release-Stand & Roadmap

### Umgesetzt (`0.1.0` – `0.1.7`)
- Adaptives Material-3-UI (5 Tabs: *Start*, *Lernen*, *Vokabeln*, *Praxis*, *Referenz*; Phone + Tablet Two-Pane / `NavigationRail`), Dual-Theme **Ägäis** (Light/Dark) + **Material You** (Android 12+).
- Hybrid-Lernpfad mit **Kapitel-Substories** (`HorizontalPager`, antippbare Story-Balken, „Zurück/Weiter“ am Seitenende, 8 Module, 56 Übungen, 5 Mini-Dialoge mit 2 Stimmen), Kompakt/Vertiefung-Toggle, anklickbare Hör-Chips, 4-stufiger Einführungs-Wizard.
- **Vokabeltrainer (`Vokabeln`):** 11 thematische Sets (550 Alltagsvokabeln, OTA-erweiterbar), 4er-Auswahl & Anki-Karteikarten-Modus, natives Room-FSRS (`SrsItemType.VOCAB`), TTS & Mikrofon.
- **Praxis-Spezialtrainer (`Praxis`):** 10 gezielte Alltags- und Grammatik-Trainer (*Buchstaben & Aussprache* inkl. Hör-Runde, *Uhrzeiten*, *Zahlen 0–999*, *Gewichte & Entfernungen*, *Konjugation & Deklination*, *Artikel-Blitz*, *Wochentage/Monate/Datum*, *Preise & Einkaufen*, *Wegbeschreibung & Präpositionen*, *Pronomen-Trainer*) mit 10/15/20 Karten & Auto-Vorlesen.
- Referenz-Bereich mit 9 Tabellen (inkl. komplettem Griechisch-Alphabet), fixierter linker Spalte, DE-Inline-Toggle, DE-Overlay und 12-Begriffe-Glossar (`?`).
- Alle 4 Tap-Übungsformate + **dynamischer Schnell-Drill** + FSRS in Room (Konzept-, Item- & Vokabel-basiert, automatisch + „War unsicher“).
- **Visuelles Lernprofil & Statistik (`StatsScreen`):** 5-Achsen-Radar-Diagramm (Compose Canvas), Top-3-Schwachstellen mit direktem „Üben“-Button, Top-3-Stärken sowie 14-Tage-Rückblick aus `review_logs` & FSRS.
- Android TTS (`el-GR`) mit 2-Stimmen-Dialogen & Tempo-Auswahl + optionales **Mikrofon-Nachsprechen** (`SpeechRecognizer` `el-GR` mit Wort-für-Wort-Trefferanzeige) + optionale Feedback-Töne.
- GitHub Over-the-Air Content-Sync (atomarer Cache für Module, Tabellen & Vokabel-Sets, Start-Banner, manuelles Update in Einstellungen, Live-Reload).
- Export/Import des lokalen Lernstands als JSON-Backup über Android Storage Access Framework (`CreateDocument` / `OpenDocument`) für SRS-Karten, Lernverlauf, Modul-Fortschritt und App-Einstellungen inkl. Vorschau-Bestätigung und gemeinsamer Room-Transaktion für Lernstand und Einstellungen. Bestehende Einstellungen werden bei der ersten Nutzung aus DataStore übernommen.
- Automatisierte Release- & Content-Push-Pipeline (optimierte R8-Release-APK ~1,6 MB + optionale Debug-APK).

### Geplant für `0.2.0+`
- Freies griechisches Tippen (`FREE_TEXT`) inkl. konfigurierbarer Tonos-Strenge.
- Hardware-Tastatur-Shortcuts (`1–4`, `Enter`, Navigation per Tastatur) für Tablets.
- *Bewusst dauerhaft draußen:* Gamification (Streaks, XP, Herzen, Badges).

### Offene To-Dos
- [x] **Bugs:** Dringend Fixen: Falsche Zuordnung Sounds beim Alphabet, hier ist ab `ps`den Buchstaben etwas falsch zugeordnet.
- [ ] **Schriftgröße wählbar**: Die Schriftgröße soll in 5 Leveln wählbar sein  
- [ ] **Alphabet**: Auch die deutschen (lateinischen) Buchstaben sollen einmal klein und einmal groß geschrieben vorhanden sein anstatt des einen Kleinbuchstaben
- [ ] **Buchstabentabelle:** Dedizierte, übersichtliche Buchstabentabelle (griechisches Alphabet & Aussprache) noch prominenter/kompakter nutzbar machen -> Tabellarische Ansicht wählbar im Kopf der Seite, bei Klick auf die Buchstaben öffnet ein PopUp mit den Details und der Option, den Buchstaben und das Beispielwort zu hören
- [ ] **Phonetik & Genus bei griechischen Wörtern:** Griechische Wörter mit phonetischer Darstellung (Lautschrift/Aussprachehilfe) und expliziter Angabe des Geschlechts (Maskulinum / Femininum / Neutrum) anzeigen.
- [ ] **Deutsche Artikel (optional):** Prüfen/ergänzen, bei den deutschen Begriffen ebenfalls die Artikel (`der`/`die`/`das`) mit anzugeben.
- [ ] **OTA-Update-Details:** Wenn neue Inhalte verfügbar sind, konkret anzeigen, **welche** neuen/aktualisierten Inhalte (z. B. welche Vokabel-Sets, Module oder Tabellen) hinzugekommen sind.
- [ ] **Vokabel-Index (Nachschlagewerk):** Durchsuchbarer Gesamt-Index über alle Vokabeln zum direkten Nachschlagen (DE ↔ EL).
