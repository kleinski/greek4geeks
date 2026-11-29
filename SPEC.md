# greek4geeks – Spezifikation (v0.1.0)

## 1. Ziel & Leitbild

**greek4geeks** ist eine native Android-App (Kotlin, Jetpack Compose, Material 3) zum systematischen Vertiefen der neugriechischen Grammatik. Die App schließt die Lücke nach spielerischen Einstiegskursen (z. B. Duolingo), indem sie die zugrundeliegenden Regeln, Flexionssysteme und Kontraste transparent erklärt und aktiv trainiert.

Obwohl das Projekt aus eigenem Bedarf entsteht, ist es von Grund auf so konzipiert, dass es auch für andere Lernende nützlich und erweiterbar ist – inklusive architektonischer Vorbereitung für einen späteren Vokabel-Trainer sowie ausgelagerte Content-Updates über GitHub.

### Versionierungs-Konvention
- Startversion ist **`0.1.0`**.
- Solange keine öffentlichen Schnittstellen, JSON-Schemas (`schemaVersion`) oder Room-Datenbankverträge inkompatibel geändert werden, bleiben Releases im Zweig **`0.1.x`**.

---

## 2. Didaktisches Konzept

### 2.1 Sprache & Zwei-Ebenen-Theorie
- **App- und Erklärungssprache:** Vollständig **Deutsch** (mit gezielten Vergleichen zur deutschen Grammatik, z. B. Kasussystem oder Zeitformen).
- **Zwei Erklär-Ebenen (umschaltbar):**
  1. **Kompakt (Standard):** Pragmatische Faustregeln, klare Muster, wichtigste Ausnahmen, kurze Beispielsätze.
  2. **Vertiefung (optional einblendbar):** Linguistische Systematik (z. B. Verbklassen A / B1 / B2, Deklinationsklassen, Dreisilben-Betonungsgesetz, historische/morphologische Hintergründe). Umschaltbar pro Abschnitt oder als globale Voreinstellung.

### 2.2 Lernfluss (Hybrid)
- **Empfohlener Lernpfad** als strukturierte Orientierung (Kapitel → Theorie → Training).
- **Keine harten Sperren:** Alle Module, Tabellen und Übungen sind ab dem ersten Start frei zugänglich, damit gezielt vorhandene Lücken geschlossen werden können.
- Direkter Einstieg aus jeder Theorie-Sektion in passende Übungen („Jetzt trainieren“).

### 2.3 Grammatik-Schwerpunkte (Basisstock v0.1.0)
In `0.1.0` enthält die App je **1 vollständiges Pilot-Modul** pro Kernthema (insgesamt 4 Module), um alle Mechaniken, Tabellen und Aufgabentypen realistisch durchzutesten:

| Modul-ID | Schwerpunkt | Inhaltlicher Fokus (Pilot-Modul) |
| :--- | :--- | :--- |
| `mod_aspect_01` | **Verb-Aspekt & Stammbildung** | Imperfektiv vs. Perfektiv, Präsensstamm vs. Aoriststamm (Typ A), *να*-Konjunktiv (Dauer vs. Einzelhandlung) |
| `mod_passive_01` | **Passiv / Mediopassiv** | `-ομαι`-Verben im Präsens & Aorist-Passiv (`-θηκα` / `-τηκα`), typische Deponentien (*έρχομαι*, *κοιμάμαι*) |
| `mod_cases_01` | **Deklination & Fälle** | Nominativ, Genitiv, Akkusativ, Vokativ bei zentralen Substantiv-Klassen (Mask. `-ος`, Fem. `-α/-η`, Neutr. `-ο/-ι`) inkl. Akzentverschiebung |
| `mod_clitics_01` | **Klitische Pronomen** | Schwache Personalpronomen im Genitiv/Akkusativ, Wortstellung vor dem Verb (*μου το έδωσε*) vs. nach Imperativ/Partizip (*δώσε μου το*) |

### 2.4 Übungsformate (v0.1.0 – ohne griechische Tastatur)
Alle vier Formate sind in `0.1.0` vollständig implementiert und per Tap bedienbar (auch auf Tablets mit angeschlossener Hardware-Tastatur):

