# greek4geeks – Content Contribution Guide (für KI-Agenten & Beitragende)

Dieses Dokument ist eine kompakte, maschinen- und menschenlesbare Anleitung zum Hinzufügen neuer Lerninhalte (Vokabel-Sets, Grammatik-Module, Übungen, Referenz-Tabellen, Mini-Dialoge und Glossar-Einträge) in **greek4geeks**.

Reine Inhalts-Erweiterungen benötigen **keinen Kotlin-Code** und werden nach einem Push auf `main` automatisch per **GitHub Over-the-Air (OTA) Sync** an alle installierten Apps ausgeliefert.

---

## 0. Empfohlener Weg für lokale KI-Agenten (`scripts/add_content.py`)

Statt Dateien manuell zu editieren oder `manifest.json` selbst anzupassen, sollten lokale KI-Agenten (Pi, Agy, Codex, Hermes) das Hilfsskript [scripts/add_content.py](scripts/add_content.py) nutzen. Es extrahiert JSON auch aus Markdown-Blöcken, vergibt fehlende eindeutige IDs, prüft alle Referenzen/Konzepte, aktualisiert `manifest.json` atomar und erhöht `contentVersion`.

```bash
# 1. Bestehende Module, Concept-IDs, Tabellen & Sets abfragen (maschinenlesbar mit --json)
uv run scripts/add_content.py inspect --json

# 2. Gültige JSON-Vorlage für den gewünschten Typ ausgeben
uv run scripts/add_content.py template vocab
uv run scripts/add_content.py template exercises --module mod_syntax_01

# 3. Neuen Inhalt sicher importieren (--dry-run zum Vorab-Prüfen, --test für Gradle-Unit-Tests)
cat draft.json | uv run scripts/add_content.py import vocab --stdin --json
uv run scripts/add_content.py import exercises --module mod_syntax_01 --file draft.json --test

# 4. Optional: Direkt über eine lokale KI-API generieren (Standard: oMLX auf Port 8000)
uv run scripts/add_content.py generate vocab "Gesundheit & Apotheke" --provider omlx --count 25 --test
# Auch kompatibel mit Ollama (:11434/v1) und LM Studio (:1234/v1):
uv run scripts/add_content.py generate glossary "Imperativ & Partizip" --provider ollama
```

Unterstützte Inhaltstypen: `vocab`, `exercises`, `module`, `table`, `glossary`.
Optionales `--push` veröffentlicht anschließend direkt über `scripts/push_content.sh` (nur nach ausdrücklicher Freigabe nutzen).

### Alternative: Lokaler MCP-Server (`scripts/mcp_content_server.py`)

Für Agenten, die MCP unterstützen (Agy, Codex, Pi, Hermes, Claude Desktop), steht dieselbe Logik auch als **stdio-MCP-Server** bereit – ganz ohne Shell-Escaping.

**Schnell-Registrierung für Pi (im Repo-Verzeichnis ausführen):**
```bash
pi mcp add greek4geeks-content --exposure direct --cwd "$(pwd)" -- uv run "$(pwd)/scripts/mcp_content_server.py"
```

**Generische `mcpServers`-Konfiguration (z. B. Agy, Codex, Hermes, Claude Desktop):**
```json
{
  "mcpServers": {
    "greek4geeks-content": {
      "command": "uv",
      "args": ["run", "/pfad/zu/greek4geeks/scripts/mcp_content_server.py"]
    }
  }
}
```

Bereitgestellte MCP-Tools: `inspect_content`, `get_vocab_set`, `get_content_template`, `lookup_greek_word`, `lookup_greek_words`, `add_vocab_set`, `link_vocab_entries`, `add_exercises`, `add_glossary_entries`, `add_table`, `add_module` und `run_content_tests`.

---

## 1. Goldene Regeln (Unverhandelbare Invarianten)

1. **`schemaVersion` unverändert lassen (`"0.1.0"`):**
   Ältere App-Versionen (`0.1.x`) akzeptieren per `SemVerComparator` nur `0.1.x`-Schemas. Ändere niemals die JSON-Feldnamen oder `schemaVersion`.
