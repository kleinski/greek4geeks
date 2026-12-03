# Changelog

All notable changes to **greek4geeks** are documented in this file.
Versioning starts at `0.1.0` and stays in `0.1.x` as long as no public interfaces or JSON content schemas break.

## [0.1.8] - 2026-12-03 — Set-übergreifende Vokabeln (`sharedEntryIds`), neue Inhalte & strikter MCP-Server

### Neu: Set-übergreifende Vokabel-Verknüpfung (`sharedEntryIds`)
- **Geteilte Einträge ohne doppelten FSRS-Fortschritt:** `VocabSetDto` unterstützt jetzt optional `sharedEntryIds`, sodass kanonische Vokabeln in mehreren Themen-Sets erscheinen können, dabei aber eine einzige `id` und denselben FSRS-Lernstand teilen.
- **Globale Deduplizierung:** `VocabScreen` (`allEntries` für Gesamtstatistik, fällige Karten und Multiple-Choice-Distraktoren) sowie `SpecialTrainerGenerator` (Artikel-Blitz) deduplizieren über `.distinctBy { it.id }`.
- **Erweiterte Integritätstests:** `ContentDeserializationTest` prüft jetzt zusätzlich gültige, eindeutige und nicht-selbstreferenzierende `sharedEntryIds` sowie fehlende Doppel-Artikel-Präfixe in `el`.

### Erweiterte Lerninhalte (`contentVersion: 0.1.24`, 568 Vokabeln in 12 Sets)
- **Neues Themen-Set *Haus & Wohnen* (`vocset_haus_wohnen`, 10 Vokabeln):** `ντουλάπα`, `λάμπα`, `καθρέφτης`, `χαλί`, `ράφι`, `καναπές`, `κουρτίνα`, `βεράντα`, `τοίχος`, `δάπεδο`.
- **Erweitertes Set *Alltag & Café* (`vocset_everyday`, +8 Vokabeln auf 58):** `σερβιτόρος`, `παραγγελία`, `ταμείο`, `φτιάχνω`, `γεύομαι`, `χορταίνω`, `πρωινός`, `γευστικός`.

### Content-Pipeline & lokaler MCP-Server (`scripts/`)
- **Lokales Kaikki.org-Neugriechisch-Wörterbuch (`scripts/greek_lexicon.py`):** Offline-SQLite-Validierung für Schreibweise, Tonos, Artikel/Genus und automatische Ergänzung von `article` und `extraForm`.
- **Strikte MCP-Schemas & neue Tools:** Typisierte Pydantic-Eingaben (`extra="forbid"`), serverseitige ID-Vergabe, Batch-Limit (`maxItems: 10`), Mindestlänge von 3 Wörtern für Beispielsätze, Entfernung von Bypass-Flags sowie `get_vocab_set`, `lookup_greek_word` und `link_vocab_entries`.

---

## [0.1.7] - 2026-11-30 — Bugfix: Alphabet-Aussprache (TTS)

### Bugfixes (`contentVersion: 0.1.17`)
- **Psi (`Ψ ψ`) korrekt vorlesen:** TTS-Aussprache von `"ψι"` auf `"πσι"` korrigiert (sowohl in der Alphabet-Tabelle als auch im Praxis-Buchstabentrainer), sodass Android `el-GR` TTS klar *„psi“* statt *„pi“* spricht.
- **Buchstabenpaare (`αι` bis `τσ/τζ`):** Ein Tipp auf die Zeichen-Spalte in der Alphabet-Referenz liest jetzt die griechische Buchstabenkombination samt Ziellaut statt der Beispielwörter vor (die Beispielwörter bleiben in der rechten Spalte).
- **Praxis-Buchstabentrainer:** `Ι ι` auf `"γιώτα"` und `γκ / γγ` einheitlich auf `"γκρι"` angeglichen.

---

## [0.1.6] - 2026-11-30 — Lernstand-Backup (Export/Import) & 550 Vokabeln

### Neu: Lernstand sichern (JSON-Backup)
- **Export & Import über Android Storage Access Framework:** Vollständiges JSON-Backup für SRS-Karten, Lernverlauf (`review_logs`), gelesene Module und App-Einstellungen direkt in den *Einstellungen* – ohne zusätzliche Speicher-Berechtigungen.
- **Sichere Wiederherstellung:** Strikte JSON-/Enum-Validierung, Vorschau-Bestätigungsdialog vor dem Überschreiben und atomare Room-Transaktion.

