# greek4geeks – Basis-Design-System & Screen-Konzept (v0.1.5)

Dieses Dokument definiert das visuelle Fundament für `greek4geeks` (Jetpack Compose + Material 3). Es dient als Ausgangspunkt für das Basis-Design, das anschließend Screen für Screen verfeinert wird.

---

## 1. Design-Leitprinzipien

1. **Ruhige Typografie statt Gamification-Lärm:** Die App wirkt wie ein modernes, präzises digitales Grammatik-Atelier – viel Weißraum, klare Karten-Hierarchie, keine grellen Animationen, keine Streaks/Herzen.
2. **Sofortige Lesbarkeit des Griechischen:** Betonungszeichen (**Tonos**: `ά`, `έ`, `ή`, `ί`, `ό`, `ύ`, `ώ`) und Endungen müssen auf einen Blick erkennbar sein.
3. **Farbe trägt didaktische Bedeutung:** Akzentfarben sind nicht bloß Dekoration, sondern codieren Grammatik (z. B. Flexionsendungen, Imperfektiv vs. Perfektiv, Feedback-Zustände).
4. **Tablet-First-Respekt:** Auf großen Bildschirmen werden Inhalte niemals plump über 100 % Breite gestreckt, sondern sinnvoll in Two-Pane-Layouts oder zentrierte Lese-/Übungsspalten (`maxWidth = 640.dp`) gegliedert.

---

## 2. Farbsystem & Dual-Theme-Architektur

In den Einstellungen lässt sich das Theme jederzeit umschalten:
- **Theme-Quelle:** `Ägäis` *(Standard)* | `Material You (Dynamic Color)` *(ab Android 12 / API 31)*
- **Helligkeit:** `System` | `Hell` | `Dunkel`

### 2.1 Natives Theme: „Ägäis“ (Standard)

Inspiriert von griechischer Architektur und klassischem Buchdruck – warm, kontrastreich, ermüdungsfrei bei längeren Lesesessions.

| Rolle (Material 3) | Light Mode | Dark Mode | Einsatz |
| :--- | :--- | :--- | :--- |
| `primary` | `#165A7D` (Tiefes Ägäis-Blau) | `#82C8EA` (Helles Ägäis-Blau) | Primäre CTAs, aktive Tabs, Fokus |
| `onPrimary` | `#FFFFFF` | `#00344C` | Text/Icons auf Primary |
| `primaryContainer` | `#D1E9F6` | `#0C425E` | Ausgewählte Chips, Hero-Flächen |
| `secondary` | `#4D664A` (Gedämpftes Oliv) | `#B3CFAF` | Sekundäre Badges, Fortschritt |
| `tertiary` | `#B55835` (Warmes Terrakotta) | `#F0A082` | Grammatik-Akzente, Endungen |
| `background` | `#FAF8F4` (Warmes Kalkweiß) | `#0F161C` (Tiefes Schieferblau) | Haupt-Hintergrund (kein hartes `#FFF`/`#000`) |
| `surface` | `#FAF8F4` | `#0F161C` | Standard-Flächen |
| `surfaceContainer` | `#F1EDE5` | `#18222B` | Karten, Theorie-Boxen, Tabellen-Header |
| `surfaceContainerHigh` | `#E8E2D7` | `#222E39` | Eingabe-Slots, aktive Zellen |
| `outlineVariant` | `#D5CEC2` | `#2F3D4A` | Feine Tabellen- und Kartenlinien |

### 2.2 Material You (Dynamic Color)
- Auf Android 12+ (`Build.VERSION.SDK_INT >= 31`) kann optional `dynamicLightColorScheme(context)` / `dynamicDarkColorScheme(context)` aktiviert werden.
- Die **semantischen Didaktik-Farben** (siehe 2.3) bleiben über ein eigenes `LocalExtendedColors` unabhängig vom Wallpaper lesbar und konsistent.

### 2.3 Semantische Didaktik-Farben (`ExtendedColors`)

