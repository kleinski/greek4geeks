package de.kleinski.greek4geeks.domain.usecase

import de.kleinski.greek4geeks.domain.model.GrammarTable
import de.kleinski.greek4geeks.domain.model.SrsCard
import de.kleinski.greek4geeks.domain.model.VocabSet
import kotlin.random.Random

enum class SpecialTrainerType(
    val titleDe: String,
    val subtitleDe: String
) {
    ALPHABET("Buchstaben & Aussprache", "Alle 24 Buchstaben, 8 Buchstabenpaare & Hör-Runde"),
    TIME("Uhrzeiten", "Volle Stunden, και μισή, και τέταρτο, παρά τέταρτο"),
    NUMBERS("Zahlen (0–999)", "Zahlen sicher lesen, hören und zuordnen"),
    UNITS("Gewichte & Entfernungen", "Gramm, Kilo, Liter, Meter & Kilometer"),
    CONJUGATION_DECLENSION("Konjugation & Deklination", "Gemischter Endungs- & Stamm-Blitz aus allen Tabellen"),
    ARTICLE_BLITZ("Artikel-Blitz (ο / η / το)", "Grammatisches Geschlecht im Schnell-Rhythmus"),
    CALENDAR("Wochentage, Monate & Datum", "τη Δευτέρα, στις 15 Μαΐου & alle 12 Monate"),
    PRICES_SHOPPING("Preise & Einkaufen", "Euro, Cent, Mengenangaben & Bezahlen"),
    DIRECTIONS("Wegbeschreibung & Präpositionen", "δεξιά, αριστερά, απέναντι από, δίπλα σε"),
    PRONOUNS("Pronomen-Trainer", "Klitisch, stark, Besitz-, Frage- & Demonstrativpronomen")
}