### Erweiterte Lerninhalte (`contentVersion: 0.1.16`)
- **550 Vokabeln in 11 Themen-Sets:** Alle bestehenden und neuen Vokabel-Sets (*Alltag & Café*, *Reisen*, *Einkaufen*, *Kernverben*, *PC & Computer*, *Tiere*, *Pflanzen*, *Wetter*, *Körperteile*, *Musik*, *Sport*) auf jeweils 50 Einträge mit Artikeln, Formen und Beispielsätzen erweitert.

---

## [0.1.5] - 2026-11-29 — Vokabeltrainer (FSRS) & Praxis (10 Spezial-Trainer)

### Neu: Vokabeltrainer (`Vokabeln`-Tab)
- **Zwei Lernmodi pro Session wählbar:**
  - **4er-Auswahl:** Griechisch ↔ Deutsch im Wechsel mit plausiblen Distraktoren, automatischer FSRS-Bewertung und **„War unsicher“**-Option.
  - **Anki-Karteikarte:** Vorderseite zeigen → umdrehen → selbst bewerten (**Nochmal / Schwer / Gut / Leicht**).
- **100 Alltagsvokabeln in 4 thematischen Sets (`contentVersion: 0.1.5`):** *Alltag & Basis*, *Reisen & Weg*, *Einkaufen & Zahlen*, *Kernverben* – vollständig lokal im Room-FSRS (`SrsItemType.VOCAB`) verwaltet und per GitHub-OTA erweiterbar.
- **Audio & Nachsprechen:** Jede Vokabel und jeder Beispielsatz lässt sich per `el-GR` TTS anhören und per Mikrofon nachsprechen.

### Neu: `Praxis`-Tab mit 10 Spezial-Trainern
- **Buchstaben & Aussprache:** Alle 24 Buchstaben (`Α α` – `Ω ω`), die 8 wichtigsten Buchstabenpaare (`αι`, `ει/οι`, `ου`, `αυ/ευ`, `μπ`, `ντ`, `γκ/γγ`, `τσ/τζ`) sowie eine integrierte **Hör-Runde per TTS**.
- **Uhrzeiten:** Volle Stunden, halb (`και μισή`), Viertel nach/vor (`και τέταρτο` / `παρά τέταρτο`) und Minutenangaben.
- **Zahlen (0–999):** Kardinalzahlen inklusive Genus-Angleichung (`ένας/μία/ένα`, `τρεις/τρία`, `τέσσερις/τέσσερα`, Hunderter).
- **Gewichte & Entfernungen:** Kilo, Gramm, Liter, Meter, Kilometer, halbes Kilo (`μισό κιλό`) & Alltags-Bestellungen.
- **Konjugation & Deklination:** Gezielte Endungs- und Stamm-Drills direkt aus allen Verb- und Nomen-Tabellen.
- **Artikel-Blitz (`ο / η / το`):** Schnelle Genus- & Fall-Sicherheit für Nomen.
- **Wochentage, Monate & Datum:** Tage, Monate, Jahreszeiten und Datumsangaben.
- **Preise & Einkaufen:** `Πόσο κάνει;` / `Πόσο κάνουν;`, Euro & Cent, Bezahlen im Alltag.
- **Wegbeschreibung & Präpositionen:** `δεξιά / αριστερά / ευθεία`, `απέναντι`, `δίπλα`, `σε + Artikel` (`στο/στη/στον`).
- **Pronomen-Trainer:** Klitische Pronomen (`μου/σου/του` + `τον/την/το`), starke Pronomen, Besitz-, Frage- und Demonstrativpronomen (`αυτός / εκείνος`).
- **Session-Länge frei wählbar:** 10, 15 oder 20 Karten + umschaltbares Auto-Vorlesen.

### Verbessertes Mikrofon-Nachsprechen & Navigation
- **Quittierungston bei allen Aufsprachen:** Nachsprechen spielt jetzt denselben positiven bzw. negativen Rückmeldeton (`SfxPlayer`) wie getippte Antworten ab (respektiert die Audio-Einstellung).
- **Fairere Auswertung (> 50 %):** Eine Aufsprache gilt als bestanden, sobald mehr als 50 % der Wörter korrekt erkannt wurden.
- **5 schlanke Haupt-Tabs:** *Start*, *Lernen*, *Vokabeln*, *Praxis* und *Referenz* (unten als `NavigationBar` auf Phones, links als `NavigationRail` auf Tablets).

---