| Token | Light | Dark | Didaktische Bedeutung |
| :--- | :--- | :--- | :--- |
| `correct` | `#2E6F40` | `#7ED496` | Richtige Antwort, beherrschtes Konzept |
| `unsure` | `#A66A00` | `#F5BE5B` | „War unsicher“ (`HARD`), Hinweis genutzt |
| `wrong` | `#B3261E` | `#F28B82` | Falsche Antwort (`AGAIN`) |
| `endingHighlight` | `#B55835` | `#F0A082` | Hervorgehobene Flexionsendungen (`-ομαι`, `-θηκα`, `-ων`) |
| `aspectImperfective` | `#165A7D` | `#82C8EA` | Imperfektiv / Dauer / Wiederholung |
| `aspectPerfective` | `#B55835` | `#F0A082` | Perfektiv / Abgeschlossen / Einzelhandlung |

---

## 3. Typografie & Griechisch-Darstellung

- **Schriftfamilie:** `Noto Sans` (vollständige, optisch ausgewogene Unterstützung für Lateinisch + Griechisch inkl. klar sitzender Tonos-Akzente; gebündelt als Variable/Static Font in `res/font/`, damit das Schriftbild geräteunabhängig identisch bleibt).
- **Typografische Regeln:**
  - **Griechische Beispielsätze (`greekSentence`):** `19.sp`, `lineHeight = 28.sp`, `FontWeight.Medium` – bewusst etwas größer als deutscher Fließtext (`15.sp`), damit jeder Tonos mühelos erkennbar ist.
  - **Flexionsendungen in Tabellen:** Stamm in `onSurface` (`Normal`), Endung in `endingHighlight` (`SemiBold`).
  - **Wörtliche Glosse (`literalDe`):** `13.sp`, `FontStyle.Italic`, `onSurfaceVariant` – direkt unter dem griechischen Satz, getrennt von der natürlichen deutschen Übersetzung.
  - **Vertiefungs-Boxen (`deepDive`):** Etwas kompaktere, strukturierte Darstellung (`14.sp`) mit klarem vertikalem Akzentstreifen links, sodass sie sich visuell sofort von der Standard-Erklärung abhebt.

---

## 4. Navigation & Adaptive Layouts (Phone vs. Tablet)

Die Top-Level-Navigation gliedert sich in **5 schlanke Hauptbereiche** + **Statistik / Glossar (`?`) / Einstellungen** in der TopAppBar:

1. **Start** *(FSRS-Wiederholung, Schnell-Drill & Überblick)*
2. **Lernen** *(Hybrid-Lernpfad: Module, Substories & Theorie)*
3. **Vokabeln** *(FSRS-Vokabeltrainer: 4er-Auswahl & Anki-Karteikarte)*
4. **Praxis** *(10 Spezial-Trainer für Buchstaben, Alltag & Flexion)*
5. **Referenz** *(Tabellen, Alphabet & Glossar)*

### Breakpoints (Material 3 `WindowSizeClass`)
- **Compact (Phone, `< 600.dp`):**
  - `NavigationBar` unten (5 kompakte Einträge).
  - Einspaltige Listen, Vollbild-Detail-Screens.
- **Medium / Expanded (Tablet, `≥ 600.dp`):**
  - `NavigationRail` links.
  - **Lernen & Referenz:** Two-Pane (`ListDetailPaneScaffold`) – links Modul-/Tabellenliste (`320.dp`), rechts die aktive Theorie bzw. Referenz-Tabelle.
  - **Übungs-, Vokabel- & Praxis-Runner:** Fokus-Modus ohne NavigationRail, zentrierte Arbeitsfläche (`maxWidth = 640.dp`), damit Augenwege und Tap-Distanzen auf dem Tablet angenehm kurz bleiben.

---

## 5. Screen-für-Screen Blueprint (`0.1.5`)

