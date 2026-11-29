# greek4geeks

Eine native Android-App (Kotlin, Jetpack Compose, Material 3), mit der ich meine theoretischen Kenntnisse der neugriechischen Grammatik systematisch vertiefe – und die gleichzeitig so aufgebaut ist, dass auch andere Lernende davon profitieren können.

## Motivation

Nach dem vollständigen Abschluss des Duolingo-Kurses für Neugriechisch konnte ich zwar viele Muster intuitiv anwenden, mir fehlte aber das systematische Verständnis dahinter: Warum ändert sich der Stamm nach `να` und `θα`? Wie funktionieren `-ομαι`-Verben im Passiv und Mediopassiv? Wann wandert der Tonos im Genitiv? Und in welcher Reihenfolge stehen klitische Pronomen wie *μου το έδωσε* vs. *δώσε μου το*?

Mit **greek4geeks** baue ich mir ein ruhiges, strukturiertes Grammatik- und Trainingswerkzeug – ohne Gamification-Lärm, dafür mit klaren Regeln, sauberer Typografie und modernem Spaced Repetition.

## Funktionsumfang (v0.1.0)

- **Vier Grammatik-Schwerpunkte (Pilot-Module):**
  1. **Verb-Aspekt & Stammbildung** (Imperfektiv vs. Perfektiv, Aorist-Stamm, `να`-Konjunktiv)
  2. **Passiv & Mediopassiv** (`-ομαι`-Verben im Präsens & Aorist auf `-θηκα` / `-τηκα`, Deponentien)
  3. **Deklination & Fälle** (Nominativ, Genitiv, Akkusativ, Vokativ inkl. Akzentverschiebung)
  4. **Klitische Pronomen** (Reihenfolge Genitiv + Akkusativ vor dem Verb & nach dem Imperativ)
- **Zwei Erklär-Ebenen (Deutsch):** Kompakt-pragmatische Faustregeln als Standard, linguistische Vertiefung optional per Toggle einblendbar.
- **Hybrid-Lernpfad:** Empfohlene Reihenfolge als Orientierung, aber keine gesperrten Kapitel.
- **Vier aktive Übungsformate (komplett per Tap bedienbar):**
  - Lückentext mit Auswahl (`CLOZE_MC`)
  - Satzbau / Wort-Chips (`SENTENCE_ORDER`)
  - Tabellen-Drill direkt auf den Referenz-Tabellen (`TABLE_DRILL`)
  - Kontrast-Entscheidung (`CONTRAST_CHOICE`)
- **Spaced Repetition (FSRS):** Lokaler FSRS-Scheduler in Room (SQLite) für Konzepte **und** Einzelaufgaben, mit automatischer Bewertung und optionalem „War unsicher“-Button.
- **Nachschlage-Bereich:** Durchsuchbare Konjugations- und Deklinationstabellen mit hervorgehobenen Endungen und direktem Drill-Einstieg.
- **Audio:** Lokale griechische Aussprache über Android Text-to-Speech (`el-GR`) mit vorbereitetem `audioRef`-Override für spätere Sprachaufnahmen.
- **Adaptives Material-3-Design:** Smartphone- und Tablet-Layouts (Two-Pane / NavigationRail) sowie umschaltbares **Ägäis-Theme** (Light/Dark) und **Material You** (Dynamic Color ab Android 12).

## Architektur & Dokumentation

- **Architektur:** Local-First, Clean Architecture / MVVM, Room (SQLite), DataStore, `kotlinx.serialization`.
- **Modulare Lerninhalte:** JSON-Dateien unter `app/src/main/assets/content/` (`manifest.json`, `modules/`, `tables/`), vorbereitet für spätere Auslagerung in ein separates Content-Repository.
- **Spezifikation:** [SPEC.md](SPEC.md)
- **Design-System:** [DESIGN.md](DESIGN.md)
- **JSON-Schemas (Draft 2020-12):** [schemas/manifest.schema.json](schemas/manifest.schema.json), [schemas/module.schema.json](schemas/module.schema.json), [schemas/table.schema.json](schemas/table.schema.json)

## Voraussetzungen & Build

- **JDK 17**
- **Android SDK** (Compile/Target SDK 35, Min SDK 26 / Android 8.0)

```bash
# Debug-APK bauen
./gradlew assembleDebug

# Unit-Tests ausführen
./gradlew testDebugUnitTest
```

## Versionierung & Roadmap

Ich starte die Versionierung bei **`0.1.0`** und halte Releases im Zweig `0.1.x`, solange keine Schnittstellen oder JSON-/Datenbank-Schemas inkompatibel geändert werden.

Geplant für **`0.2.0+`**:
- Freies griechisches Tippen (`FREE_TEXT`) inkl. konfigurierbarer Tonos-Strenge
- Hardware-Tastatur-Shortcuts für Tablets
- Vokabel-Trainer (im FSRS- und Content-Modell bereits vorbereitet)
- Remote-Content-Updates über GitHub
- Export/Import des lokalen Lernstands

## Lizenz

Dieses Projekt steht unter der [MIT-Lizenz](LICENSE).