## [0.1.4] - 2026-11-29 — Kapitel-Substories & visuelles Lernprofil (Statistik)

### Neu: Visuelles Lernprofil & Stärken-Schwächen-Statistik
- **5-Achsen-Radar-Diagramm (Compose Canvas):** Zeigt auf einen Blick dein aktuelles Profil über *Aspekt*, *Passiv*, *Fälle*, *Pronomen* und *Satzbau* (kombiniert aus Trefferquote und FSRS-Abrufwahrscheinlichkeit).
- **Top-3-Schwachstellen & Top-3-Stärken:** Konkrete Grammatik-Konzepte mit Fehlern / „War unsicher“-Anteil – inklusive direktem **„Üben“**-Button zum sofortigen Training der jeweiligen Schwachstelle.
- **14-Tage-Rückblick & Kennzahlen:** Ruhige gestapelte Balkengrafik (*Sicher / Unsicher / Fehler*) + Antworten, Trefferquote und geübte Konzepte. Erreichbar über das neue **Statistik-Icon** in der TopAppBar sowie direkt aus der Schwerpunkt-Karte auf *Start*.

### Verbesserter Lesefluss & UI-Fixes
- **Substories statt langem Scrollen:** Jedes Grammatik-Kapitel wird automatisch in kompakte Seiten aufgeteilt (pro Theorie-Abschnitt eine Seite + Mini-Dialog als eigene Abschluss-Seite).
- **Swipe & Navigation am Seitenende:** Blättern per horizontalem Swipe (`HorizontalPager`) jederzeit möglich, antippbare Story-Balken oben (`Abschnitt 1/N`) sowie **„Zurück“ / „Weiter“** (auf der letzten Seite **„Trainieren“**) sauber am Ende jeder Seite.
- **Satzbau-Box & Dark-Mode-Kontrast:** Die Antwort-Box bei `SENTENCE_ORDER` wächst jetzt dynamisch mit (`heightIn(min = 96.dp)`), sodass mehrzeilige Sätze nicht mehr abgeschnitten werden; das `X`-Icon im Fokus-Modus hat im Dark Mode klaren Kontrast.

---

## [0.1.3] - 2026-11-29 — Schnell-Drill, 2-Stimmen-Dialoge & Mikrofon-Nachsprechen

### Neu: Aktive Repetition & Sprech-Training
- **Dynamischer Schnell-Drill-Modus (10 Karten):** Generiert unendlich variierte, gemischte Endungs- und Stamm-Drills direkt aus allen Grammatik-Tabellen (*Gemischt*, *Verben*, *Unregelmäßige*, *Fälle & Nomen*, *Pronomen* sowie *Schwachstellen* auf FSRS-Basis) – inklusive umschaltbarem **Auto-Vorlesen**.
- **Mini-Dialoge mit 2 Stimmen:** 5 alltagsnahe 4-Zeilen-Dialoge (u. a. *Im Café*, *Nach dem Wochenende*, *Morgenroutine*, *Buch ausleihen*, *Wochenendpläne*) direkt in den Modulen. `GreekSpeechPlayer` spielt komplette Dialoge sequentiell mit zwei unterscheidbaren griechischen Stimmen/Tonlagen ab.
- **Mikrofon-Nachsprechen (`el-GR` Speech-to-Text):** Optionaler Mikrofon-Button an Beispielsätzen, Dialogzeilen, Schnell-Drills und gelösten Übungen. Erkennt dein gesprochenes Griechisch und zeigt direkt Wort für Wort an, was korrekt erkannt wurde.

---

## [0.1.2] - 2026-11-29 — Optimierte Release-APK & parallele Debug-APK

### Build & Verteilung
- **Optimierte Release-APK (`isMinifyEnabled` + `isShrinkResources`):** Kleinere, schnellere Release-APK (`greek4geeks-0.1.2-android-release.apk`) als Standard-Download.
- **Optionale Debug-APK parallel installierbar:** Debug-Builds nutzen `applicationIdSuffix = ".debug"`, sodass Debug- und Release-Version problemlos nebeneinander auf demselben Gerät installiert werden können.
- **Automatische Versionierung in Gradle:** `versionName` und `versionCode` werden direkt aus `VERSION` gelesen.
- **README aktualisiert** auf den aktuellen Funktionsumfang (8 Module, 9 Tabellen, Glossar, Alphabet, GitHub OTA Content-Sync).

---

## [0.1.1] - 2026-11-29 — GitHub Content-Sync & Content-Ausbau (8 Module, 56 Übungen)