### 5.1 Screen 1: Start (Dashboard)
- **Optionales GitHub-Update-Banner:** Erscheint dezent ganz oben, sobald auf GitHub eine neuere `contentVersion` verfügbar ist (Direkt-Button **„Laden“** ohne App-Neustart).
- **Hero-Card „Fällige Wiederholungen“:** Zeigt Anzahl fälliger FSRS-Items + geschätzte Dauer (z. B. *„8 Konzepte fällig · ca. 4 Min.“*) und einen klaren primären Button **„Wiederholung starten“**. Sind 0 fällig: ruhiger Leerzustand mit Button *„Freies Training starten“*.
- **Card „Schnell-Drill (10 Karten)“:** Horizontale Fokus-Chips (*Gemischt*, *Verben*, *Unregelmäßige*, *Fälle & Nomen*, *Pronomen*, *Schwachstellen*) für schnelle Endungs- und Stamm-Automatisierung.
- **Card „Empfohlener nächster Schritt“:** Verlinkt das nächste noch nicht gelesene Modul im Hybrid-Lernpfad.
- **Schwerpunkt-Übersicht (4 kompakte Zeilen):** Verb-Aspekt, Passiv/Mediopassiv, Deklination & Fälle, Klitische Pronomen – jeweils mit schlichtem Beherrschungsgrad (FSRS-Stabilität) und Direkt-Sprung.

### 5.2 Screen 2: Lernen (Modul-Liste & Theorie)
- **Modul-Liste:** Sortiert nach empfohlener Reihenfolge (dezenter Index `01`–`08`), aber **ohne Sperrsymbole**. Jede Karte zeigt Titel, Kategorie-Chip und Lesestatus.
- **Theorie-Ansicht:**
  - TopAppBar mit **Vertiefung-Toggle** (FilterChip `Vertiefung` – schaltet alle `deepDive`-Blöcke der Seite sanft ein/aus).
  - Sektionen mit kompaktem Regeltext, **Merksatz-Box** (`keyTakeaways`) und aufklappbaren **Stolperfallen** (`commonPitfalls`).
  - **Anklickbare Hör-Chips (`AudioChipsCard`):** Interaktive Laut-Pills (z. B. `π / β / φ + σ → ψ`) zum direkten Anhören von Konsonanten-Verschmelzungen und Stammwechseln.
  - **Beispiel-Karten:** Griechischer Satz (mit farbigem Highlight), **TTS-Play-Button** und **Mikrofon-Button** (Nachsprechen) rechts, wörtliche Glosse, deutsche Übersetzung.
  - **Mini-Dialoge (`DialogueCard`):** 2-Stimmen-Sprechblasen (Sprecher A links in Ägäis-Tönung, Sprecher B rechts in warmem Surface), Button **„Dialog abspielen“**, **„Deutsch“**-Toggle sowie Play- & Mic-Button pro Zeile.
  - **Eingebettete Tabellen:** Mit fixierter linker Spalte, Endungs-Highlighting, **„Deutsch einblenden“**-Toggle und **„DE-Übersicht“**-Overlay.
  - **Substory-Navigation:** Antippbare Story-Balken oben (`Abschnitt 1/N`), horizontaler Swipe jederzeit aktiv, und **„Zurück“ / „Weiter“** (auf der letzten Seite **„Trainieren“**) am Ende jeder Seite für maximalen Leseraum.

### 5.3 Screen 3: Übungs-Runner (Fokus-Modus)
- **Kopfzeile:** Schließen-Icon (`X`), schlanke Fortschrittsleiste, optionales Glühbirnen-Icon für **Hinweis** (mit dezenter Info, falls verfügbar).
- **Aufgabenbereich (je nach Typ):**
  - **`CLOZE_MC`:** Griechischer Satz mit hervorgehobener Lücke (`[ ___ ]`), deutsche Übersetzung darunter, 2×2-Raster (oder 1-spaltige Liste bei langen Optionen) mit großen, gut treffbaren Choice-Cards.
  - **`SENTENCE_ORDER`:** Ziel-Zeile (Antwort-Slots, per Tap wieder entfernbar) + Chip-Pool darunter (FlowRow). Ideal für klitische Pronomen.
  - **`TABLE_DRILL`:** Kompakte Grammatik-Tabelle mit 2–4 aktiv markierten Lücken-Zellen; ausgewählte Zelle ist blau umrandet, Tap auf einen Auswahl-Chip darunter füllt sie aus.
  - **`CONTRAST_CHOICE`:** Kontext-Karte (z. B. Situation + Satz), darunter 2–3 große Kontrast-Buttons (z. B. *Imperfektiv* in Ägäis-Blau vs. *Perfektiv* in Terrakotta).
