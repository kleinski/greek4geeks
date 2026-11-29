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
        self.assertIn("fremde Schriftzeichen", joined)


if __name__ == "__main__":
    unittest.main()
