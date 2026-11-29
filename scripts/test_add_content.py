#!/usr/bin/env python3
"""Unit tests for scripts/add_content.py."""

import shutil
import tempfile
import unittest
from pathlib import Path

import add_content as ac


class AddContentTests(unittest.TestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.content_dir = Path(self._tmp.name) / "content"
        shutil.copytree(ac.CONTENT_DIR, self.content_dir)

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
        self.assertEqual(res["contentVersion"], "0.1.6")
        manifest = ac.read_json(self.content_dir / "manifest.json")
        self.assertEqual(manifest["contentVersion"], "0.1.6")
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
        self.assertEqual(res["contentVersion"], "0.1.6")

    def test_import_glossary_table_and_module(self) -> None:
        res_g = ac.apply_import("glossary", ac.get_template("glossary"), content_dir=self.content_dir)
        self.assertEqual(res_g["contentVersion"], "0.1.6")

        res_t = ac.apply_import("table", ac.get_template("table"), content_dir=self.content_dir)
        self.assertEqual(res_t["contentVersion"], "0.1.7")

        res_m = ac.apply_import("module", ac.get_template("module"), content_dir=self.content_dir)
        self.assertEqual(res_m["contentVersion"], "0.1.8")

        manifest = ac.read_json(self.content_dir / "manifest.json")
        self.assertTrue(any(t["id"] == "tbl_beispiel" for t in manifest["tables"]))
        self.assertTrue(any(m["id"] == "mod_syntax_02" for m in manifest["modules"]))


if __name__ == "__main__":
    unittest.main()