2. **`contentVersion` hochzählen:**
   Nach jeder Inhaltsänderung in [manifest.json](app/src/main/assets/content/manifest.json) `contentVersion` um eine Patch-Stufe erhöhen (z. B. `0.1.5` → `0.1.6`) und `updatedAt` (ISO-8601 UTC) aktualisieren. Nur dann erkennen installierte Apps das OTA-Update.
3. **Bestehende IDs niemals umbenennen oder löschen:**
   Der lokale FSRS-Lernstand der Nutzenden in Room (SQLite) hängt an `module.id`, `concept.id`, `table.id`, `exercise.id`, `vocab.id` und `glossary.id`. Neue Einträge bekommen neue, global eindeutige IDs.
4. **Didaktik & Sprache:**
   - App- und Erklärungssprache: **Deutsch**.
   - **Alltagsbegriffe zuerst**, Fachbegriffe in Klammern (z. B. *Abgeschlossene Vergangenheit (Aorist)*).
   - **Griechisch immer monotonisch** mit korrektem Akzent (**Tonos**: `ά, έ, ή, ί, ό, ύ, ώ`) und Schluss-Sigma **`ς`** am Wortende.
   - Kein Gamification-Tonfall (keine Streaks, XP, Ausrufezeichen-Flut) – klar, sachlich, präzise.
5. **Validierung ist Pflicht:**
   Vor jedem Commit/Push muss `./gradlew testDebugUnitTest` erfolgreich durchlaufen (`ContentDeserializationTest` prüft alle JSONs, IDs, Referenzen und Tabellen-Koordinaten automatisch).

---

## 2. Verzeichnisstruktur

Alle Lerninhalte liegen unter `app/src/main/assets/content/`:

```text
app/src/main/assets/content/
├── manifest.json          # Zentraler Index (Module, Tabellen, Vokabel-Sets, contentVersion)
├── glossary.json          # Begriffs-Glossar (Alltagserklärungen für Fachbegriffe)
├── modules/               # Grammatik-Module (mod_<kategorie>_<nr>.json)
├── tables/                # Referenz-Tabellen (tbl_<thema>.json)
└── vocab/                 # Thematische Vokabel-Sets (vocset_<thema>.json)
```

Formale JSON-Schemas (Draft 2020-12) als Referenz:
- [schemas/manifest.schema.json](schemas/manifest.schema.json)
- [schemas/module.schema.json](schemas/module.schema.json)
- [schemas/table.schema.json](schemas/table.schema.json)

---

## 3. Vorlagen & Regeln pro Inhaltstyp

### A. Neues Vokabel-Set hinzufügen (schnellster Einstieg)

1. Datei anlegen unter `app/src/main/assets/content/vocab/vocset_<thema>.json` (Empfehlung: 20–30 Einträge pro Set).
2. Eintrag in `manifest.json` im Array `"vocabSets"` registrieren (`id` muss exakt zur Datei passen).
3. ID-Konvention für Einträge: `voc_<kurz>_001`, `voc_<kurz>_002`, … (global eindeutig über alle Sets).

```json
{
  "schemaVersion": "0.1.0",
  "id": "vocset_health",
  "title": "Gesundheit & Apotheke",
  "subtitle": "25 wichtige Wörter für Arztbesuch, Apotheke und Befinden",
  "entries": [
    {
      "id": "voc_hl_001",
      "el": "γιατρός",
      "article": "ο",
      "de": "Arzt / Ärztin",
      "partOfSpeech": "Nomen",
      "extraForm": "Gen.: του γιατρού · Pl.: οι γιατροί",
      "exampleEl": "Πρέπει να πάω στον γιατρό.",
      "exampleDe": "Ich muss zum Arzt gehen."
    },
    {
      "id": "voc_hl_002",
      "el": "πονάω",
      "article": null,
      "de": "schmerzen / wehtun",
      "partOfSpeech": "Verb",
      "extraForm": "Aor.: πόνεσα",
      "exampleEl": "Με πονάει το κεφάλι μου.",
      "exampleDe": "Mir tut der Kopf weh."
    }
  ]
}
```