1. **`CLOZE_MC` (Lückentext mit Auswahl):** Satz mit 1–2 Lücken; Auswahl der korrekten Form (Verbform, Artikel, Endung, Pronomen) aus plausiblen Distraktoren.
2. **`SENTENCE_ORDER` (Satzbau / Wort-Chips):** Vorgegebene Wort-Chips in die korrekte Reihenfolge tippen (besonders effektiv für klitische Pronomen und Satzstellung).
3. **`TABLE_DRILL` (Tabellen-Drill):** Referenz-Tabelle (Konjugation/Deklination) mit 2–4 ausgeblendeten Zellen; fehlende Formen werden per Tap aus Auswahl-Chips eingesetzt. Nutzt direkt die zentralen Tabellen-JSONs als Single Source of Truth.
4. **`CONTRAST_CHOICE` (Kontrast-Entscheidung):** Kurzer Kontext/Satz auf Deutsch oder Griechisch → gezielte Entscheidung zwischen zwei/drei grammatikalischen Konzepten (z. B. *Imperfektiv vs. Perfektiv*, *Genitiv vs. Akkusativ*) mit unmittelbarer Regel-Begründung im Feedback.

*Architektonische Vorbereitung für später:* Das JSON-Schema reserviert bereits den Aufgabentyp `FREE_TEXT` (freies griechisches Tippen mit optionaler Tonos-Toleranz `tonosStrict: Boolean`), der in `0.1.0` noch nicht gerendert wird.

### 2.5 Nachschlage-Bereich (Referenz)
- Eigener Navigationsbereich neben dem Lernpfad.
- Schneller, lektionsunabhängiger Zugriff auf:
  - Alle **Konjugations- und Deklinationstabellen** (filterbar nach Kategorie & Suche).
  - **Regel-Übersichten** (Kompakt/Vertiefung) mit direktem Sprung in passende Drills.

---

## 3. Spaced Repetition (FSRS)

### 3.1 Algorithmus
- **FSRS (Free Spaced Repetition Scheduler, v4.5/v5-Standardparameter)** als lokal in Kotlin implementierte, reine Domain-Logik (`FsrsScheduler : SrsScheduler`).
- Vollständig unit-testbar ohne Android-Abhängigkeiten.

### 3.2 Duale Granularität (Konzept + Item)
Das SRS-System ist generisch über `(itemType, itemId)` modelliert und unterstützt beide Ebenen gleichzeitig:
- **`CONCEPT`** (Grammatik-Konzept, z. B. `concept_aorist_active`): Bei Fälligkeit zieht die Session-Engine passende, möglichst lange nicht gesehene Übungen aus dem zugehörigen Aufgaben-Pool – trainiert wird die Regel, nicht auswendig gelernte Sätze.
- **`EXERCISE`** (Einzelaufgabe, z. B. `ex_clitic_001`): Bei Fehlern oder explizitem Markieren kann eine konkrete Aufgabe gezielt nachgeplant werden.
- **`VOCAB`** (vorbereitet für spätere Versionen): Jede Vokabel wird nativ als eigenes FSRS-Item verwaltet, ohne das Room-Schema umbauen zu müssen.

### 3.3 Bewertungs-UX (Automatisch + „War unsicher“)
- **1. Versuch richtig, ohne Hinweis:** Automatisch als **`GOOD`** bewertet. Im Feedback-Banner erscheint ein dezenter optionaler Button **„War unsicher“** – ein Tap stuft die Bewertung auf **`HARD`** herab (kürzeres Intervall, kein harter Reset).
- **Richtig nach Hinweis:** Automatisch **`HARD`**.
- **Falsch beantwortet:** Automatisch **`AGAIN`**; Aufgabe wird zusätzlich am Ende der laufenden Session noch einmal vorgelegt (Lern-Wiederholung ohne doppelte FSRS-Strafe).

---

## 4. Audio-Konzept