class SpecialTrainerGenerator(
    private val quickDrillGenerator: QuickDrillGenerator = QuickDrillGenerator(),
    private val random: Random = Random.Default
) {
    fun generate(
        type: SpecialTrainerType,
        tables: List<GrammarTable>,
        vocabSets: List<VocabSet>,
        srsCards: List<SrsCard> = emptyList(),
        count: Int = 10
    ): List<QuickDrillCard> = when (type) {
        SpecialTrainerType.ALPHABET -> generateAlphabetCards(count)
        SpecialTrainerType.TIME -> generateTimeCards(count)
        SpecialTrainerType.NUMBERS -> generateNumberCards(count)
        SpecialTrainerType.UNITS -> generateUnitCards(count)
        SpecialTrainerType.CONJUGATION_DECLENSION ->
            quickDrillGenerator.generate(tables, QuickDrillFocus.MIXED, srsCards, count)
        SpecialTrainerType.ARTICLE_BLITZ -> generateArticleBlitzCards(vocabSets, count)
        SpecialTrainerType.CALENDAR -> generateCalendarCards(count)
        SpecialTrainerType.PRICES_SHOPPING -> generatePriceCards(count)
        SpecialTrainerType.DIRECTIONS -> generateDirectionCards(count)
        SpecialTrainerType.PRONOUNS -> generatePronounCards(count)
    }

    // --- 0. Buchstaben & Aussprache (24 Buchstaben + 8 Buchstabenpaare + Hör-Runde) ---
    private data class AlphabetEntry(
        val symbol: String,
        val nameAndSoundDe: String,
        val soundCueDe: String,
        val speakEl: String,
        val exampleEl: String,
        val exampleDe: String
    )

    private fun generateAlphabetCards(count: Int): List<QuickDrillCard> {
        val letters = listOf(
            AlphabetEntry("Α α", "Alpha · „a“", "Laut «a»", "άλφα", "αγάπη", "Liebe"),
            AlphabetEntry("Β β", "Vita · „w“ (Stolperfalle!)", "Laut «w» (wie in Wasser)", "βήτα", "βιβλίο", "Buch"),
            AlphabetEntry("Γ γ", "Gamma · weiches „g / j“", "Weiches «g» / vor e,i «j»", "γάμμα", "γάτα", "Katze"),
            AlphabetEntry("Δ δ", "Delta · stimmhaftes „th“ (this)", "Stimmhaftes «th» (engl. this)", "δέλτα", "δρόμος", "Straße"),
            AlphabetEntry("Ε ε", "Epsilon · „e“", "Kurzes «e»", "έψιλον", "Ελλάδα", "Griechenland"),
            AlphabetEntry("Ζ ζ", "Zita · stimmhaftes „s“ (Sonne)", "Stimmhaftes «s» (wie Sonne)", "ζήτα", "ζωή", "Leben"),
            AlphabetEntry("Η η", "Ita · „i“ (Stolperfalle!)", "Laut «i» (sieht aus wie H)", "ήτα", "ήλιος", "Sonne"),
            AlphabetEntry("Θ θ", "Thita · stimmloses „th“ (think)", "Stimmloses «th» (engl. think)", "θήτα", "θάλασσα", "Meer"),
            AlphabetEntry("Ι ι", "Jota · „i“", "Laut «i» (Jota)", "γιώτα", "ιστορία", "Geschichte"),
            AlphabetEntry("Κ κ", "Kappa · „k“", "Laut «k»", "κάππα", "καφές", "Kaffee"),
            AlphabetEntry("Λ λ", "Lambda · „l“", "Laut «l»", "λάμδα", "λεμόνι", "Zitrone"),
            AlphabetEntry("Μ μ", "Mi · „m“", "Laut «m»", "μι", "μήλο", "Apfel"),
            AlphabetEntry("Ν ν", "Ni · „n“", "Laut «n»", "νι", "νερό", "Wasser"),
            AlphabetEntry("Ξ ξ", "Xi · „ks“", "Laut «ks» (wie Taxi)", "ξι", "ξένος", "Fremder"),
            AlphabetEntry("Ο ο", "Omikron · „o“", "Laut «o» (kleines o)", "όμικρον", "όνομα", "Name"),
            AlphabetEntry("Π π", "Pi · „p“", "Laut «p»", "πι", "πόλη", "Stadt"),
            AlphabetEntry("Ρ ρ", "Rho · gerolltes „r“ (Stolperfalle!)", "Gerolltes «r» (sieht aus wie P)", "ρο", "ρολόι", "Uhr"),
            AlphabetEntry("Σ σ / ς", "Sigma · scharfes „s / ß“", "Scharfes «s» (am Wortende ς)", "σίγμα", "σπίτι", "Haus"),
            AlphabetEntry("Τ τ", "Taf · „t“", "Laut «t»", "ταυ", "τραπέζι", "Tisch"),
            AlphabetEntry("Υ υ", "Ypsilon · „i“", "Laut «i» (Ypsilon)", "ύψιλον", "υγεία", "Gesundheit"),
            AlphabetEntry("Φ φ", "Fi · „f“", "Laut «f»", "φι", "φίλος", "Freund"),
            AlphabetEntry("Χ χ", "Chi · „ch“ (Bach / ich)", "Laut «ch» (wie Bach / ich)", "χι", "χρόνος", "Zeit / Jahr"),
            AlphabetEntry("Ψ ψ", "Psi · „ps“", "Laut «ps» (wie Psychologie)", "πσι", "ψωμί", "Brot"),
            AlphabetEntry("Ω ω", "Omega · „o“", "Laut «o» (großes Omega)", "ωμέγα", "ώρα", "Stunde / Uhrzeit")
        )

        val digraphs = listOf(
            AlphabetEntry("αι", "Buchstabenpaar · „ä / e“", "Buchstabenpaar für «ä / e»", "και", "και", "und"),
            AlphabetEntry("ει", "Buchstabenpaar · „i“", "Buchstabenpaar für «i» (ει)", "είναι", "είναι", "ist / sind"),
            AlphabetEntry("οι", "Buchstabenpaar · „i“", "Buchstabenpaar für «i» (οι)", "οικογένεια", "οικογένεια", "Familie"),
            AlphabetEntry("ου", "Buchstabenpaar · „u“", "Buchstabenpaar für «u»", "που", "πού", "wo"),
            AlphabetEntry("αυ", "Buchstabenpaar · „aw / af“", "Buchstabenpaar für «aw / af»", "αυτό", "αυτό", "dieses"),
            AlphabetEntry("ευ", "Buchstabenpaar · „ew / ef“", "Buchstabenpaar für «ew / ef»", "ευχαριστώ", "ευχαριστώ", "danke"),
            AlphabetEntry("μπ", "Buchstabenpaar · „b / mb“", "Buchstabenpaar für «b» (Wortanfang)", "μπαμπάς", "μπαμπάς", "Papa"),
            AlphabetEntry("ντ", "Buchstabenpaar · „d / nd“", "Buchstabenpaar für «d» (Wortanfang)", "ντομάτα", "ντομάτα", "Tomate"),
            AlphabetEntry("γκ / γγ", "Buchstabenpaar · „g / ng“", "Buchstabenpaar für hartes «g»", "γκρι", "γκρι", "grau"),
            AlphabetEntry("τσ / τζ", "Buchstabenpaar · „ts / ds“", "Buchstabenpaar für «ts / ds»", "τσάι", "τσάι", "Tee")
        )

        val allEntries = (letters + digraphs).shuffled(random)
        val allSymbols = allEntries.map { it.symbol }.distinct()
        val allNames = allEntries.map { it.nameAndSoundDe }.distinct()

        return allEntries.take(count).mapIndexed { idx, entry ->
            when (idx % 3) {
                // Mode A: Visuell – Symbol → Name & Laut
                0 -> {
                    val distractors = allNames.filter { it != entry.nameAndSoundDe }.shuffled(random).take(3)
                    QuickDrillCard(
                        id = "alpha_vis_${idx}_${entry.symbol.hashCode()}",
                        tableTitle = "Buchstaben & Aussprache",
                        lemmaHeader = "Wie heißt dieses Zeichen und wie klingt es?",
                        promptLine = entry.symbol,
                        germanCue = "Beispiel: ${entry.exampleEl} (${entry.exampleDe})",
                        correctAnswer = entry.nameAndSoundDe,
                        speakText = entry.exampleEl,
                        options = (distractors + entry.nameAndSoundDe).shuffled(random),
                        note = "${entry.symbol} → ${entry.nameAndSoundDe} · Beispiel: ${entry.exampleEl} (${entry.exampleDe})"
                    )
                }
                // Mode B: Laut / Beschreibung → Griechisches Zeichen
                1 -> {
                    val distractors = allSymbols.filter { it != entry.symbol }.shuffled(random).take(3)
                    QuickDrillCard(
                        id = "alpha_sym_${idx}_${entry.symbol.hashCode()}",
                        tableTitle = "Buchstaben & Aussprache",
                        lemmaHeader = "Welches griechische Zeichen passt zu diesem Laut?",
                        promptLine = entry.soundCueDe,
                        germanCue = "z. B. in «${entry.exampleDe}»",
                        correctAnswer = entry.symbol,
                        speakText = entry.exampleEl,
                        options = (distractors + entry.symbol).shuffled(random),
                        note = "${entry.symbol} (${entry.nameAndSoundDe}) · Beispiel: ${entry.exampleEl}"
                    )
                }
                // Mode C: Hör-Runde per TTS
                else -> {
                    val distractors = allSymbols.filter { it != entry.symbol }.shuffled(random).take(3)
                    val isLetter = entry in letters
                    val audioPrompt = if (isLetter) entry.speakEl else entry.exampleEl
                    val headerText = if (isLetter) {
                        "Hör-Runde: Welcher Buchstabe wird ausgesprochen?"
                    } else {
                        "Hör-Runde: Welches Buchstabenpaar steckt in diesem Wort?"
                    }
                    QuickDrillCard(
                        id = "alpha_audio_${idx}_${entry.symbol.hashCode()}",
                        tableTitle = "Buchstaben & Aussprache",
                        lemmaHeader = headerText,
                        promptLine = if (isLetter) "Buchstabenname anhören" else "Beispielwort anhören",
                        germanCue = null,
                        correctAnswer = entry.symbol,
                        speakText = entry.exampleEl,
                        options = (distractors + entry.symbol).shuffled(random),
                        note = "${entry.symbol} = ${entry.nameAndSoundDe} · Beispiel: ${entry.exampleEl} (${entry.exampleDe})",
                        audioPromptText = audioPrompt
                    )
                }
            }
        }
    }

    // --- 1. Uhrzeiten ---
    private fun generateTimeCards(count: Int): List<QuickDrillCard> {
        val hoursFem = mapOf(
            1 to "μία", 2 to "δύο", 3 to "τρεις", 4 to "τέσσερις",
            5 to "πέντε", 6 to "έξι", 7 to "επτά", 8 to "οκτώ",
            9 to "εννέα", 10 to "δέκα", 11 to "έντεκα", 12 to "δώδεκα"
        )
        val minuteVariants = listOf(0, 10, 15, 20, 30, 45, 50)
        val pairs = mutableListOf<Pair<String, String>>()

        for (h in 1..12) {
            for (m in minuteVariants) {
                val digital = String.format("%02d:%02d Uhr", h, m)
                val nextH = if (h == 12) 1 else h + 1
                val greek = when (m) {
                    0 -> "${hoursFem[h]} η ώρα"
                    10 -> "${hoursFem[h]} και δέκα"
                    15 -> "${hoursFem[h]} και τέταρτο"
                    20 -> "${hoursFem[h]} και είκοσι"
                    30 -> "${hoursFem[h]} και μισή"
                    45 -> "${hoursFem[nextH]} παρά τέταρτο"
                    50 -> "${hoursFem[nextH]} παρά δέκα"
                    else -> "${hoursFem[h]} η ώρα"
                }
                pairs += digital to greek
            }
        }
        return buildChoiceCards("Uhrzeiten", "Wie sagt man diese Uhrzeit auf Griechisch?", pairs, count)
    }

    // --- 2. Zahlen (0–999) ---
    private fun generateNumberCards(count: Int): List<QuickDrillCard> {
        val sampleNumbers = (
            (0..20).toList() +
                listOf(21, 24, 25, 30, 33, 40, 42, 50, 55, 60, 68, 70, 75, 80, 89, 90, 99, 100, 120, 150, 200, 250, 300, 400, 500, 750, 900)
            ).shuffled(random)

        val pairs = sampleNumbers.map { n ->
            n.toString() to greekNumberNeuter(n)
        }
        return buildChoiceCards("Zahlen", "Welche griechische Zahl ist das?", pairs, count)
    }

    fun greekNumberNeuter(n: Int): String {
        val units = arrayOf(
            "μηδέν", "ένα", "δύο", "τρία", "τέσσερα", "πέντε", "έξι", "επτά", "οκτώ", "εννέα",
            "δέκα", "έντεκα", "δώδεκα", "δεκατρία", "δεκατέσσερα", "δεκαπέντε", "δεκαέξι",
            "δεκαεπτά", "δεκαοκτώ", "δεκαεννέα"
        )
        val tens = arrayOf(
            "", "", "είκοσι", "τριάντα", "σαράντα", "πενήντα", "εξήντα", "εβδομήντα", "ογδόντα", "ενενήντα"
        )
        val hundreds = arrayOf(
            "", "εκατό", "διακόσια", "τριακόσια", "τετρακόσια", "πεντακόσια",
            "εξακόσια", "επτακόσια", "οκτακόσια", "εννιακόσια"
        )
        if (n < 20) return units[n]
        if (n < 100) {
            val t = n / 10
            val u = n % 10
            return if (u == 0) tens[t] else "${tens[t]} ${units[u]}"
        }
        val h = n / 100
        val rem = n % 100
        val hWord = if (h == 1 && rem > 0) "εκατόν" else hundreds[h]
        return if (rem == 0) hWord else "$hWord ${greekNumberNeuter(rem)}"
    }

    // --- 3. Gewichte & Entfernungen ---
    private fun generateUnitCards(count: Int): List<QuickDrillCard> {
        val items = listOf(
            "100 Gramm" to "εκατό γραμμάρια",
            "200 Gramm" to "διακόσια γραμμάρια",
            "250 Gramm (ein Viertel Kilo)" to "ένα τέταρτο του κιλού",
            "500 Gramm (ein halbes Kilo)" to "μισό κιλό",
            "1 Kilogramm" to "ένα κιλό",
            "1,5 Kilogramm" to "ενάμισι κιλό",
            "2 Kilogramm" to "δύο κιλά",
            "2,5 Kilogramm" to "δυόμισι κιλά",
            "ein halber Liter" to "μισό λίτρο",
            "1 Liter" to "ένα λίτρο",
            "1,5 Liter" to "ενάμισι λίτρο",
            "50 Meter" to "πενήντα μέτρα",
            "100 Meter" to "εκατό μέτρα",
            "500 Meter" to "πεντακόσια μέτρα",
            "1 Kilometer" to "ένα χιλιόμετρο",
            "3 Kilometer" to "τρία χιλιόμετρα",
            "10 Kilometer" to "δέκα χιλιόμετρα",
            "20 Zentimeter" to "είκοσι εκατοστά"
        )
        return buildChoiceCards("Gewichte & Entfernungen", "Wie lautet diese Angabe auf Griechisch?", items, count)
    }

    // --- 5. Artikel-Blitz (ο / η / το) ---
    private fun generateArticleBlitzCards(vocabSets: List<VocabSet>, count: Int): List<QuickDrillCard> {
        val nouns = vocabSets
            .flatMap { it.entries }
            .distinctBy { it.id }
            .filter { it.article in listOf("ο", "η", "το") }
            .shuffled(random)
            .take(count)

        return nouns.map { entry ->
            val correct = entry.article!!
            QuickDrillCard(
                id = "art_${entry.id}",
                tableTitle = "Artikel-Blitz",
                lemmaHeader = "Welcher Artikel gehört zu diesem Wort?",
                promptLine = "___ ${entry.el}",
                germanCue = entry.de,
                correctAnswer = "$correct ${entry.el}",
                speakText = "$correct ${entry.el}",
                options = listOf("ο ${entry.el}", "η ${entry.el}", "το ${entry.el}").shuffled(random),
                note = entry.extraForm
            )
        }
    }

    // --- 6. Wochentage, Monate & Datum ---
    private fun generateCalendarCards(count: Int): List<QuickDrillCard> {
        val items = listOf(
            "am Montag" to "τη Δευτέρα",
            "am Dienstag" to "την Τρίτη",
            "am Mittwoch" to "την Τετάρτη",
            "am Donnerstag" to "την Πέμπτη",
            "am Freitag" to "την Παρασκευή",
            "am Samstag" to "το Σάββατο",
            "am Sonntag" to "την Κυριακή",
            "im Januar" to "τον Ιανουάριο",
            "im März" to "τον Μάρτιο",
            "im Mai" to "τον Μάιο",
            "im Juli" to "τον Ιούλιο",
            "im August" to "τον Αύγουστο",
            "im Oktober" to "τον Οκτώβριο",
            "im Dezember" to "τον Δεκέμβριο",
            "am 1. Januar" to "την πρώτη Ιανουαρίου",
            "am 15. Mai" to "στις δεκαπέντε Μαΐου",
            "am 28. Oktober" to "στις είκοσι οκτώ Οκτωβρίου",
            "am Wochenende" to "το Σαββατοκύριακο"
        )
        return buildChoiceCards("Wochentage, Monate & Datum", "Wähle die korrekte griechische Zeitangabe.", items, count)
    }

    // --- 7. Preise & Einkaufen ---
    private fun generatePriceCards(count: Int): List<QuickDrillCard> {
        val items = listOf(
            "1,50 €" to "ενάμισι ευρώ",
            "2,00 €" to "δύο ευρώ",
            "2,50 €" to "δύο ευρώ και πενήντα λεπτά",
            "3,20 €" to "τρία ευρώ και είκοσι λεπτά",
            "5,00 €" to "πέντε ευρώ",
            "7,80 €" to "επτά ευρώ και ογδόντα λεπτά",
            "12,00 €" to "δώδεκα ευρώ",
            "25,00 €" to "είκοσι πέντε ευρώ",
            "Wie viel kostet das?" to "Πόσο κάνει αυτό;",
            "Kann ich mit Karte zahlen?" to "Μπορώ να πληρώσω με κάρτα;",
            "Die Rechnung, bitte!" to "Τον λογαριασμό, παρακαλώ!",
            "Behalten Sie das Wechselgeld." to "Κρατήστε τα ρέστα.",
            "Haben Sie Kleingeld?" to "Έχετε ψιλά;",
            "Das ist sehr günstig." to "Είναι πολύ φθηνό."
        )
        return buildChoiceCards("Preise & Einkaufen", "Wie sagst du das beim Einkaufen?", items, count)
    }

    // --- 8. Wegbeschreibung & Orts-Präpositionen ---
    private fun generateDirectionCards(count: Int): List<QuickDrillCard> {
        val items = listOf(
            "Biegen Sie rechts ab" to "Στρίψτε δεξιά",
            "Biegen Sie links ab" to "Στρίψτε αριστερά",
            "Gehen Sie immer geradeaus" to "Πηγαίνετε όλο ευθεία",
            "gegenüber vom Park" to "απέναντι από το πάρκο",
            "neben dem Bahnhof" to "δίπλα στον σταθμό",
            "hinter dem Hotel" to "πίσω από το ξενοδοχείο",
            "vor dem Museum" to "μπροστά από το μουσείο",
            "zwischen der Bank und dem Café" to "ανάμεσα στην τράπεζα και το καφέ",
            "auf dem Tisch" to "πάνω στο τραπέζι",
            "unter dem Stuhl" to "κάτω από την καρέκλα",
            "in der Nähe des Hafens" to "κοντά στο λιμάνι",
            "weit weg vom Zentrum" to "μακριά από το κέντρο",
            "im Norden / nach Norden" to "βόρεια",
            "im Süden / nach Süden" to "νότια"
        )
        return buildChoiceCards("Wegbeschreibung & Präpositionen", "Wähle die richtige Ortsangabe.", items, count)
    }

    // --- 9. Pronomen-Trainer (alle Typen) ---
    private fun generatePronounCards(count: Int): List<QuickDrillCard> {
        val items = listOf(
            "mir (klitisch, vor Verb)" to "μου",
            "mich (klitisch, vor Verb)" to "με",
            "dir (klitisch, vor Verb)" to "σου",
            "dich (klitisch, vor Verb)" to "σε",
            "mir (betont / stark: 'mir gefällt es')" to "εμένα",
            "dir (betont / stark)" to "εσένα",
            "mein Buch (Besitzpronomen)" to "το βιβλίο μου",
            "dein Haus (Besitzpronomen)" to "το σπίτι σου",
            "unser Freund (Besitzpronomen)" to "ο φίλος μας",
            "dieser Mann (Demonstrativ)" to "αυτός ο άντρας",
            "diese Stadt (Demonstrativ)" to "αυτή η πόλη",
            "jenes Haus (dort drüben)" to "εκείνο το σπίτι",
            "Wer? (Maskulinum)" to "Ποιος;",
            "Welche? (Femininum)" to "Ποια;",
            "Wie viel? (Preis / Menge)" to "Πόσο;",
            "Wann? (Fragewort)" to "Πότε;",
            "Wo? (Fragewort mit Tonos)" to "Πού;",
            "Warum?" to "Γιατί;"
        )
        return buildChoiceCards("Pronomen-Trainer", "Wähle das passende griechische Pronomen.", items, count)
    }

    private fun buildChoiceCards(
        title: String,
        header: String,
        pairs: List<Pair<String, String>>,
        count: Int
    ): List<QuickDrillCard> {
        val allAnswers = pairs.map { it.second }.distinct()
        return pairs.shuffled(random).take(count).mapIndexed { idx, (dePrompt, greekAnswer) ->
            val distractors = allAnswers.filter { it != greekAnswer }.shuffled(random).take(3)
            QuickDrillCard(
                id = "${title}_${idx}_${greekAnswer.hashCode()}",
                tableTitle = title,
                lemmaHeader = header,
                promptLine = dePrompt,
                germanCue = null,
                correctAnswer = greekAnswer,
                speakText = greekAnswer,
                options = (distractors + greekAnswer).shuffled(random),
                note = null
            )
        }
    }
}