### Neu: Over-the-Air Content-Updates von GitHub
- **Lerninhalte ohne APK-Neuinstallation aktualisieren:** Die App prüft im Hintergrund (und manuell unter *Einstellungen → Lerninhalte*) das `manifest.json` direkt auf GitHub (`raw.githubusercontent.com/kleinski/greek4geeks/main/...`).
- **Atomarer lokaler Cache & Schema-Schutz:** Neue Inhalte werden erst vollständig heruntergeladen und per JSON-Parser validiert, bevor sie in `filesDir/content_cache` aktiviert werden. Inkompatible Schema-Versionen (`!= 0.1.x`) werden sicher abgefangen.
- **Start-Banner & Live-Reload:** Bei neuer `contentVersion` erscheint ein dezentes Update-Banner auf dem Startbildschirm – ein Tap lädt neue Module & Tabellen live ohne App-Neustart.

### Neue Lerninhalte (`contentVersion: 0.1.2`)
- **4 neue Grammatik-Module:**
  - *Verbklasse B & unregelmäßige Verben* (`μιλάω` / `μπορώ` + Top-12 unregelmäßige Vergangenheitsstämme wie `είδα`, `είπα`, `πήγα`, `έφαγα`)
  - *Vergangenheit: Verlauf vs. Einmalig* (Imperfekt `έγραφα` vs. Aorist `έγραψα`)
  - *Weitere Substantive (`-ας`, `-ης`, `-μα`) & Adjektive* (`ο πατέρας`, `το πρόβλημα → του προβλήματος`, `καλός / καλή / καλό`)
  - *Verneinung (`δεν` vs. `μην`) & Satzbau* (`που`-Relativsätze, `αν`/`όταν`-Bedingungen)
- **4 neue Referenz-Tabellen** (alle mit „Deutsch einblenden“-Toggle & DE-Overlay): `tbl_irregular_verbs`, `tbl_verb_active_b`, `tbl_nouns_adjectives_ext`, `tbl_negation_syntax`.
- **Übungs-Pool ausgebaut:** Bestehende 4 Module auf je 8 Übungen erweitert → insgesamt **8 Module, 9 Tabellen und 56 Übungen** für abwechslungsreicheres FSRS-Training.

---

## [0.1.0] - 2026-11-29 — Erstes MVP-Release

### Highlights
- **4 komplette Grammatik-Pilotmodule** (mit Kompakt-Erklärung & umschaltbarer linguistischer Vertiefung):
  - Verb-Aspekt & Stammbildung (Verlauf/Gewohnheit vs. einmalig/abgeschlossen, Aorist-Stamm & `να`-Formen)
  - Passiv & Mediopassiv (`-ομαι`-Verben, Deponentien, Vergangenheit auf `-θηκα` / `-τηκα`)
  - Deklination & 4 Fälle (Nominativ, Genitiv, Akkusativ, Vokativ inkl. Akzentverschiebung)
  - Klitische Pronomen (Wortstellung vor dem Verb & beim Imperativ)
- **4 interaktive Übungsformate (komplett per Tap bedienbar):** Lückentext-Auswahl, Satzbau-Chips, interaktiver Tabellen-Drill (mit fixierter Personen-/Kasus-Spalte) und Kontrast-Entscheidung.
- **Spaced Repetition mit FSRS (Room / SQLite):** Konzept- & Item-basiert, automatische Bewertung + **„War unsicher“**-Herabstufung.
- **Nachschlage-Bereich, Glossar & Alphabet:**
  - Alle 4 Grammatik-Tabellen mit **„Deutsch einblenden“**-Toggle und **„DE-Übersicht“**-Overlay.
  - Komplette **Griechisch-Alphabet- & Aussprache-Tabelle** (24 Buchstaben + 8 Buchstabenpaare, einzeln und im Wort anklickbar).
  - Durchsuchbares **Begriffs-Glossar** (12 Kernbegriffe einfach erklärt, jederzeit über `?` erreichbar).
- **Audio & Hörbeispiele:** Offline-Sprachausgabe über Android TTS (`el-GR`), anklickbare Hör-Chips bei Konsonanten-Verschmelzungen und optionale Feedback-Töne.
- **Design & Adaptive UI:** Natives **Ägäis**-Theme (Light/Dark) + umschaltbares **Material You** (Android 12+), Smartphone-BottomBar & Tablet-Two-Pane-Layout, plus 4-stufiger **Einführungs-Wizard** beim Erststart.