- **Feedback-Banner (erscheint nach Prüfung am unteren Rand):**
  - Farbiger Status-Header (*Richtig* / *Nicht ganz*) + TTS-Button zum Anhören der korrekten Lösung.
  - Kompakte **Regel-Erklärung** (`explanationDe`) + optionaler Vertiefungs-Hinweis.
  - Bei richtiger Antwort ohne Hinweis: dezenter Outlined-Button **„War unsicher“** (stuft FSRS-Bewertung von `GOOD` auf `HARD` herunter, visuell sofort bestätigt).
  - Primärer Button **„Weiter“**.
- **Session-Abschluss:** Ruhige Zusammenfassung (gelöste Aufgaben, betroffene Konzepte, nächster FSRS-Wiederholungszeitraum).

### 5.4 Screen 4: Vokabeln & Praxis
- **Vokabeln (`VocabScreen` & `VocabSessionScreen`):**
  - Hero-Card mit FSRS-Fälligkeitszähler, direktem Start-Button und Modus-Umschalter (**4er-Auswahl** | **Karteikarte (Anki)**).
  - 4 thematische Set-Karten (je 25 Wörter) mit Fortschrittsanzeige.
  - Fokus-Session unterstützt im 4er-Modus Griechisch↔Deutsch + „War unsicher“ und im Anki-Modus Flip-Karte + 4 FSRS-Bewertungs-Buttons (*Nochmal / Schwer / Gut / Leicht*), jeweils mit TTS & Mikrofon.
- **Praxis (`PraxisScreen`):**
  - Wahl der Session-Länge (`10 / 15 / 20 Karten`) oben.
  - Ruhige Liste aller 10 Spezial-Trainer (*Buchstaben & Aussprache* inkl. Hör-Runde, *Uhrzeiten*, *Zahlen 0–999*, *Gewichte & Entfernungen*, *Konjugation & Deklination*, *Artikel-Blitz*, *Wochentage/Monate/Datum*, *Preise & Einkaufen*, *Wegbeschreibung & Präpositionen*, *Pronomen-Trainer*) – starten direkt in den zentrierten Drill-Runner.

### 5.5 Screen 5: Referenz (Tabellen, Alphabet & Glossar)
- **Suchleiste** oben + horizontale **Kategorie-Filter-Chips** (*Alle*, *Glossar*, *Alphabet & Laute*, *Verben*, *Nomen*, *Pronomen*).
- **Begriffs-Glossar:** Zusätzlich jederzeit aus jedem Screen über das **`?`-Icon** in der TopAppBar erreichbar.
- **Tabellen-Detailansicht:** Fixierte linke Zeilen-Spalte, farbig hervorgehobene Endungen, **„Deutsch einblenden“**-Toggle + **„DE-Übersicht“**-Overlay, Tap auf jede Zelle = Vorlesen (TTS) + Fußnoten-Hinweis, Button **„Tabelle jetzt drillen“** (bei Grammatik-Tabellen).

### 5.5 Statistik, Einstellungen & Einführungs-Wizard
- **Lernprofil & Statistik (`StatsScreen`):** Erreichbar über das Balken-Icon in der TopAppBar sowie über *„Statistik →“* auf *Start*. Zeigt 3 Kennzahlen (*Antworten*, *Trefferquote*, *Konzepte*), ein 5-Achsen-Radar-Diagramm (Compose Canvas), *Fokus-Bereiche (Top-3-Schwachstellen)* mit direktem **„Üben“**-Button, *Deine Stärken* sowie eine 14-Tage-Balkengrafik (*Sicher / Unsicher / Fehler*).
- **Einstellungen:** Theme (`Ägäis` / `Material You`), Helligkeit (`System` / `Hell` / `Dunkel`), Standard-Ebene (`Kompakt` / `Vertiefung`), Audio (TTS-Geschwindigkeit, Test-Button, Feedback-Töne), **Lerninhalte (GitHub-Update)** mit aktuellem Stand (*App-Paket* vs. *Online-Update*) & **„Nach neuen Inhalten suchen“**, **„Einführung erneut anzeigen“**, Versions-Info (`0.1.4`).
- **Einführungs-Wizard (`OnboardingWizardDialog`):** 4-stufiger Einstiegs-Dialog beim Erststart mit Fortschrittspunkten, *Überspringen*, *Zurück* und *Weiter / Los geht’s*.
