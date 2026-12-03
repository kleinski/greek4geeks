#!/usr/bin/env python3
"""Unit tests for scripts/add_content.py."""

import asyncio
import gzip
import json
import shutil
import tempfile
import unittest
from pathlib import Path

import add_content as ac
import greek_lexicon as gl


class AddContentTests(unittest.TestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.content_dir = Path(self._tmp.name) / "content"
        shutil.copytree(ac.CONTENT_DIR, self.content_dir)
        self.initial_ver = ac.read_json(self.content_dir / "manifest.json")["contentVersion"]

    def tearDown(self) -> None:
        self._tmp.cleanup()

    def test_extract_json_from_markdown_fence_and_prose(self) -> None:
        raw = 'Hier ist dein JSON:\n```json\n{"title": "Test", "entries": []}\n```\nViel Erfolg!'
        parsed = ac.extract_json_payload(raw)
        self.assertEqual(parsed["title"], "Test")

    def test_import_vocab_creates_set_assigns_ids_and_bumps_version(self) -> None:
        payload = {
            "title": "Gesundheit & Arzt",
            "entries": [
                {"el": "γιατρός", "article": "ο", "de": "Arzt", "partOfSpeech": "Nomen"},
                {"el": "φαρμακείο", "article": "το", "de": "Apotheke", "partOfSpeech": "Nomen"},
            ],
        }
        res = ac.apply_import("vocab", payload, content_dir=self.content_dir)
        expected_v1 = ac.bump_patch_version(self.initial_ver)
        self.assertEqual(res["contentVersion"], expected_v1)
        manifest = ac.read_json(self.content_dir / "manifest.json")
        self.assertEqual(manifest["contentVersion"], expected_v1)
        self.assertTrue(any(v["id"] == "vocset_gesundheit_arzt" for v in manifest["vocabSets"]))
        saved = ac.read_json(self.content_dir / "vocab" / "vocset_gesundheit_arzt.json")
        self.assertEqual(len(saved["entries"]), 2)
        self.assertEqual(len({e["id"] for e in saved["entries"]}), 2)

    def test_import_exercises_rejects_unknown_concept_and_accepts_valid(self) -> None:
        bad = {
            "moduleId": "mod_syntax_01",
            "exercises": [
                {
                    "type": "CLOZE_MC",
                    "conceptId": "concept_does_not_exist",
                    "promptDe": "Test",
                    "sentenceTemplateEl": "___ θέλω.",
                    "options": ["Δεν", "Μην"],
                    "correctOptionIndex": 0,
                    "explanationDe": "Test",
                }
            ],
        }
        with self.assertRaises(ac.ContentError) as ctx:
            ac.apply_import("exercises", bad, content_dir=self.content_dir)
        self.assertTrue(any("concept_does_not_exist" in e for e in ctx.exception.errors))

        good = ac.get_template("exercises", "mod_syntax_01")
        res = ac.apply_import("exercises", good, content_dir=self.content_dir)
        self.assertEqual(res["contentVersion"], ac.bump_patch_version(self.initial_ver))

    def test_import_glossary_table_and_module(self) -> None:
        v1 = ac.bump_patch_version(self.initial_ver)
        v2 = ac.bump_patch_version(v1)
        v3 = ac.bump_patch_version(v2)
        res_g = ac.apply_import("glossary", ac.get_template("glossary"), content_dir=self.content_dir)
        self.assertEqual(res_g["contentVersion"], v1)

        res_t = ac.apply_import("table", ac.get_template("table"), content_dir=self.content_dir)
        self.assertEqual(res_t["contentVersion"], v2)

        res_m = ac.apply_import("module", ac.get_template("module"), content_dir=self.content_dir)
        self.assertEqual(res_m["contentVersion"], v3)

        manifest = ac.read_json(self.content_dir / "manifest.json")
        self.assertTrue(any(t["id"] == "tbl_beispiel" for t in manifest["tables"]))
        self.assertTrue(any(m["id"] == "mod_syntax_02" for m in manifest["modules"]))

    def test_vocab_hygiene_strips_duplicate_article_and_rejects_glitches(self) -> None:
        clean = {
            "title": "Technik Test",
            "entries": [
                {"el": "ο υπολογιστής", "article": "ο", "de": "Computer", "partOfSpeech": "Nomen"},
                {"el": "στικάκι USB", "article": "το", "de": "USB-Stick", "partOfSpeech": "Nomen"},
            ],
        }
        ac.apply_import("vocab", clean, content_dir=self.content_dir)
        saved = ac.read_json(self.content_dir / "vocab" / "vocset_technik_test.json")
        self.assertEqual(saved["entries"][0]["el"], "υπολογιστής")
        self.assertEqual(saved["entries"][1]["el"], "στικάκι USB")

        glitchy = {
            "title": "Glitch Test",
            "entries": [
                {"el": "διαλυttäση", "article": "η", "de": "Auflösung", "extraForm": "Gen:<|\"|>x<|\"|>"},
                {"el": "η μ 遅くτακτη", "article": "η", "de": "Festplatte"},
            ],
        }
        with self.assertRaises(ac.ContentError) as ctx:
            ac.apply_import("vocab", glitchy, content_dir=self.content_dir)
        joined = "\n".join(ctx.exception.errors)
        self.assertIn("Gemischtes Griechisch+Latein", joined)
        self.assertIn("LLM-Token-Artefakt", joined)
        self.assertIn("Fremdschriftzeichen", joined)

    def test_vocab_rejects_duplicate_in_existing_set(self) -> None:
        dup = {
            "id": "vocset_everyday",
            "title": "Alltag & Café",
            "entries": [
                {"el": "το βιβλίο", "article": "το", "de": "Buch", "partOfSpeech": "Nomen"},
            ],
        }
        with self.assertRaises(ac.ContentError) as ctx:
            ac.apply_import("vocab", dup, content_dir=self.content_dir)
        joined = "\n".join(ctx.exception.errors)
        self.assertIn("voc_ev_005", joined)
        manifest = ac.read_json(self.content_dir / "manifest.json")
        self.assertEqual(manifest["contentVersion"], self.initial_ver)

    def test_vocab_rejects_duplicate_in_batch(self) -> None:
        batch_dup = {
            "title": "Batch Duplikate",
            "entries": [
                {"el": "τραπέζι", "article": "το", "de": "Tisch", "partOfSpeech": "Nomen"},
                {"el": "Τραπέζι", "article": "το", "de": "Tisch", "partOfSpeech": "Nomen"},
            ],
        }
        with self.assertRaises(ac.ContentError) as ctx:
            ac.apply_import("vocab", batch_dup, content_dir=self.content_dir)
        self.assertIn("Doppeltes griechisches Wort", "\n".join(ctx.exception.errors))

    def test_vocab_rejects_duplicate_set_title_without_set_id(self) -> None:
        dup_title = {
            "title": "Alltag & Café",
            "entries": [
                {"el": "κινητό", "article": "το", "de": "Handy", "partOfSpeech": "Nomen"},
            ],
        }
        with self.assertRaises(ac.ContentError) as ctx:
            ac.apply_import("vocab", dup_title, content_dir=self.content_dir)
        self.assertIn("vocset_everyday", "\n".join(ctx.exception.errors))

    def test_vocab_warns_on_cross_set_duplicate_without_blocking(self) -> None:
        cross_dup = {
            "title": "Bank & Finanzen",
            "entries": [
                {"el": "λογαριασμός", "article": "ο", "de": "Konto", "partOfSpeech": "Nomen"},
            ],
        }
        res = ac.apply_import("vocab", cross_dup, content_dir=self.content_dir)
        self.assertIn("warnings", res)
        self.assertTrue(any("vocset_shopping" in w for w in res["warnings"]))

    def _build_fixture_lexicon(self) -> Path:
        gz_path = Path(self._tmp.name) / "fixture.jsonl.gz"
        db_path = Path(self._tmp.name) / "fixture.sqlite3"
        records = [
            {
                "lang_code": "el",
                "word": "λογαριασμός",
                "pos": "noun",
                "head_templates": [{"name": "head", "args": {"1": "el", "2": "nouns", "g": "m"}}],
                "forms": [
                    {"form": "λογαριασμού", "tags": ["genitive", "singular"]},
                    {"form": "λογαριασμοί", "tags": ["nominative", "plural"]},
                ],
                "senses": [{"glosses": ["bill, account"]}],
            },
            {
                "lang_code": "el",
                "word": "βιβλίο",
                "pos": "noun",
                "head_templates": [{"name": "head", "args": {"1": "el", "2": "nouns", "g": "n"}}],
                "forms": [
                    {"form": "βιβλίου", "tags": ["genitive", "singular"]},
                    {"form": "βιβλία", "tags": ["nominative", "plural"]},
                ],
                "senses": [{"glosses": ["book"]}],
            },
            {
                "lang_code": "el",
                "word": "κινητός",
                "pos": "adj",
                "head_templates": [{"name": "head", "args": {"1": "el", "2": "adjective", "g": "m"}}],
                "forms": [
                    {"form": "κινητή", "tags": ["feminine"]},
                    {"form": "κινητό", "tags": ["neuter"]},
                ],
                "senses": [{"glosses": ["movable, mobile"]}],
            },
            {
                "lang_code": "el",
                "word": "κινητό",
                "pos": "noun",
                "head_templates": [{"name": "head", "args": {"1": "el", "2": "nouns", "g": "n"}}],
                "forms": [
                    {"form": "κινητού", "tags": ["genitive", "singular"]},
                    {"form": "κινητά", "tags": ["nominative", "plural"]},
                ],
                "senses": [{"glosses": ["mobile phone"]}],
            },
            {
                "lang_code": "el",
                "word": "σερβιτόρος",
                "pos": "noun",
                "head_templates": [{"name": "head", "args": {"1": "el", "2": "nouns", "g": "m"}}],
                "forms": [
                    {"form": "σερβιτόρου", "tags": ["genitive", "singular"]},
                    {"form": "σερβιτόροι", "tags": ["nominative", "plural"]},
                ],
                "senses": [{"glosses": ["waiter"]}],
            },
            {
                "lang_code": "el",
                "word": "γράφω",
                "pos": "verb",
                "head_templates": [{"name": "head", "args": {"1": "el", "2": "verbs"}}],
                "forms": [
                    {"form": "έγραψα", "tags": ["past"]},
                    {"form": "γράψω", "tags": ["active", "dependent", "first-person", "perfective", "singular"]},
                ],
                "senses": [{"glosses": ["to write"]}],
            },
            {
                "lang_code": "el",
                "word": "τηλεσκόπιο",
                "pos": "noun",
                "head_templates": [{"name": "head", "args": {"1": "el", "2": "nouns", "g": "n"}}],
                "forms": [
                    {"form": "τηλεσκοπίου", "tags": ["genitive", "singular"]},
                    {"form": "τηλεσκόπια", "tags": ["nominative", "plural"]},
                ],
                "senses": [{"glosses": ["telescope"]}],
            },
            {
                "lang_code": "el",
                "word": "αστρονόμος",
                "pos": "noun",
                "head_templates": [{"name": "head", "args": {"1": "el", "2": "nouns", "g": "mf"}}],
                "forms": [
                    {"form": "αστρονόμου", "tags": ["genitive", "singular"]},
                    {"form": "αστρονόμοι", "tags": ["nominative", "plural"]},
                ],
                "senses": [{"glosses": ["astronomer"]}],
            },
        ]
        with gzip.open(gz_path, "wt", encoding="utf-8") as fh:
            for rec in records:
                fh.write(json.dumps(rec, ensure_ascii=False) + "\n")
        gl.build_lexicon_db(source=gz_path, db_path=db_path)
        return db_path

    def test_lexicon_lookup_and_suggestions(self) -> None:
        db_path = self._build_fixture_lexicon()
        res = gl.lookup_word("λογαριασμός", db_path=db_path)
        self.assertTrue(res["available"])
        self.assertTrue(res["found"])
        self.assertEqual(res["matches"][0]["partOfSpeech"], "Nomen")
        self.assertNotIn("posDe", res["matches"][0])
        self.assertEqual(res["matches"][0]["articles"], ["ο"])
        self.assertIn("του λογαριασμού", res["matches"][0]["extraForm"])

        verb = gl.lookup_word("γράφω", db_path=db_path)
        self.assertEqual(verb["matches"][0]["extraForm"], "Aorist: έγραψα · Konj.: να γράψω")

        miss = gl.lookup_word("βιβλιο", db_path=db_path)
        self.assertFalse(miss["found"])
        self.assertIn("βιβλίο", miss["suggestions"])

    def test_vocab_lexicon_validation_catches_errors_and_allows_valid(self) -> None:
        db_path = self._build_fixture_lexicon()

        # Wrong article: η λογαριασμός -> rejected
        with self.assertRaises(ac.ContentError) as ctx_art:
            ac.apply_import(
                "vocab",
                {"title": "Test Artikel", "entries": [{"el": "λογαριασμός", "article": "η", "de": "Rechnung"}]},
                content_dir=self.content_dir,
                lexicon_db_path=db_path,
            )
        self.assertIn("Falscher Artikel", "\n".join(ctx_art.exception.errors))

        # Adjective used with article when noun exists: ο κινητός -> rejected
        with self.assertRaises(ac.ContentError) as ctx_adj:
            ac.apply_import(
                "vocab",
                {"title": "Test Adjektiv", "entries": [{"el": "κινητός", "article": "ο", "de": "Handy"}]},
                content_dir=self.content_dir,
                lexicon_db_path=db_path,
            )
        self.assertIn("κινητό", "\n".join(ctx_adj.exception.errors))

        # Missing Tonos: βιβλιο -> rejected with suggestion
        with self.assertRaises(ac.ContentError) as ctx_tonos:
            ac.apply_import(
                "vocab",
                {"title": "Test Tonos", "entries": [{"el": "βιβλιο", "article": "το", "de": "Buch"}]},
                content_dir=self.content_dir,
                lexicon_db_path=db_path,
            )
        self.assertIn("βιβλίο", "\n".join(ctx_tonos.exception.errors))

        # Hallucinated word: εκλεπτέρωσιν -> rejected unless allow_unknown_words=True
        with self.assertRaises(ac.ContentError) as ctx_unk:
            ac.apply_import(
                "vocab",
                {"title": "Test Unbekannt", "entries": [{"el": "εκλεπτέρωσιν", "article": "η", "de": "Wahl"}]},
                content_dir=self.content_dir,
                lexicon_db_path=db_path,
            )
        self.assertIn("nicht im Neugriechisch-Wörterbuch", "\n".join(ctx_unk.exception.errors))

        # Valid noun: το κινητό -> accepted
        ok = ac.apply_import(
            "vocab",
            {"title": "Test Technik", "entries": [{"el": "κινητό", "article": "το", "de": "Handy", "partOfSpeech": "Nomen"}]},
            content_dir=self.content_dir,
            lexicon_db_path=db_path,
        )
        self.assertEqual(ok["kind"], "vocab")

        # Unknown word explicitly allowed
        ok_unk = ac.apply_import(
            "vocab",
            {"title": "Test Neologismus", "entries": [{"el": "νεολογισμός", "article": "ο", "de": "Neologismus"}]},
            content_dir=self.content_dir,
            lexicon_db_path=db_path,
            allow_unknown_words=True,
        )
        self.assertEqual(ok_unk["kind"], "vocab")

    def test_find_vocab_word_in_sets(self) -> None:
        hits = ac.find_vocab_word_in_sets("λογαριασμός", content_dir=self.content_dir)
        self.assertIn("vocset_shopping:voc_sh_010", hits)
        book_hits = ac.find_vocab_word_in_sets("το βιβλίο", content_dir=self.content_dir)
        self.assertIn("vocset_everyday:voc_ev_005", book_hits)
        self.assertEqual(ac.find_vocab_word_in_sets("δορυφόρος", content_dir=self.content_dir), [])

    def test_vocab_continues_existing_id_prefix_and_server_assigns_ids(self) -> None:
        ev_before = len(ac.read_json(self.content_dir / "vocab" / "vocset_everyday.json")["entries"])
        tr_before = len(ac.read_json(self.content_dir / "vocab" / "vocset_travel.json")["entries"])

        ac.apply_import(
            "vocab",
            {
                "id": "vocset_everyday",
                "title": "Alltag & Café",
                "entries": [{"el": "γλυκό", "article": "το", "de": "Süßspeise", "partOfSpeech": "Nomen"}],
            },
            content_dir=self.content_dir,
            check_lexicon=False,
        )
        saved_ev = ac.read_json(self.content_dir / "vocab" / "vocset_everyday.json")
        self.assertEqual(saved_ev["entries"][-1]["id"], f"voc_ev_{ev_before + 1:03d}")

        ac.apply_import(
            "vocab",
            {
                "id": "vocset_travel",
                "title": "Reisen, Wege & Orte",
                "entries": [{"el": "πυξίδα", "article": "η", "de": "Kompass", "partOfSpeech": "Nomen"}],
            },
            content_dir=self.content_dir,
            check_lexicon=False,
        )
        saved_tr = ac.read_json(self.content_dir / "vocab" / "vocset_travel.json")
        self.assertEqual(saved_tr["entries"][-1]["id"], f"voc_tr_{tr_before + 1:03d}")

        # Verify mcp_content_server.add_vocab_set strips caller-supplied IDs before calling apply_import
        from unittest import mock

        try:
            import mcp_content_server as mcs
        except ModuleNotFoundError:
            self.skipTest("mcp package not installed in default test environment")

        orig_apply = mcs.ac.apply_import

        def redirected_apply(kind, payload, **kwargs):
            kwargs["content_dir"] = self.content_dir
            kwargs["check_lexicon"] = False
            return orig_apply(kind, payload, **kwargs)

        with mock.patch.object(mcs.ac, "apply_import", side_effect=redirected_apply):
            res = mcs.add_vocab_set(
                title="Alltag & Café",
                set_id="vocset_everyday",
                entries=[
                    {
                        "id": "voc_wrong_999",
                        "el": "παγωτό",
                        "article": "το",
                        "de": "Eis",
                        "partOfSpeech": "Nomen",
                        "extraForm": "Gen.: του παγωτού · Pl.: τα παγωτά",
                        "exampleEl": "Το παγωτό είναι πολύ νόστιμο.",
                        "exampleDe": "Das Eis ist sehr lecker.",
                    }
                ],
                dry_run=False,
            )
        self.assertTrue(res["ok"])
        saved_ev2 = ac.read_json(self.content_dir / "vocab" / "vocset_everyday.json")
        self.assertEqual(saved_ev2["entries"][-1]["id"], f"voc_ev_{ev_before + 2:03d}")

    def test_greek_orthography_rejects_polytonic_and_final_sigma(self) -> None:
        errs_poly = ac.check_text_hygiene("ἀγάπη", "el", greek_field=True)
        self.assertTrue(any("polytonische" in e for e in errs_poly))

        errs_sigma = ac.check_text_hygiene("καφέσ", "el", greek_field=True)
        self.assertTrue(any("Schluss-Sigma" in e for e in errs_sigma))

        # Stem ending with hyphen must not be flagged as final-sigma error
        self.assertEqual(ac.check_text_hygiene("αρέσ-", "stem", greek_field=True), [])

    def test_vocab_strict_mode_validations_and_lexicon_autofill(self) -> None:
        db_path = self._build_fixture_lexicon()

        # Auto-fills article ('ο') and extraForm from lexicon, normalizes 'Substantiv'->'Nomen', strips 'die '
        res = ac.apply_import(
            "vocab",
            {
                "id": "vocset_everyday",
                "entries": [
                    {
                        "el": "λογαριασμός",
                        "de": "die Rechnung",
                        "partOfSpeech": "Substantiv",
                        "exampleEl": "Μπορούμε να έχουμε τον λογαριασμό, παρακαλώ;",
                        "exampleDe": "Können wir bitte die Rechnung haben?",
                    }
                ],
            },
            content_dir=self.content_dir,
            lexicon_db_path=db_path,
            strict=True,
            require_existing_set=True,
            allow_cross_set_duplicate=True,
        )
        created = res["createdEntries"][0]
        self.assertEqual(created["article"], "ο")
        self.assertEqual(created["partOfSpeech"], "Nomen")
        self.assertEqual(created["de"], "Rechnung")
        self.assertIn("του λογαριασμού", created["extraForm"])

        # Common-gender ('m/f') noun without explicit article auto-fills 'ο' and overrides misspelled extraForm in strict mode
        res_mf = ac.apply_import(
            "vocab",
            {
                "id": "vocset_everyday",
                "entries": [
                    {
                        "el": "αστρονόμος",
                        "de": "Astronom",
                        "partOfSpeech": "Nomen",
                        "extraForm": "Gen.: του αστρονομού · Pl.: οι αστρονόμοι",
                        "exampleEl": "Ο αστρονόμος παρατηρεί τα αστέρια.",
                        "exampleDe": "Der Astronom beobachtet die Sterne.",
                    }
                ],
            },
            content_dir=self.content_dir,
            lexicon_db_path=db_path,
            strict=True,
            require_existing_set=True,
        )
        self.assertEqual(res_mf["createdEntries"][0]["article"], "ο")
        self.assertEqual(
            res_mf["createdEntries"][0]["extraForm"],
            "Gen.: του αστρονόμου · Pl.: οι αστρονόμοι",
        )

        # Rejects cross-set duplicate when allow_cross_set_duplicate=False
        with self.assertRaises(ac.ContentError) as ctx_cross:
            ac.apply_import(
                "vocab",
                {
                    "id": "vocset_travel",
                    "entries": [
                        {
                            "el": "λογαριασμός",
                            "article": "ο",
                            "de": "Rechnung",
                            "partOfSpeech": "Nomen",
                            "extraForm": "Gen.: του λογαριασμού",
                            "exampleEl": "Τον λογαριασμό, παρακαλώ!",
                            "exampleDe": "Die Rechnung, bitte!",
                        }
                    ],
                },
                content_dir=self.content_dir,
                lexicon_db_path=db_path,
                strict=True,
                require_existing_set=True,
                allow_cross_set_duplicate=False,
            )
        self.assertIn("vocset_shopping", "\n".join(ctx_cross.exception.errors))

        # Rejects missing examples, invalid POS 'Wort', article on Verb, and unknown set_id
        with self.assertRaises(ac.ContentError) as ctx_bad:
            ac.apply_import(
                "vocab",
                {
                    "id": "vocset_everyday",
                    "entries": [
                        {"el": "γράφω", "article": "ο", "de": "schreiben", "partOfSpeech": "Wort"}
                    ],
                },
                content_dir=self.content_dir,
                lexicon_db_path=db_path,
                strict=True,
                require_existing_set=True,
            )
        msg_bad = "\n".join(ctx_bad.exception.errors)
        self.assertIn("Ungültiges partOfSpeech", msg_bad)
        self.assertIn("exampleEl", msg_bad)
        self.assertIn("exampleDe", msg_bad)

        with self.assertRaises(ac.ContentError) as ctx_verb_art:
            ac.apply_import(
                "vocab",
                {
                    "id": "vocset_everyday",
                    "entries": [
                        {
                            "el": "γράφω",
                            "article": "ο",
                            "de": "schreiben",
                            "partOfSpeech": "Verb",
                            "extraForm": "Aorist: έγραψα",
                            "exampleEl": "Γράφω ένα μήνυμα.",
                            "exampleDe": "Ich schreibe eine Nachricht.",
                        }
                    ],
                },
                content_dir=self.content_dir,
                lexicon_db_path=db_path,
                strict=True,
                require_existing_set=True,
            )
        self.assertIn("null/leer", "\n".join(ctx_verb_art.exception.errors))

        with self.assertRaises(ac.ContentError) as ctx_set:
            ac.apply_import(
                "vocab",
                {
                    "id": "vocset_nicht_existent",
                    "entries": [
                        {
                            "el": "κινητό",
                            "article": "το",
                            "de": "Handy",
                            "partOfSpeech": "Nomen",
                            "extraForm": "Gen.: του κινητού",
                            "exampleEl": "Το κινητό μου είναι καινούργιο.",
                            "exampleDe": "Mein Handy ist neu.",
                        }
                    ],
                },
                content_dir=self.content_dir,
                lexicon_db_path=db_path,
                strict=True,
                require_existing_set=True,
            )
        self.assertIn("Unbekannte oder fehlende set_id", "\n".join(ctx_set.exception.errors))

    def test_exercises_continue_prefix_strip_ids_and_reject_duplicates(self) -> None:
        # First add a fresh exercise to mod_syntax_01 -> continues ex_syntax_007
        ex_good = {
            "moduleId": "mod_syntax_01",
            "exercises": [
                {
                    "id": "ex_bogus_999",
                    "type": "CLOZE_MC",
                    "conceptId": "concept_negation_den_min",
                    "promptDe": "Wähle die passende Negation.",
                    "sentenceTemplateEl": "___ πίνω καφέ το βράδυ.",
                    "translationDe": "Ich trinke abends keinen Kaffee.",
                    "options": ["Δεν", "Μην"],
                    "correctOptionIndex": 0,
                    "explanationDe": "Indikativ-Aussage nutzt δεν.",
                }
            ],
        }
        # Direct apply_import respects explicit non-colliding ID unless stripped by MCP;
        # omit id to test prefix continuation, and check MCP stripping below.
        ex_good_no_id = {
            "moduleId": "mod_syntax_01",
            "exercises": [{k: v for k, v in ex_good["exercises"][0].items() if k != "id"}],
        }
        res = ac.apply_import("exercises", ex_good_no_id, content_dir=self.content_dir)
        self.assertEqual(res["createdIds"], ["ex_syntax_007"])

        # Duplicate exercise in same module is rejected
        with self.assertRaises(ac.ContentError) as ctx_dup:
            ac.apply_import("exercises", ex_good_no_id, content_dir=self.content_dir)
        self.assertIn("Doppelte Übung", "\n".join(ctx_dup.exception.errors))

    def test_glossary_rejects_duplicate_term(self) -> None:
        with self.assertRaises(ac.ContentError) as ctx:
            ac.apply_import(
                "glossary",
                {
                    "entries": [
                        {
                            "term": "aorist",
                            "everydayLabel": "Vergangenheit",
                            "explanationDe": "Duplikat-Test.",
                        }
                    ]
                },
                content_dir=self.content_dir,
            )
        self.assertIn("glos_aorist", "\n".join(ctx.exception.errors))

    def test_content_overview_and_vocab_set_overview(self) -> None:
        overview = ac.build_content_overview(self.content_dir)
        totals = overview["totals"]
        self.assertEqual(totals["vocabSets"], len(overview["vocabSets"]))
        self.assertEqual(
            totals["vocabEntries"],
            sum(v["entryCount"] - v.get("sharedCount", 0) for v in overview["vocabSets"]),
        )
        self.assertEqual(totals["modules"], len(overview["modules"]))
        self.assertEqual(totals["exercises"], sum(m["exerciseCount"] for m in overview["modules"]))
        self.assertEqual(totals["tables"], len(overview["tables"]))
        self.assertEqual(totals["glossaryEntries"], len(overview["glossaryIds"]))

        everyday_meta = next(v for v in overview["vocabSets"] if v["id"] == "vocset_everyday")
        self.assertTrue(everyday_meta["subtitle"])
        self.assertGreater(everyday_meta["posCounts"]["Nomen"], 0)

        compact = ac.get_vocab_set_overview("vocset_everyday", content_dir=self.content_dir)
        self.assertEqual(compact["entryCount"], len(compact["words"]))
        self.assertEqual(len(compact["sampleEntries"]), 2)
        self.assertNotIn("entries", compact)

        full = ac.get_vocab_set_overview(
            "vocset_everyday", content_dir=self.content_dir, include_examples=True
        )
        self.assertEqual(len(full["entries"]), compact["entryCount"])

        with self.assertRaises(ac.ContentError):
            ac.get_vocab_set_overview("vocset_does_not_exist", content_dir=self.content_dir)

    def test_strict_mode_rejects_unknown_fields_and_grammar_in_de(self) -> None:
        db_path = self._build_fixture_lexicon()

        # Unknown key 'extraDe' in vocab strict mode
        with self.assertRaises(ac.ContentError) as ctx_extra:
            ac.apply_import(
                "vocab",
                {
                    "id": "vocset_everyday",
                    "entries": [
                        {
                            "el": "γράφω",
                            "extraDe": "schreiben",
                            "partOfSpeech": "Verb",
                            "exampleEl": "Γράφω ένα γράμμα.",
                            "exampleDe": "Ich schreibe einen Brief.",
                        }
                    ],
                },
                content_dir=self.content_dir,
                lexicon_db_path=db_path,
                strict=True,
                require_existing_set=True,
            )
        msg_extra = "\n".join(ctx_extra.exception.errors)
        self.assertIn("Unbekannte Felder", msg_extra)
        self.assertIn("extraDe", msg_extra)
        self.assertIn("Erlaubte Felder", msg_extra)

        # Grammar / Greek text inside 'de' in vocab strict mode
        for bad_de in ("schreiben (Aorist: έγραψα)", "schreiben, Aorist: egrapsa"):
            with self.assertRaises(ac.ContentError) as ctx_de:
                ac.apply_import(
                    "vocab",
                    {
                        "id": "vocset_everyday",
                        "entries": [
                            {
                                "el": "γράφω",
                                "de": bad_de,
                                "partOfSpeech": "Verb",
                                "extraForm": "Aorist: έγραψα · Konj.: να γράψω",
                                "exampleEl": "Γράφω ένα γράμμα.",
                                "exampleDe": "Ich schreibe einen Brief.",
                            }
                        ],
                    },
                    content_dir=self.content_dir,
                    lexicon_db_path=db_path,
                    strict=True,
                    require_existing_set=True,
                )
            msg_de = "\n".join(ctx_de.exception.errors)
            self.assertIn("'de'", msg_de)
            self.assertIn("'extraForm'", msg_de)

        # Unknown key in glossary strict mode
        with self.assertRaises(ac.ContentError) as ctx_glos:
            ac.apply_import(
                "glossary",
                {
                    "entries": [
                        {
                            "term": "Optativ",
                            "everydayLabel": "Wunschform",
                            "explanationDe": "Historische Wunschform.",
                            "extraDe": "Zusatz",
                        }
                    ]
                },
                content_dir=self.content_dir,
                strict=True,
            )
        self.assertIn("Unbekannte Felder", "\n".join(ctx_glos.exception.errors))

    def test_mcp_typed_schemas_expose_fields_and_forbid_extra(self) -> None:
        try:
            from pydantic import ValidationError
            import mcp_content_server as mcs
        except ModuleNotFoundError:
            self.skipTest("mcp package not installed in default test environment")

        # Valid VocabEntryInput succeeds
        valid = mcs.VocabEntryInput(
            el="γράφω",
            de="schreiben",
            partOfSpeech="Verb",
            exampleEl="Γράφω ένα γράμμα.",
            exampleDe="Ich schreibe einen Brief.",
        )
        self.assertEqual(valid.el, "γράφω")

        # Extra fields ('extraDe', 'id') are forbidden on VocabEntryInput & GlossaryEntryInput
        for bad_field, bad_val in (("extraDe", "schreiben"), ("id", "voc_ev_999")):
            with self.assertRaises(ValidationError):
                mcs.VocabEntryInput(
                    el="γράφω",
                    de="schreiben",
                    partOfSpeech="Verb",
                    exampleEl="Γράφω ένα γράμμα.",
                    exampleDe="Ich schreibe einen Brief.",
                    **{bad_field: bad_val},
                )

        with self.assertRaises(ValidationError):
            mcs.GlossaryEntryInput(
                term="Aspekt",
                everydayLabel="Verlaufsform",
                explanationDe="Beschreibt Dauer oder Abschluss.",
                extraDe="ungültig",
            )

        # Inspect emitted MCP JSON schemas for add_vocab_set and add_glossary_entries
        tools = {t.name: t for t in asyncio.run(mcs.mcp.list_tools())}

        vocab_tool = tools["add_vocab_set"]
        vocab_schema = getattr(vocab_tool, "input_schema", None) or vocab_tool.inputSchema
        vocab_top_props = vocab_schema.get("properties", {})
        self.assertNotIn("allow_unknown_words", vocab_top_props)
        self.assertNotIn("allow_cross_set_duplicate", vocab_top_props)
        entries_schema = vocab_top_props.get("entries", {})
        self.assertEqual(entries_schema.get("minItems"), 1)
        self.assertEqual(entries_schema.get("maxItems"), 10)
        vocab_defs = vocab_schema.get("$defs", {}).get("VocabEntryInput", {})
        vocab_props = set(vocab_defs.get("properties", {}).keys())
        self.assertEqual(
            vocab_props,
            {"el", "de", "partOfSpeech", "article", "extraForm", "exampleEl", "exampleDe"},
        )
        self.assertIs(vocab_defs.get("additionalProperties"), False)
        self.assertNotIn("id", vocab_props)
        self.assertNotIn("extraDe", vocab_props)

        self.assertIn("link_vocab_entries", tools)
        link_tool = tools["link_vocab_entries"]
        link_schema = getattr(link_tool, "input_schema", None) or link_tool.inputSchema
        link_props = set(link_schema.get("properties", {}).keys())
        self.assertTrue({"set_id", "entry_ids"}.issubset(link_props))

        self.assertIn("lookup_greek_words", tools)
        batch_tool = tools["lookup_greek_words"]
        batch_schema = getattr(batch_tool, "input_schema", None) or batch_tool.inputSchema
        batch_props = batch_schema.get("properties", {})
        self.assertIn("target_set_id", batch_props)
        self.assertEqual(batch_props["words"].get("minItems"), 1)
        self.assertEqual(batch_props["words"].get("maxItems"), 10)

        glos_tool = tools["add_glossary_entries"]
        glos_schema = getattr(glos_tool, "input_schema", None) or glos_tool.inputSchema
        glos_defs = glos_schema.get("$defs", {}).get("GlossaryEntryInput", {})
        glos_props = set(glos_defs.get("properties", {}).keys())
        self.assertEqual(
            glos_props,
            {"term", "everydayLabel", "explanationDe", "exampleEl", "exampleDe"},
        )
        self.assertIs(glos_defs.get("additionalProperties"), False)

    def test_strict_mode_rejects_short_example_sentences(self) -> None:
        db_path = self._build_fixture_lexicon()
        for ex_el, ex_de in (
            ("Γράφω.", "Ich schreibe."),
            ("Γράφω γρήγορα.", "Schreibe schnell."),
        ):
            with self.assertRaises(ac.ContentError) as ctx:
                ac.apply_import(
                    "vocab",
                    {
                        "id": "vocset_everyday",
                        "entries": [
                            {
                                "el": "γράφω",
                                "de": "schreiben",
                                "partOfSpeech": "Verb",
                                "extraForm": "Aorist: έγραψα · Konj.: να γράψω",
                                "exampleEl": ex_el,
                                "exampleDe": ex_de,
                            }
                        ],
                    },
                    content_dir=self.content_dir,
                    lexicon_db_path=db_path,
                    strict=True,
                    require_existing_set=True,
                )
            msg = "\n".join(ctx.exception.errors)
            self.assertIn("exampleEl", msg)
            self.assertIn("exampleDe", msg)
            self.assertIn("mindestens 3 Wörtern", msg)

    def test_link_vocab_entries_and_shared_entry_views(self) -> None:
        overview_before = ac.build_content_overview(self.content_dir)
        ev_before = next(v for v in overview_before["vocabSets"] if v["id"] == "vocset_everyday")
        total_before = overview_before["totals"]["vocabEntries"]

        res = ac.link_vocab_entries(
            "vocset_everyday",
            ["voc_sh_010"],
            content_dir=self.content_dir,
        )
        self.assertEqual(res["linkedIds"], ["voc_sh_010"])
        saved_ev = ac.read_json(self.content_dir / "vocab" / "vocset_everyday.json")
        self.assertEqual(saved_ev["sharedEntryIds"], ["voc_sh_010"])
        self.assertNotEqual(
            ac.read_json(self.content_dir / "manifest.json")["contentVersion"],
            self.initial_ver,
        )

        # Totals keep canonical count, while set entryCount includes shared entry
        overview_after = ac.build_content_overview(self.content_dir)
        ev_after = next(v for v in overview_after["vocabSets"] if v["id"] == "vocset_everyday")
        self.assertEqual(overview_after["totals"]["vocabEntries"], total_before)
        self.assertEqual(ev_after["entryCount"], ev_before["entryCount"] + 1)
        self.assertEqual(ev_after["sharedCount"], 1)

        set_view = ac.get_vocab_set_overview("vocset_everyday", content_dir=self.content_dir)
        self.assertEqual(set_view["sharedEntryIds"], ["voc_sh_010"])
        self.assertTrue(any("λογαριασμός" in w for w in set_view["words"]))

        hits = ac.find_vocab_word_in_sets("λογαριασμός", content_dir=self.content_dir)
        self.assertIn("vocset_shopping:voc_sh_010", hits)
        self.assertIn("vocset_everyday:shared:voc_sh_010", hits)

        # Invalid links and duplicate canonical inserts are rejected
        for bad_ids in (["voc_does_not_exist"], ["voc_ev_001"], ["voc_sh_010"]):
            with self.assertRaises(ac.ContentError):
                ac.link_vocab_entries("vocset_everyday", bad_ids, content_dir=self.content_dir)

        with self.assertRaises(ac.ContentError) as ctx_dup:
            ac.apply_import(
                "vocab",
                {
                    "id": "vocset_everyday",
                    "entries": [
                        {
                            "el": "λογαριασμός",
                            "article": "ο",
                            "de": "Rechnung",
                            "partOfSpeech": "Nomen",
                            "extraForm": "Gen.: του λογαριασμού",
                            "exampleEl": "Τον λογαριασμό, παρακαλώ!",
                            "exampleDe": "Die Rechnung, bitte!",
                        }
                    ],
                },
                content_dir=self.content_dir,
                check_lexicon=False,
                strict=True,
                require_existing_set=True,
            )
        self.assertIn("shared:voc_sh_010", "\n".join(ctx_dup.exception.errors))

    def test_vocab_extracts_leading_article_and_prevents_double_article(self) -> None:
        db_path = self._build_fixture_lexicon()
        res = ac.apply_import(
            "vocab",
            {
                "id": "vocset_everyday",
                "entries": [
                    {
                        "el": "ο λογαριασμός",
                        "de": "Rechnung",
                        "partOfSpeech": "Nomen",
                        "exampleEl": "Θέλουμε τον λογαριασμό, παρακαλώ.",
                        "exampleDe": "Wir möchten die Rechnung, bitte.",
                    }
                ],
            },
            content_dir=self.content_dir,
            lexicon_db_path=db_path,
            strict=True,
            require_existing_set=True,
            allow_cross_set_duplicate=True,
        )
        created = res["createdEntries"][0]
        self.assertEqual(created["article"], "ο")
        self.assertEqual(created["el"], "λογαριασμός")

        # Duplicate with leading article and omitted 'article' field must be rejected
        with self.assertRaises(ac.ContentError) as ctx_dup:
            ac.apply_import(
                "vocab",
                {
                    "id": "vocset_everyday",
                    "entries": [
                        {
                            "el": "ο λογαριασμός",
                            "de": "Rechnung",
                            "partOfSpeech": "Nomen",
                            "exampleEl": "Θέλουμε τον λογαριασμό, παρακαλώ.",
                            "exampleDe": "Wir möchten die Rechnung, bitte.",
                        }
                    ],
                },
                content_dir=self.content_dir,
                lexicon_db_path=db_path,
                strict=True,
                require_existing_set=True,
                allow_cross_set_duplicate=True,
            )
        self.assertIn("Keine Dubletten erlaubt", "\n".join(ctx_dup.exception.errors))

    def test_script_whitelist_rejects_foreign_scripts_and_allows_latin_greek(self) -> None:
        for bad in ("η πλυν مشینوں", "привет", "你好", "नमस्ते"):
            errs = ac.check_text_hygiene(bad, "el", greek_field=False)
            self.assertTrue(
                any("Fremdschriftzeichen" in e for e in errs),
                f"Expected foreign script error for {bad!r}, got {errs}",
            )

        self.assertEqual(ac.check_text_hygiene("Straße, Öl, Überprüfung", "de"), [])
        self.assertEqual(
            ac.check_text_hygiene("Φτιάχνω έναν καφέ κάθε πρωί.", "exampleEl", greek_field=True),
            [],
        )

    def test_classify_vocab_candidates_splits_new_linkable_and_rejected(self) -> None:
        db_path = self._build_fixture_lexicon()
        res = ac.classify_vocab_candidates(
            [
                "βιβλίο",
                "ο λογαριασμός",
                "τηλεσκόπιο",
                "αστρονόμος",
                "βιβλιο",
                "η πλυν مشینوں",
                "τηλεσκόπιο",
            ],
            target_set_id="vocset_everyday",
            content_dir=self.content_dir,
            db_path=db_path,
        )
        self.assertTrue(res["ok"])
        self.assertEqual(len(res["validNew"]), 2)
        self.assertEqual(res["validNew"][0]["el"], "τηλεσκόπιο")
        self.assertEqual(res["validNew"][0]["partOfSpeech"], "Nomen")
        self.assertEqual(res["validNew"][0]["article"], "το")
        self.assertEqual(res["validNew"][1]["el"], "αστρονόμος")
        self.assertEqual(res["validNew"][1]["article"], "ο")

        self.assertEqual(len(res["linkable"]), 1)
        self.assertEqual(res["linkable"][0]["el"], "λογαριασμός")
        self.assertTrue(res["linkable"][0]["linkEntryId"].startswith("voc_"))

        self.assertEqual(len(res["rejected"]), 4)
        self.assertEqual(res["counts"]["validNew"], 2)
        self.assertEqual(res["counts"]["linkable"], 1)
        self.assertEqual(res["counts"]["rejected"], 4)
        self.assertEqual(res["counts"]["replacementNeeded"], 4)
        typo = next(r for r in res["rejected"] if r["word"] == "βιβλιο")
        self.assertIn("βιβλίο", typo["suggestions"])


if __name__ == "__main__":
    unittest.main()
