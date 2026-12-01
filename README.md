# greek4geeks

Eine native Android-App (Kotlin, Jetpack Compose, Material 3), mit der ich meine theoretischen Kenntnisse der neugriechischen Grammatik systematisch vertiefe – und die gleichzeitig so aufgebaut ist, dass auch andere Lernende davon profitieren können.

## Motivation

Nach dem vollständigen Abschluss des Duolingo-Kurses für Neugriechisch konnte ich zwar viele Muster intuitiv anwenden, mir fehlte aber das systematische Verständnis dahinter: Warum ändert sich der Stamm nach `να` und `θα`? Was unterscheidet *έγραφα* von *έγραψα*? Wie funktionieren `-ομαι`-Verben im Passiv und Mediopassiv? Wann wandert der Tonos im Genitiv? Und in welcher Reihenfolge stehen kurze Pronomen wie *μου το έδωσε* vs. *δώσε μου το*?

Mit **greek4geeks** baue ich mir ein ruhiges, strukturiertes Grammatik- und Trainingswerkzeug – ohne Gamification-Lärm, dafür mit klaren Regeln, Alltagsbegriffen, sauberer Typografie und modernem Spaced Repetition.

## Einblicke

### Smartphone (Ägäis Light Mode)
*Start-Dashboard (FSRS & Schnell-Drill), Vokabeltrainer (11 Themen-Sets / 550 Vokabeln) sowie Fokus-Übung mit Regel-Feedback, TTS & Mikrofon*

![greek4geeks Smartphone – Ägäis Light Mode](docs/screenshots/smartphone_light_v016.jpg)

### Smartphone – Praxis, Karteikarten & Lernprofil
*Alle 10 Spezial-Trainer im Praxis-Tab, Anki-Karteikarten mit FSRS-Bewertung sowie 5-Achsen-Lernprofil & 14-Tage-Statistik*

![greek4geeks Smartphone – Praxis, Karteikarten & Statistik](docs/screenshots/smartphone_praxis_stats_v016.jpg)

### Tablet (Ägäis Dark Mode)
*Adaptives Two-Pane-Nachschlagewerk mit 5-Tab-NavigationRail & Endungs-Highlighting sowie zentrierter Satzbau-Fokusmodus*

![greek4geeks Tablet – Ägäis Dark Mode](docs/screenshots/tablet_dark_v016.jpg)

## Funktionsumfang (v0.1.7 · Content v0.1.17)

- **5 klare Hauptbereiche:** *Start*, *Lernen*, *Vokabeln*, *Praxis* und *Referenz* (unten als `NavigationBar` auf Smartphones, links als `NavigationRail` auf Tablets).
- **8 Grammatik-Module & 56 Übungen:**
  1. **Verb-Aspekt & Stammbildung** (Verlauf vs. Einmalig, Aorist-Stamm & `να`-Formen)
  2. **Verbklasse B & unregelmäßige Verben** (`μιλάω` / `μπορώ` und die Top-12 Vergangenheitsstämme wie `είδα`, `είπα`, `πήγα`, `έφαγα`)
  3. **Vergangenheit: Verlauf vs. Einmalig** (Imperfekt `έγραφα` vs. Aorist `έγραψα`)
  4. **Passiv & Mediopassiv** (`-ομαι`-Verben in Gegenwart & Vergangenheit auf `-θηκα` / `-τηκα`, Deponentien)
  5. **Deklination & Fälle** (Nominativ, Genitiv, Akkusativ, Vokativ inkl. Akzentverschiebung)
  6. **Weitere Substantive (`-ας`, `-ης`, `-μα`) & Adjektive** (`ο πατέρας`, `το πρόβλημα → του προβλήματος`, `καλός / καλή / καλό`)
  7. **Klitische Pronomen** (Reihenfolge Genitiv + Akkusativ vor dem Verb & nach dem Imperativ)
  8. **Verneinung (`δεν` vs. `μην`) & Satzbau** (`που`-Relativsätze, `αν`/`όταν`-Bedingungen)