Eintrag in `manifest.json → vocabSets`:
```json
{
  "id": "vocset_health",
  "path": "vocab/vocset_health.json",
  "title": "Gesundheit & Apotheke"
}
```

**Hinweise:**
- `article` bei Nomen setzen (`"ο"`, `"η"`, `"το"`), bei Verben/Adjektiven/Phrasen `null` oder weglassen.
- `exampleEl` und `exampleDe` werden im Vokabeltrainer direkt vorgelesen (`el-GR` TTS) und für das Mikrofon-Nachsprechen genutzt.

---

### B. Neue Übungen zu einem bestehenden Modul hinzufügen

Öffne die gewünschte Datei unter `app/src/main/assets/content/modules/mod_*.json` und ergänze Einträge im Array `"exercises"`.
- `conceptId` **muss** einer existierenden `id` aus `"concepts"` desselben Moduls entsprechen.
- `id` muss global eindeutig sein (z. B. `ex_aspect_009`).
- Unterstützte `type`-Werte:

#### 1. `CLOZE_MC` (Lückentext mit 4 Optionen)
- `sentenceTemplateEl` **muss** den Platzhalter `___` enthalten.
- `correctOptionIndex` ist 0-basiert (`0..options.size-1`).

```json
{
  "id": "ex_aspect_009",
  "type": "CLOZE_MC",
  "conceptId": "concept_aspect_core",
  "promptDe": "Einmalige Bitte: Wähle die passende Form nach να.",
  "sentenceTemplateEl": "Μπορείς να ___ το παράθυρο;",
  "translationDe": "Kannst du das Fenster öffnen?",
  "options": ["ανοίξεις", "ανοίγεις", "άνοιξες", "άνοιγες"],
  "correctOptionIndex": 0,
  "hintDe": "Nach να für eine einmalige Handlung steht der Aorist-Stamm ohne Augment.",
  "explanationDe": "Einmaliges Öffnen verlangt den Perfektiv-Stamm (ανοίξ-): να ανοίξεις.",
  "speakText": "Μπορείς να ανοίξεις το παράθυρο;"
}
```

#### 2. `SENTENCE_ORDER` (Wort-Chips in Reihenfolge)
- `tokens` = alle Chips in beliebiger Reihenfolge (inkl. optionaler Distraktor-Chips).
- `correctOrder` = exakte Zielreihenfolge; optionale `alternativeOrders` für zulässige Varianten.

```json
{
  "id": "ex_clitic_009",
  "type": "SENTENCE_ORDER",
  "conceptId": "concept_clitic_order",
  "promptDe": "Setze den Satz richtig zusammen.",
  "translationDe": "Sie hat es mir gestern geschickt.",
  "tokens": ["Μου", "το", "έστειλε", "χθες.", "με"],
  "correctOrder": ["Μου", "το", "έστειλε", "χθες."],
  "alternativeOrders": [],
  "hintDe": "Genitiv (μου) steht immer vor Akkusativ (το) – beides vor dem Verb.",
  "explanationDe": "Reihenfolge: Dativ/Genitiv (Μου) + Akkusativ (το) + Verb (έστειλε).",
  "speakText": "Μου το έστειλε χθες."
}
```

#### 3. `TABLE_DRILL` (Lücken direkt in einer Referenz-Tabelle)
- `tableRef` muss eine existierende `table.id` aus `manifest.json` sein.
- Jede Koordinate in `blankCells` (`rowId`, `colId`) **muss** in dieser Tabelle existieren (`ContentDeserializationTest` prüft das hart).

```json
{
  "id": "ex_cases_009",
  "type": "TABLE_DRILL",
  "conceptId": "concept_case_genitive",
  "promptDe": "Ergänze die fehlenden Genitiv-Formen.",
  "tableRef": "tbl_noun_declensions",
  "blankCells": [
    { "rowId": "gen_sg", "colId": "masc_os" },
    { "rowId": "gen_sg", "colId": "neut_o" }
  ],
  "distractors": ["τον φίλο", "το βιβλίο"],
  "hintDe": "Im Genitiv Singular enden -ος und -ο beide auf -ου.",
  "explanationDe": "Maskulina auf -ος und Neutra auf -ο bilden den Genitiv Singular mit -ου (του φίλου, του βιβλίου)."
}
```