- **Griechische Aussprache (Standard in `0.1.0`):** Lokales **Android Text-to-Speech (`Locale("el", "GR")`)** über einen gekapselten `SpeechPlayer` für Beispielsätze, Übungssätze und Tabellenzellen. Funktioniert offline und ohne Speicher-Overhead; fehlende griechische TTS-Stimme wird sauber abgefangen (Hinweis-Banner mit Link zu den Android-TTS-Einstellungen).
- **Spätere Sprachaufnahmen vorbereitet:** Jedes Beispiel/Item im JSON besitzt ein optionales Feld `audioRef` (relativer Pfad zu `.ogg`-Dateien). Ist eine Datei vorhanden, spielt der `AudioPlayer` diese ab; ansonsten greift automatisch der TTS-Fallback.
- **UI-Feedback-Sounds (optional, abschaltbar):** 2–3 dezente CC0-Soundeffekte (z. B. richtig / falsch / Session abgeschlossen) im `.ogg` (Opus)-Format, beschaffbar über das vorhandene Skript [fetch_freesound_cc0.py](file:///Users/kleinski/DEVEL/greek4geeks/utils/fetch_freesound_cc0.py).

---

## 5. Technische Architektur

### 5.1 Tech-Stack & Zielplattform
- **Sprache:** Kotlin (aktuelles stabiles Release, Coroutines & Flow)
- **UI:** Jetpack Compose + Material 3 + `material3-adaptive` (Responsive Layouts für Phone & Tablet)
- **Persistenz:** Room (SQLite) für SRS-Zustand, Review-Logs, Lektionsfortschritt & Einstellungen (DataStore Preferences für UI-Flags wie Theme/Vertiefung/Sound)
- **Serialisierung:** `kotlinx.serialization` (JSON)
- **DI:** Hilt (oder Koin – Entscheidung bei Projekt-Setup; Standard-Empfehlung: Hilt)
- **Architektur:** Clean Architecture + MVVM (UDF / Unidirectional Data Flow mit `StateFlow`)
- **Min-SDK:** **API 26 (Android 8.0)** (natives OGG/Opus, `java.time`, moderne Compose-Kompatibilität)
- **Target-SDK:** API 35 (Android 15)

### 5.2 Schichtenmodell & Pakete
```text
app/src/main/java/de/kleinski/greek4geeks/
├── domain/
│   ├── model/          # Reine Kotlin-Domänenmodelle (Module, Theory, Exercise, Table, SrsCard)
│   ├── repository/     # Interfaces: ContentRepository, SrsRepository, ProgressRepository
│   ├── srs/            # SrsScheduler-Interface + FsrsScheduler-Implementierung
│   └── usecase/        # BuildReviewSessionUseCase, SubmitAnswerUseCase, GetDueCountUseCase
├── data/
│   ├── local/
│   │   ├── db/         # Room Database, DAOs, Entities (SrsCardEntity, ReviewLogEntity, ModuleProgressEntity)
│   │   └── assets/     # AssetContentDataSource (liest & validiert modulare JSONs aus assets/content/)
│   ├── dto/            # kotlinx.serialization DTOs passend zu schemas/*.schema.json
│   └── repository/     # ContentRepositoryImpl (später erweiterbar um Remote/GitHub-Sync), SrsRepositoryImpl
├── core/
│   └── audio/          # GreekSpeechPlayer (audioRef -> Android TTS el-GR), SfxPlayer
└── ui/
    ├── theme/          # Material 3 Theme (Light/Dark, Typografie mit sauberer griechischer Polytonik/Monotonik-Lesbarkeit)
    ├── navigation/     # Adaptive Navigation (BottomBar auf Phone, NavigationRail/Two-Pane auf Tablet)
    ├── home/           # Dashboard: Fällige FSRS-Wiederholungen, nächster empfohlener Schritt
    ├── learn/          # Modul-Übersicht & Theorie-Ansicht (Kompakt/Vertiefung, Inline-Tabellen, TTS)
    ├── practice/       # Übungs-Runner für alle 4 Formate + Feedback-Sheet + Session-Auswertung
    └── reference/      # Nachschlage-Tab: Tabellen-Browser, Suche, Direkt-Drill
```

### 5.3 Room-Datenmodell (Kern-Entitäten)
- **`SrsCardEntity`**
  - `cardKey: String` (PK, Format `"<ITEM_TYPE>:<itemId>"`)
  - `itemType: SrsItemType` (`CONCEPT`, `EXERCISE`, `VOCAB`)
  - `itemId: String` (stabile ID aus JSON)
  - `moduleId: String?` (für modulbezogene Filterung)
  - `state: SrsState` (`NEW`, `LEARNING`, `REVIEW`, `RELEARNING`)
  - `stability: Double` (FSRS `S`)
  - `difficulty: Double` (FSRS `D`)
  - `elapsedDays: Double`
  - `scheduledDays: Double`
  - `reps: Int`
  - `lapses: Int`
  - `lastReviewAt: Long?`
  - `dueAt: Long`
- **`ReviewLogEntity`**
  - `id: Long` (autoGenerate PK), `cardKey: String`, `rating: SrsRating` (`AGAIN`, `HARD`, `GOOD`, `EASY`), `wasAutoRated: Boolean`, `markedUnsure: Boolean`, `responseTimeMs: Long`, `reviewedAt: Long`
- **`ModuleProgressEntity`**
  - `moduleId: String` (PK), `theoryReadAt: Long?`, `completedSectionsJson: String`, `lastOpenedAt: Long`

### 5.4 Modulare Content-Assets (`assets/content/`)
Vorbereitet für spätere 1:1-Auslagerung in ein separates GitHub-Content-Repository:

```text
app/src/main/assets/content/
├── manifest.json                 # Einstiegspunkt, Versionen, Modul- & Tabellen-Index
├── modules/
│   ├── mod_aspect_01.json
│   ├── mod_passive_01.json
│   ├── mod_cases_01.json
│   └── mod_clitics_01.json
├── tables/
│   ├── tbl_verb_active_a.json
│   ├── tbl_verb_passive_a.json
│   ├── tbl_noun_declensions.json
│   └── tbl_clitic_pronouns.json
└── vocab/                        # Reserviert für spätere Vokabel-Sets
```

**Stabilitäts-Regel:** Alle IDs (`module.id`, `concept.id`, `table.id`, `exercise.id`) sind **immutable, sprechende Kennungen** (z. B. `concept_aorist_active`, `ex_clitic_001`). Text-Korrekturen oder neue Module aus GitHub verändern bestehende IDs nicht, sodass der lokale Room-Lernfortschritt dauerhaft erhalten bleibt.

Die formalen JSON-Schemas (Draft 2020-12) liegen im Projekt unter:
- [manifest.schema.json](file:///Users/kleinski/DEVEL/greek4geeks/schemas/manifest.schema.json)
- [module.schema.json](file:///Users/kleinski/DEVEL/greek4geeks/schemas/module.schema.json)
- [table.schema.json](file:///Users/kleinski/DEVEL/greek4geeks/schemas/table.schema.json)

---

## 6. MVP-Abgrenzung (`0.1.0`)

### Enthalten in `0.1.0`
- Adaptives Material-3-UI für Smartphone (Portrait) & Tablet (Two-Pane / NavigationRail), Light- & Dark-Mode.
- Hybrid-Lernpfad (empfohlene Reihenfolge, nichts gesperrt).
- Theorie-Ansicht mit **Kompakt / Vertiefung**-Toggle, Beispielen, Inline-Tabellen und Android-TTS (`el-GR`).
- Dedizierter **Nachschlage-Bereich** (Tabellen & Regeln durchsuchen, direkt üben).
- Alle **4 Übungsformate** (`CLOZE_MC`, `SENTENCE_ORDER`, `TABLE_DRILL`, `CONTRAST_CHOICE`).
- **FSRS** in Room (Konzept- & Item-basiert, automatische Bewertung + „War unsicher“-Button).
- Austauschbares `ContentRepository` (liest in `0.1.0` lokale JSONs aus `assets/content/`).
- Basisstock: **4 vollständige Pilot-Module** (je 1 pro Grammatik-Schwerpunkt) inkl. Referenz-Tabellen.
- Optionale, abschaltbare UI-Feedback-Sounds (CC0 `.ogg`).

### Bewusst verschoben auf `0.2.0+`
- Freies griechisches Tippen (`FREE_TEXT`) inkl. konfigurierbarer Tonos-Strenge.
- Hardware-Tastatur-Shortcuts (`1–4`, `Enter`, Navigation per Tastatur).
- Vokabel-Trainer-UI & Vokabel-Datensätze (im Datenmodell & SRS bereits vorbereitet).
- GitHub-Remote-Sync (Manifest-Diff, Download & lokales Caching).
- Export/Import des Lernstands (JSON-Backup).
- Gamification (Streaks, XP, Badges).