- **Zwei Erklär-Ebenen (Deutsch):** Alltagsnahe Faustregeln als Standard, linguistische Vertiefung optional per Toggle einblendbar.
- **Hybrid-Lernpfad mit Kapitel-Substories & Einführungs-Wizard:** Empfohlene Reihenfolge ohne Sperren; Kapitel sind per `HorizontalPager` in kompakte Substories (Theorie-Abschnitte + Dialog) aufgeteilt – jederzeit per Swipe oder antippbaren Story-Balken navigierbar, mit „Zurück / Weiter“ am Seitenende. 4-stufiger Einstiegs-Wizard beim ersten Start.
- **Vier aktive Übungsformate (komplett per Tap bedienbar):**
  - Lückentext mit Auswahl (`CLOZE_MC`)
  - Satzbau / Wort-Chips (`SENTENCE_ORDER`)
  - Interaktiver Tabellen-Drill direkt auf den Referenz-Tabellen mit fixierter Personen-/Kasus-Spalte (`TABLE_DRILL`)
  - Kontrast-Entscheidung (`CONTRAST_CHOICE`)
- **Spaced Repetition (FSRS) & visuelles Lernprofil:** Lokaler FSRS-Scheduler in Room (SQLite) für Konzepte **und** Einzelaufgaben, mit automatischer Bewertung und optionalem „War unsicher“-Button. Ein eigenes **Statistik- & Lernprofil** (über das Balken-Icon oben) visualisiert Stärken & Schwächen über ein 5-Achsen-Radar-Diagramm, listet die Top-3-Schwachstellen mit direktem „Üben“-Button und zeigt die letzten 14 Tage.
- **Vokabeltrainer mit FSRS (`Vokabeln`-Tab):**
  - **550 Alltagsvokabeln in 11 thematischen Sets** (*Alltag & Café*, *Reisen, Wege & Orte*, *Einkaufen, Essen & Maße*, *Kernverben & Eigenschaften*, *PC & Computer*, *Tiere*, *Pflanzen*, *Wetter*, *Körperteile*, *Musik*, *Sport*) mit je 50 Einträgen, lokal im Room-FSRS (`VOCAB`) verwaltet und per GitHub-OTA erweiterbar.
  - **Zwei Modi pro Session wählbar:** **4er-Auswahl** (Griechisch ↔ Deutsch mit „War unsicher“) oder **Anki-Karteikarte** (umdrehen + *Nochmal / Schwer / Gut / Leicht*), jeweils mit `el-GR` TTS und Mikrofon-Nachsprechen.
- **10 Spezial-Trainer (`Praxis`-Tab):**
  - *Buchstaben & Aussprache* (alle 24 Buchstaben, 8 Buchstabenpaare & Hör-Runde per TTS), *Uhrzeiten*, *Zahlen (0–999)*, *Gewichte & Entfernungen*, *Konjugation & Deklination*, *Artikel-Blitz (`ο / η / το`)*, *Wochentage, Monate & Datum*, *Preise & Einkaufen*, *Wegbeschreibung & Präpositionen* sowie *Pronomen-Trainer* – wahlweise 10, 15 oder 20 Karten mit Auto-Vorlesen.
- **Referenz-Bereich, Alphabet & Glossar:**
  - **9 Referenz-Tabellen** inkl. kompletter **Griechisch-Alphabet- & Aussprache-Tabelle** (alle 24 Buchstaben + 8 wichtige Buchstabenpaare, einzeln und im Wort anklickbar).
  - Zuschaltbare deutsche Formen direkt in den Tabellen (**„Deutsch einblenden“**) sowie komplettes **„DE-Übersicht“**-Overlay.
  - Durchsuchbares **Begriffs-Glossar** (12 Kernbegriffe wie *Aorist*, *Imperfektiv*, *Augment* einfach erklärt, jederzeit über `?` erreichbar).