#### 4. `CONTRAST_CHOICE` (Kontrast-Entscheidung zwischen 2–3 Konzepten)
- Genau eine Option in `choices` hat `"isCorrect": true`.

```json
{
  "id": "ex_syntax_009",
  "type": "CONTRAST_CHOICE",
  "conceptId": "concept_negation_den_min",
  "promptDe": "Welche Verneinung ist hier richtig?",
  "contextDe": "Du möchtest sagen: ‚Vergiss es nicht!‘ (nach να / Aufforderung)",
  "sentenceEl": "___ το ξεχάσεις!",
  "choices": [
    { "label": "Μην", "isCorrect": true, "detailDe": "Für Verbote, Wünsche und nach να" },
    { "label": "Δεν", "isCorrect": false, "detailDe": "Nur für neutrale Fakten-Aussagen" }
  ],
  "explanationDe": "Bei Verboten und Aufforderungen steht immer μην (Μην το ξεχάσεις!).",
  "speakText": "Μην το ξεχάσεις!"
}
```

---

### C. Neues Grammatik-Modul anlegen

1. Datei erstellen: `app/src/main/assets/content/modules/mod_<kategorie>_<nr>.json` (als Vorlage empfiehlt sich z. B. [mod_syntax_01.json](app/src/main/assets/content/modules/mod_syntax_01.json)).
2. **Substory-Prinzip beachten:** Jedes Element in `theorySections` wird in der App automatisch als eigene wischbare Seite (`HorizontalPager`) dargestellt; ein optionales `dialogue`-Objekt wird als Abschluss-Seite gerendert. Halte jede Sektion kompakt (1 klares Teilthema, 1–3 Merksätze, 1–2 Beispiele, optional `audioChips` & `tableRefs`).
3. **Erlaubte `category`-Werte (`GrammarCategory`):**
   `ASPECT`, `PASSIVE`, `CASES`, `CLITICS`, `SYNTAX`, `OTHER`
4. **Mini-Dialog (`dialogue`, optional):** 4–6 kurze, alltagsnahe Zeilen mit `speakerIndex: 0` (Sprecher A) und `speakerIndex: 1` (Sprecher B) – die App spricht beide Rollen automatisch mit zwei Stimmen/Tonlagen.
5. In `manifest.json → modules` mit aufsteigender `order` registrieren.

---

### D. Neue Referenz-Tabelle anlegen

1. Datei erstellen: `app/src/main/assets/content/tables/tbl_<name>.json` (als Vorlage siehe [tbl_verb_active_b.json](app/src/main/assets/content/tables/tbl_verb_active_b.json)).
2. **Erlaubte `category`-Werte (`TableCategory`):**
   `VERBS`, `NOUNS`, `ADJECTIVES`, `PRONOUNS`, `ARTICLES`, `ALPHABET`, `OTHER`
3. **Qualitätsregeln für Tabellen:**
   - Jede Zelle sollte neben `text` auch `textDe` enthalten, damit der **„Deutsch einblenden“**-Toggle und das **„DE-Übersicht“**-Overlay vollständig funktionieren.
   - Flexionsendungen über `endingHighlight` markieren (wird farblich hervorgehoben).
   - Wenn die TTS-Aussprache vom sichtbaren Text abweicht (z. B. Klammern/Abkürzungen), optional `speakText` setzen.
4. In `manifest.json → tables` registrieren. Alle `VERBS`/`NOUNS`/`PRONOUNS`/`ADJECTIVES`/`ARTICLES`-Tabellen fließen automatisch auch in den **Schnell-Drill** und den Praxis-Trainer *Konjugation & Deklination* ein.

---

### E. Neuen Glossar-Eintrag hinzufügen

In [glossary.json](app/src/main/assets/content/glossary.json) dem Array `"entries"` ein Objekt mit eindeutiger `id` (`glos_<begriff>`) hinzufügen:

```json
{
  "id": "glos_imperativ",
  "term": "Imperativ",
  "everydayLabel": "Befehls- und Aufforderungsform",
  "explanationDe": "Wird für direkte Bitten, Anweisungen oder Einladungen genutzt (z. B. ‚Komm!‘, ‚Schreib!‘). Im Griechischen unterscheidet auch der Imperativ zwischen einmalig (γράψε!) und dauerhaft (γράφε!).",
  "exampleEl": "Πες μου την αλήθεια!",
  "exampleDe": "Sag mir die Wahrheit!"
}
```

---

## 4. Ideen-Backlog für fehlende Inhalte

Falls du als KI-Agent gefragt wirst, welche Inhalte das Projekt sinnvoll erweitern, sind diese Themen ideal vorbereitet:

- **Neue Vokabel-Sets (`vocab/`):**
  - `vocset_health` – Gesundheit, Körper & Apotheke
  - `vocset_weather_nature` – Wetter, Meer, Natur & Jahreszeiten
  - `vocset_family_people` – Familie, Berufe & Gefühle
  - `vocset_home_tech` – Wohnung, Alltag & Technik
  - `vocset_connectors` – Wichtige Verbindungswörter & Adverbien (`επειδή`, `όμως`, `λοιπόν`, `ήδη`, `ακόμα`)
- **Neue Grammatik-Module (`modules/` + passende `tables/`):**
  - `mod_aspect_04` – **Imperativ (Aufforderungen):** einmalig (`γράψε!`) vs. dauerhaft (`γράφε!`), Plural (`γράψτε!`) & Verneinung (`μην γράψεις!`)
  - `mod_cases_03` – **Komparativ & Superlativ:** `πιο μεγάλος` vs. `μεγαλύτερος`, unregelmäßige Formen (`καλύτερος`, `χειρότερος`, `περισσότερος`)
  - `mod_syntax_02` – **Präpositionen & Verschmelzungen:** `σε + Artikel` (`στο/στη/στον`), `από`, `με`, `για`, `πριν`, `μετά`, `χωρίς`
  - `mod_passive_02` – **Partizipien (`-μένος / -μένη / -μένο` & `-οντας`):** `κλεισμένος`, `κουρασμένος`, `μιλώντας`

---

## 5. Validieren & Ausliefern (Checkliste für Agenten)

Vor Abschluss jeder Inhalts-Änderung ausführen:

```bash
# 1. JSON-Syntax & alle Integritätsprüfungen (IDs, Konzept- & Tabellen-Referenzen) laufen lassen
./gradlew testDebugUnitTest
```

Wenn die Änderungen direkt als Over-the-Air Content-Update auf GitHub `main` veröffentlicht werden sollen (nur nach ausdrücklicher Freigabe durch den Projekt-Inhaber):

```bash
./scripts/push_content.sh "content: <kurze Beschreibung>"
```

Das Skript führt automatisch `./gradlew testDebugUnitTest` aus, committet die Änderungen und pusht auf `origin/main` – ab diesem Moment bieten alle installierten `greek4geeks`-Apps das neue Content-Paket als Live-Update an.

---

## 6. Bewährter Prompt für lokale LLMs (neue Vokabel-Sets)

Für lokale Modelle (z. B. `gemma-4-26b-a4b-it-4bit` über oMLX + MCP-Server `greek4geeks-content`) hat sich folgender Prompt bewährt, um leere Felder, Duplikate, falsche Artikel, künstliche Plurale und Wortverwechslungen zu vermeiden:

```text
Erstelle ein neues Vokabel-Set für greek4geeks zum Thema: [THEMA] (genau 25 Einträge).

Arbeite strikt in dieser Reihenfolge:

1. Bestand prüfen:
   - Rufe zuerst `inspect_content()` und `get_content_template(kind="vocab")` auf (bei bestehenden Sets zusätzlich `get_vocab_set(set_id)` statt großer Rohdateien).
   - Prüfe jedes gewünschte griechische Wort vorab mit `lookup_greek_word()`.
   - Wenn `inSets` vorhanden ist, das Wort **nicht** duplizieren: wähle entweder ein neues Wort oder verlinke die bestehende kanonische ID anschließend gezielt über `link_vocab_entries(set_id=..., entry_ids=[...])` (`sharedEntryIds` mit geteilter FSRS-Karte).
   - Titel kurz und klar auf Deutsch ohne Sprachzusatz (z. B. „Musik“, nicht „Musik (Deutsch)“).

2. Vokabeln entwerfen & selbst prüfen (BEVOR du `add_vocab_set` aufrufst):
   - Verwende ausschließlich gebräuchliches, modernes Alltags-Neugriechisch (Dimotiki) mit monotonischem Tonos (ά, έ, ή, ί, ό, ύ, ώ) und Schluss-Sigma (ς).
   - KEINE geratenen, seltenen oder altgriechischen Wörter; nimm `partOfSpeech`, `article` und `extraForm` direkt aus `lookup_greek_word()`.
   - Prüfe vor dem Speichern jeden Eintrag gegen diese Checkliste:
     a) Keine `id` mitschicken (wird automatisch vom Server vergeben) und keine doppelten griechischen Wörter (`el`).
     b) `article` nur bei `Nomen` (`ο`, `η`, `το`, `οι`, `τα`), bei allen anderen Wortarten weglassen/`null`.
     c) `partOfSpeech` exakt aus `lookup_greek_word()` übernehmen (`"Nomen"`, `"Verb"`, `"Adjektiv"`, `"Adverb"`, `"Ausdruck"`, `"Pronomen"`, `"Präposition"`, `"Konjunktion"`, `"Zahlwort"`).
     d) Im Feld `de` ausschließlich die deutsche Übersetzung ohne deutschen Artikel und ohne Grammatik-Zusätze (Grammatik gehört nur in `extraForm`).
     e) KEIN Pflichtfeld darf `null` oder leer sein:
        - `extraForm`: immer Genitiv + Plural (z. B. `"Gen.: του σπιτιού · Pl.: τα σπίτια"`) bzw. bei Verben Aorist/Konjunktiv (`Aorist: ... · Konj.: ...`). Bei unzählbaren Begriffen (Singularetantum wie `η ακοή`) nur den Genitiv angeben – keine künstlichen Plurale erfinden.
        - `exampleEl` & `exampleDe`: vollständiger, natürlicher Alltagssatz mit **mindestens 3 Wörtern je Satz** (keine Fragmente, keine Tautologien wie „Der Sänger singt.“).
     f) Wortbedeutung auf Deutsch und alle Wörter im Beispielsatz exakt gegenprüfen (keine Bedeutungsverwechslungen wie νύχι ≠ νύχτα, κόκαλο ≠ καρπός, κελάηδισμα = Vogelgezwitscher ≠ Gesang, ραβδιά = Stockschlag ≠ μπαγκέτα/Taktstock).

3. Trockenlauf & Speichern (max. 10 Einträge pro Aufruf):
   - `add_vocab_set` akzeptiert maximal 10 Einträge pro Call. Teile 25 Wörter also in 3 Batches (10 + 10 + 5): erster Batch mit `create_new_set=true`, weitere Batches mit `create_new_set=false` und derselben `set_id`.
   - Rufe pro Batch bei Bedarf zuerst `add_vocab_set(..., dry_run=true)` auf; wenn der Dry-Run fehlerfrei ist, einmalig `dry_run=false`.
   - Verknüpfe thematisch passende Wörter aus anderen Sets abschließend mit `link_vocab_entries()`.

4. Validierung & Abschlussbericht:
   - Führe `run_content_tests()` aus (bei Änderungen an bestehenden JSONs ggf. `./gradlew :app:testDebugUnitTest --rerun`).
   - Gib am Ende eine kompakte Übersicht (ID, Artikel + Griechisch, Deutsch, `extraForm`) aus und markiere explizit alle Einträge, bei denen du dir unter 95 % sicher bist, damit sie gezielt gegengeprüft werden können.
```

**Empfohlener zweiter Durchgang (Self-Review):** Nach dem Speichern lohnt ein kurzer Folge-Prompt:
*„Prüfe die gespeicherte Datei noch einmal kritisch auf falsche Artikel, Tonos-Fehler, unpassende Wörter in Beispielsätzen, künstliche Plurale und fehlende Felder.“*