- **Dynamischer Schnell-Drill (10 Karten):** Unendlich variierte, gemischte Endungs- und Stamm-Drills direkt aus den Referenz-Tabellen (*Gemischt*, *Verben*, *Unregelmäßige*, *Fälle & Nomen*, *Pronomen*, *Schwachstellen*) mit Auto-Vorlesen.
- **Audio, 2-Stimmen-Dialoge & Mikrofon-Nachsprechen:** Lokale griechische Aussprache über Android TTS (`el-GR`), **5 Alltags-Dialoge** mit 2 unterscheidbaren Stimmen, anklickbare Hör-Chips für Konsonanten-Verschmelzungen sowie optionales **Mikrofon-Nachsprechen** (`SpeechRecognizer` `el-GR`) mit Wort-für-Wort-Trefferanzeige (> 50 % = bestanden) und positivem/negativem Quittierungston.
- **Over-the-Air Content-Updates von GitHub:** Die App prüft die `contentVersion` in `manifest.json` gegen GitHub (`main`), validiert die neuen JSON-Dateien und schaltet den Cache atomar um. Neue Kapitel und Tabellen stehen ohne APK-Neuinstallation bereit.
- **Lernstand-Backup (JSON Export/Import):** Über die Einstellungen lässt sich der gesamte lokale Lernstand (SRS-Karten, Lernverlauf, gelesene Module und App-Einstellungen) per Android Storage Access Framework als JSON-Datei exportieren und nach Vorschau-Bestätigung atomar wiederherstellen.
- **Adaptives Material-3-Design:** Smartphone- und Tablet-Layouts (Two-Pane / `NavigationRail`) sowie umschaltbares **Ägäis-Theme** (Light/Dark) und **Material You** (Dynamic Color ab Android 12).

## Download & Installation

Fertige Android-APKs (Android 8.0+ / API 26+) gibt es direkt unter **[GitHub Releases](https://github.com/kleinski/greek4geeks/releases/latest)**:

```bash
adb install -r greek4geeks-0.1.7-android-release.apk
```
*(Optional steht im Release auch eine parallel installierbare `*-android-debug.apk` bereit.)*

## Architektur & Dokumentation

- **Architektur:** Local-First, Clean Architecture / MVVM, Room (SQLite) für Lernstand und Einstellungen, `kotlinx.serialization`.
- **Modulare Lerninhalte:** JSON-Dateien unter `app/src/main/assets/content/` (`manifest.json`, `glossary.json`, `modules/`, `tables/`, `vocab/`), live aktualisierbar über GitHub.
- **Spezifikation:** [SPEC.md](SPEC.md)
- **Design-System:** [DESIGN.md](DESIGN.md)
- **Content-Beiträge (für KI-Agenten & Beitragende):** [CONTENTCONTRIBUTION.md](CONTENTCONTRIBUTION.md)
- **Changelog:** [CHANGELOG.md](CHANGELOG.md)
- **JSON-Schemas (Draft 2020-12):** [schemas/manifest.schema.json](schemas/manifest.schema.json), [schemas/module.schema.json](schemas/module.schema.json), [schemas/table.schema.json](schemas/table.schema.json)

## Voraussetzungen, Build & Release

- **JDK 17**
- **Android SDK** (Compile/Target SDK 35, Min SDK 26 / Android 8.0)

```bash
# Unit-Tests ausführen
./gradlew testDebugUnitTest

# Release- & Debug-APK bauen
./scripts/build_android.sh

# Neue Inhalte über das Content-Skript erfassen (für lokale KI-Agenten & oMLX/Ollama/LM Studio)
uv run scripts/add_content.py inspect
uv run scripts/add_content.py generate vocab "Gesundheit & Apotheke" --provider omlx

# Oder als lokalen stdio-MCP-Server starten (siehe CONTENTCONTRIBUTION.md)
uv run scripts/mcp_content_server.py

# Reine Content-Updates prüfen & auf GitHub main pushen (OTA-Update für installierte Apps)
./scripts/push_content.sh "content: neue Lektionen"

# Komplettes App-Release bauen, taggen, pushen & auf GitHub Releases veröffentlichen
./scripts/release.sh "chore: release v0.1.x"
```

## Versionierung & Roadmap

Ich starte die Versionierung bei **`0.1.0`** und halte Releases im Zweig `0.1.x`, solange keine Schnittstellen oder JSON-/Datenbank-Schemas inkompatibel geändert werden. App-Version (`VERSION`) und Inhalts-Version (`manifest.json → contentVersion`) sind bewusst voneinander entkoppelt.

Geplant für **`0.2.0+`**:
- Freies griechisches Tippen (`FREE_TEXT`) inkl. konfigurierbarer Tonos-Strenge
- Hardware-Tastatur-Shortcuts für Tablets

## Lizenz

Dieses Projekt steht unter der [MIT-Lizenz](LICENSE).
