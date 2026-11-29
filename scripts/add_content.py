#!/usr/bin/env python3
"""
greek4geeks – Content Ingestion & Local-LLM Generator CLI

Designed so local AI agents (Pi, Agy, Codex, Hermes) and local LLM servers
(oMLX :8000, Ollama :11434, LM Studio :1234) can safely add new learning content
without hand-editing manifest.json or large module files.

Usage examples:
  uv run scripts/add_content.py inspect
  uv run scripts/add_content.py template vocab
  uv run scripts/add_content.py import vocab --file draft.json --dry-run
  cat draft.json | uv run scripts/add_content.py import exercises --module mod_syntax_01 --stdin --test
  uv run scripts/add_content.py generate vocab "Gesundheit & Apotheke" --provider omlx
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any

ROOT_DIR = Path(__file__).resolve().parent.parent
CONTENT_DIR = ROOT_DIR / "app" / "src" / "main" / "assets" / "content"
MANIFEST_PATH = CONTENT_DIR / "manifest.json"
GLOSSARY_PATH = CONTENT_DIR / "glossary.json"

SCHEMA_VERSION = "0.1.0"
VALID_GRAMMAR_CATEGORIES = {"ASPECT", "PASSIVE", "CASES", "CLITICS", "SYNTAX", "OTHER"}
VALID_TABLE_CATEGORIES = {"VERBS", "NOUNS", "ADJECTIVES", "PRONOUNS", "ARTICLES", "ALPHABET", "OTHER"}
VALID_EXERCISE_TYPES = {"CLOZE_MC", "SENTENCE_ORDER", "TABLE_DRILL", "CONTRAST_CHOICE"}

PROVIDER_URLS = {
    "omlx": "http://localhost:8000/v1",
    "ollama": "http://localhost:11434/v1",
    "lmstudio": "http://localhost:1234/v1",
}


class ContentError(Exception):
    def __init__(self, errors: list[str] | str):
        self.errors = [errors] if isinstance(errors, str) else errors
        super().__init__("\n".join(self.errors))


# ---------------------------------------------------------------------------
# Helpers: IO, JSON extraction, SemVer, slugs
# ---------------------------------------------------------------------------

def read_json(path: Path) -> Any:
    return json.loads(path.read_text(encoding="utf-8"))


def write_json(path: Path, data: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(path.suffix + ".tmp")
    tmp.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    tmp.replace(path)


def slugify(text: str, max_len: int = 24) -> str:
    trans = str.maketrans({
        "ä": "ae", "ö": "oe", "ü": "ue", "ß": "ss",
        "Ä": "ae", "Ö": "oe", "Ü": "ue",
    })
    cleaned = re.sub(r"[^a-z0-9]+", "_", text.translate(trans).lower()).strip("_")
    return (cleaned or "item")[:max_len].strip("_")


TOKEN_ARTIFACT_RE = re.compile(r"<\|[^|>]*\|>")
CJK_OR_CYRILLIC_RE = re.compile(r"[\u0400-\u04FF\u3040-\u30FF\u4E00-\u9FFF]")
GREEK_CHAR_RE = re.compile(r"[\u0370-\u03FF\u1F00-\u1FFF]")
LATIN_CHAR_RE = re.compile(r"[A-Za-zÀ-ÖØ-öø-ÿ]")


def check_text_hygiene(value: Any, field_label: str, *, greek_field: bool = False) -> list[str]:
    """Detect LLM token artifacts (<|...|>), CJK/Cyrillic glitches, and mixed Greek+Latin words."""
    if not isinstance(value, str) or not value:
        return []
    errs: list[str] = []
    if TOKEN_ARTIFACT_RE.search(value):
        errs.append(f"{field_label}: Enthält LLM-Token-Artefakt (<|...|>) in {value!r}.")
    if CJK_OR_CYRILLIC_RE.search(value):
        errs.append(f"{field_label}: Enthält ungültige fremde Schriftzeichen in {value!r}.")
    if greek_field:
        for word in re.findall(r"[^\s.,;:!?()«»\"'/-]+", value):
            if GREEK_CHAR_RE.search(word) and LATIN_CHAR_RE.search(word):
                errs.append(
                    f"{field_label}: Gemischtes Griechisch+Latein im selben Wort ({word!r}) – Tippfehler/Halluzination."
                )
    return errs


def strip_duplicate_article(el: str, article: str | None) -> str:
    """Prevent 'ο ο υπολογιστής' when a model puts the article into both 'article' and 'el'."""
    if not article:
        return el
    art = article.strip()
    if not art:
        return el
    prefix = art + " "
    if el.lower().startswith(prefix.lower()):
        return el[len(prefix):].strip()
    return el


def bump_patch_version(version: str) -> str:
    parts = version.strip().split(".")
    if len(parts) != 3 or not all(p.isdigit() for p in parts):
        raise ContentError(f"Ungültige contentVersion in manifest.json: {version!r}")
    major, minor, patch = (int(p) for p in parts)
    return f"{major}.{minor}.{patch + 1}"


def utc_now_iso() -> str:
    return dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def extract_json_payload(raw: str) -> Any:
    """Extract JSON from raw text, Markdown ```json ... ``` blocks, or prose."""
    text = raw.strip()
    if not text:
        raise ContentError("Leere Eingabe – kein JSON gefunden.")

    # 1. Direct parse
    try:
        return json.loads(text)
    except json.JSONDecodeError:
        pass

    # 2. Markdown fenced block
    fenced = re.findall(r"```(?:json)?\s*([\s\S]*?)```", text, flags=re.IGNORECASE)
    for block in fenced:
        try:
            return json.loads(block.strip())
        except json.JSONDecodeError:
            continue

    # 3. Outermost {...} or [...]
    for open_ch, close_ch in (("{", "}"), ("[", "]")):
        start = text.find(open_ch)
        end = text.rfind(close_ch)
        if start != -1 and end > start:
            try:
                return json.loads(text[start : end + 1])
            except json.JSONDecodeError:
                continue

    raise ContentError(
        "Konnte keinen gültigen JSON-Block aus der Eingabe parsen. "
        "Bitte prüfe Syntax (Anführungszeichen, fehlende/überzählige Kommas)."
    )


def load_repo_state(content_dir: Path = CONTENT_DIR) -> dict[str, Any]:
    manifest = read_json(content_dir / "manifest.json")
    glossary = read_json(content_dir / "glossary.json")

    modules: dict[str, dict[str, Any]] = {}
    for m in manifest.get("modules", []):
        m_path = content_dir / m["path"]
        modules[m["id"]] = read_json(m_path)

    tables: dict[str, dict[str, Any]] = {}
    for t in manifest.get("tables", []):
        t_path = content_dir / t["path"]
        tables[t["id"]] = read_json(t_path)

    vocab_sets: dict[str, dict[str, Any]] = {}
    for v in manifest.get("vocabSets", []):
        v_path = content_dir / v["path"]
        vocab_sets[v["id"]] = read_json(v_path)

    return {
        "manifest": manifest,
        "glossary": glossary,
        "modules": modules,
        "tables": tables,
        "vocab_sets": vocab_sets,
    }


def next_unique_id(prefix: str, existing: set[str], start: int = 1) -> str:
    n = start
    while True:
        candidate = f"{prefix}_{n:03d}"
        if candidate not in existing:
            existing.add(candidate)
            return candidate
        n += 1


# ---------------------------------------------------------------------------
# Templates (for AI agents & generate prompts)
# ---------------------------------------------------------------------------

def get_template(kind: str, module_id: str | None = None) -> Any:
    if kind == "vocab":
        return {
            "id": "vocset_thema",
            "title": "Thema (Deutsch)",
            "subtitle": "Kurze Beschreibung des Sets",
            "entries": [
                {
                    "id": "voc_th_001",
                    "el": "γιατρός",
                    "article": "ο",
                    "de": "Arzt / Ärztin",
                    "partOfSpeech": "Nomen",
                    "extraForm": "Gen.: του γιατρού · Pl.: οι γιατροί",
                    "exampleEl": "Πρέπει να πάω στον γιατρό.",
                    "exampleDe": "Ich muss zum Arzt gehen.",
                }
            ],
        }
    if kind == "exercises":
        return {
            "moduleId": module_id or "mod_syntax_01",
            "exercises": [
                {
                    "type": "CLOZE_MC",
                    "conceptId": "concept_negation_den_min",
                    "promptDe": "Wähle die passende Form.",
                    "sentenceTemplateEl": "___ θέλω καφέ σήμερα.",
                    "translationDe": "Ich möchte heute keinen Kaffee.",
                    "options": ["Δεν", "Μην", "Όχι", "Που"],
                    "correctOptionIndex": 0,
                    "hintDe": "Fakten-Aussage → δεν.",
                    "explanationDe": "Vor normalen Aussagen im Indikativ steht immer δεν.",
                    "speakText": "Δεν θέλω καφέ σήμερα.",
                }
            ],
        }
    if kind == "glossary":
        return {
            "entries": [
                {
                    "id": "glos_imperativ",
                    "term": "Imperativ",
                    "everydayLabel": "Befehls- und Aufforderungsform",
                    "explanationDe": "Form für direkte Bitten und Aufforderungen.",
                    "exampleEl": "Πες μου την αλήθεια!",
                    "exampleDe": "Sag mir die Wahrheit!",
                }
            ]
        }
    if kind == "table":
        return {
            "id": "tbl_beispiel",
            "category": "VERBS",
            "title": "Beispiel-Tabelle",
            "subtitle": "Kurzer Untertitel",
            "lemma": "γράφω (schreiben)",
            "tags": ["verben", "beispiel"],
            "columns": [
                {"id": "pres", "labelDe": "Gegenwart", "linguisticsLabel": "Präsens"}
            ],
            "rows": [
                {
                    "id": "1sg",
                    "labelEl": "εγώ",
                    "labelDe": "ich",
                    "cells": {
                        "pres": {
                            "text": "γράφω",
                            "textDe": "ich schreibe",
                            "endingHighlight": "ω",
                            "drillable": True,
                        }
                    },
                }
            ],
            "compactNotes": ["Kurzer Merksatz auf Deutsch."],
            "deepDiveNotes": ["Optionaler linguistischer Hinweis."],
            "relatedConceptIds": [],
        }
    if kind == "module":
        return {
            "id": "mod_syntax_02",
            "category": "SYNTAX",
            "order": 9,
            "title": "Neues Grammatik-Kapitel",
            "subtitle": "Kurzer, klarer Untertitel",
            "estimatedMinutes": 8,
            "recommendedPrerequisites": ["mod_aspect_01"],
            "concepts": [
                {
                    "id": "concept_syntax_02_core",
                    "titleDe": "Kernregel in Alltagssprache",
                    "shortRuleDe": "Ein-Satz-Faustregel.",
                }
            ],
            "theorySections": [
                {
                    "id": "sec_syntax_02_01",
                    "titleDe": "1. Grundprinzip",
                    "compactBodyMd": "Kurze Erklärung mit **Fettdruck** für Schlüsselwörter.",
                    "deepDiveBodyMd": "Optionale linguistische Vertiefung.",
                    "keyTakeaways": ["Merksatz 1"],
                    "commonPitfalls": ["Typischer Fehler aus dem Deutschen"],
                    "audioChips": [
                        {"label": "στο σπίτι", "speakEl": "στο σπίτι", "caption": "im/ins Haus"}
                    ],
                    "examples": [
                        {
                            "el": "Πάω στο σπίτι.",
                            "literalDe": "Ich-gehe in-das Haus.",
                            "de": "Ich gehe nach Hause.",
                            "highlight": "στο",
                        }
                    ],
                    "tableRefs": [],
                    "conceptIds": ["concept_syntax_02_core"],
                }
            ],
            "dialogue": {
                "id": "dlg_syntax_02",
                "title": "Kurzer Alltags-Dialog",
                "situationDe": "Im Café",
                "lines": [
                    {"speaker": "Νίκος", "speakerIndex": 0, "el": "Πού πας τώρα;", "de": "Wohin gehst du jetzt?"},
                    {"speaker": "Άννα", "speakerIndex": 1, "el": "Πάω στο σπίτι.", "de": "Ich gehe nach Hause."},
                ],
            },
            "exercises": [
                {
                    "id": "ex_syntax_02_001",
                    "type": "CLOZE_MC",
                    "conceptId": "concept_syntax_02_core",
                    "promptDe": "Wähle die passende Verschmelzung.",
                    "sentenceTemplateEl": "Πάω ___ σπίτι.",
                    "translationDe": "Ich gehe nach Hause.",
                    "options": ["στο", "στη", "στον", "στα"],
                    "correctOptionIndex": 0,
                    "hintDe": "σπίτι ist Neutrum Singular (το σπίτι).",
                    "explanationDe": "σε + το verschmilzt zu στο.",
                    "speakText": "Πάω στο σπίτι.",
                }
            ],
        }
    raise ContentError(f"Unbekannter Typ: {kind}")


# ---------------------------------------------------------------------------
# Validation & Normalization per content kind
# ---------------------------------------------------------------------------

def validate_and_normalize_exercise(
    ex: dict[str, Any],
    valid_concept_ids: set[str],
    tables: dict[str, dict[str, Any]],
    existing_ex_ids: set[str],
    id_prefix: str,
) -> tuple[dict[str, Any], list[str]]:
    errors: list[str] = []
    if not isinstance(ex, dict):
        return {}, ["Übung ist kein JSON-Objekt."]

    ex = dict(ex)
    ex_id = (ex.get("id") or "").strip()
    if not ex_id or ex_id in existing_ex_ids:
        ex_id = next_unique_id(id_prefix, existing_ex_ids)
    else:
        existing_ex_ids.add(ex_id)
    ex["id"] = ex_id

    ex_type = ex.get("type")
    if ex_type not in VALID_EXERCISE_TYPES:
        errors.append(f"{ex_id}: Ungültiger type {ex_type!r}. Erlaubt: {sorted(VALID_EXERCISE_TYPES)}")
        return ex, errors

    concept_id = ex.get("conceptId")
    if concept_id not in valid_concept_ids:
        errors.append(
            f"{ex_id}: Unbekannte conceptId {concept_id!r}. Gültig in diesem Modul: {sorted(valid_concept_ids)}"
        )

    if not (ex.get("promptDe") or "").strip():
        errors.append(f"{ex_id}: promptDe fehlt.")
    if not (ex.get("explanationDe") or "").strip():
        errors.append(f"{ex_id}: explanationDe fehlt.")

    if ex_type == "CLOZE_MC":
        tpl = ex.get("sentenceTemplateEl") or ""
        if "___" not in tpl:
            errors.append(f"{ex_id}: CLOZE_MC benötigt '___' in sentenceTemplateEl.")
        opts = ex.get("options") or []
        idx = ex.get("correctOptionIndex")
        if not isinstance(opts, list) or len(opts) < 2:
            errors.append(f"{ex_id}: CLOZE_MC benötigt mindestens 2 options.")
        elif not isinstance(idx, int) or idx < 0 or idx >= len(opts):
            errors.append(f"{ex_id}: correctOptionIndex {idx!r} außerhalb von 0..{len(opts)-1}.")
        if not ex.get("speakText") and isinstance(opts, list) and isinstance(idx, int) and 0 <= idx < len(opts):
            ex["speakText"] = tpl.replace("___", opts[idx])

    elif ex_type == "SENTENCE_ORDER":
        tokens = ex.get("tokens") or []
        correct = ex.get("correctOrder") or []
        if not isinstance(tokens, list) or len(tokens) < 2:
            errors.append(f"{ex_id}: SENTENCE_ORDER benötigt mindestens 2 tokens.")
        if not isinstance(correct, list) or len(correct) < 2:
            errors.append(f"{ex_id}: SENTENCE_ORDER benötigt correctOrder.")
        elif any(tok not in tokens for tok in correct):
            errors.append(f"{ex_id}: Alle Wörter aus correctOrder müssen in tokens vorkommen.")
        ex.setdefault("alternativeOrders", [])
        if not ex.get("speakText") and correct:
            ex["speakText"] = " ".join(correct)

    elif ex_type == "TABLE_DRILL":
        tref = ex.get("tableRef")
        table = tables.get(tref) if isinstance(tref, str) else None
        if not table:
            errors.append(f"{ex_id}: Unbekannte tableRef {tref!r}. Verfügbar: {sorted(tables.keys())}")
        else:
            rows_by_id = {r["id"]: r for r in table.get("rows", [])}
            blanks = ex.get("blankCells") or []
            if not blanks:
                errors.append(f"{ex_id}: TABLE_DRILL benötigt mindestens eine Koordinate in blankCells.")
            for coord in blanks:
                rid = coord.get("rowId")
                cid = coord.get("colId")
                if rid not in rows_by_id:
                    errors.append(f"{ex_id}: rowId {rid!r} existiert nicht in {tref}.")
                elif cid not in rows_by_id[rid].get("cells", {}):
                    errors.append(f"{ex_id}: colId {cid!r} existiert nicht in {tref}:{rid}.")

    elif ex_type == "CONTRAST_CHOICE":
        choices = ex.get("choices") or []
        if not isinstance(choices, list) or len(choices) < 2:
            errors.append(f"{ex_id}: CONTRAST_CHOICE benötigt mindestens 2 choices.")
        elif sum(1 for c in choices if c.get("isCorrect") is True) != 1:
            errors.append(f"{ex_id}: CONTRAST_CHOICE benötigt genau eine Option mit isCorrect=true.")

    return ex, errors


def apply_import(
    kind: str,
    payload: Any,
    *,
    content_dir: Path = CONTENT_DIR,
    module_id: str | None = None,
    dry_run: bool = False,
    bump_version: bool = True,
) -> dict[str, Any]:
    state = load_repo_state(content_dir)
    manifest = state["manifest"]
    modules = state["modules"]
    tables = state["tables"]
    vocab_sets = state["vocab_sets"]
    glossary = state["glossary"]

    existing_ex_ids = {ex["id"] for m in modules.values() for ex in m.get("exercises", [])}
    existing_vocab_ids = {e["id"] for vs in vocab_sets.values() for e in vs.get("entries", [])}
    existing_glossary_ids = {e["id"] for e in glossary.get("entries", [])}

    writes: list[tuple[Path, Any]] = []
    summary: dict[str, Any] = {"kind": kind, "dryRun": dry_run, "changes": []}
    errors: list[str] = []

    if kind == "vocab":
        if not isinstance(payload, dict):
            raise ContentError("Vocab-Payload muss ein JSON-Objekt sein.")
        set_id = (payload.get("id") or "").strip()
        title = (payload.get("title") or "").strip()
        if not title:
            errors.append("title fehlt im Vokabel-Set.")
        if not set_id:
            set_id = f"vocset_{slugify(title)}"
        if not set_id.startswith("vocset_"):
            set_id = f"vocset_{slugify(set_id)}"

        raw_entries = payload.get("entries")
        if not isinstance(raw_entries, list) or not raw_entries:
            errors.append("entries muss eine nicht-leere Liste sein.")
            raw_entries = []

        short_tag = slugify(set_id.replace("vocset_", ""), max_len=8)
        normalized_entries: list[dict[str, Any]] = []
        seen_el_in_batch: set[str] = set()
        for i, entry in enumerate(raw_entries):
            if not isinstance(entry, dict):
                errors.append(f"Eintrag #{i+1} ist kein Objekt.")
                continue
            article = (entry.get("article") or "").strip() or None
            el = strip_duplicate_article((entry.get("el") or "").strip(), article)
            de = (entry.get("de") or "").strip()
            if not el:
                errors.append(f"Eintrag #{i+1}: 'el' fehlt.")
            if not de:
                errors.append(f"Eintrag #{i+1}: 'de' fehlt.")
            if el:
                el_key = el.lower()
                if el_key in seen_el_in_batch:
                    errors.append(f"Eintrag #{i+1}: Doppeltes griechisches Wort im Set ({el!r}).")
                seen_el_in_batch.add(el_key)

            errors.extend(check_text_hygiene(el, f"Eintrag #{i+1}.el", greek_field=True))
            errors.extend(check_text_hygiene(de, f"Eintrag #{i+1}.de"))
            errors.extend(check_text_hygiene(entry.get("extraForm"), f"Eintrag #{i+1}.extraForm", greek_field=True))
            errors.extend(check_text_hygiene(entry.get("exampleEl"), f"Eintrag #{i+1}.exampleEl", greek_field=True))
            errors.extend(check_text_hygiene(entry.get("exampleDe"), f"Eintrag #{i+1}.exampleDe"))

            eid = (entry.get("id") or "").strip()
            if not eid or eid in existing_vocab_ids:
                eid = next_unique_id(f"voc_{short_tag}", existing_vocab_ids)
            else:
                existing_vocab_ids.add(eid)
            norm = {
                "id": eid,
                "el": el,
                "article": article,
                "de": de,
                "partOfSpeech": (entry.get("partOfSpeech") or "Wort").strip(),
                "extraForm": entry.get("extraForm") or None,
                "exampleEl": entry.get("exampleEl") or None,
                "exampleDe": entry.get("exampleDe") or None,
            }
            if entry.get("audioRef"):
                norm["audioRef"] = entry["audioRef"]
            normalized_entries.append(norm)

        if errors:
            raise ContentError(errors)

        rel_path = f"vocab/{set_id}.json"
        target_path = content_dir / rel_path
        if set_id in vocab_sets:
            # Merge new entries into existing vocab set
            merged = dict(vocab_sets[set_id])
            merged["entries"] = list(merged.get("entries", [])) + normalized_entries
            writes.append((target_path, merged))
            summary["changes"].append(f"Erweitert: {rel_path} (+{len(normalized_entries)} Vokabeln)")
        else:
            new_set = {
                "schemaVersion": SCHEMA_VERSION,
                "id": set_id,
                "title": title,
                "subtitle": (payload.get("subtitle") or f"{len(normalized_entries)} Vokabeln zum Thema {title}").strip(),
                "entries": normalized_entries,
            }
            writes.append((target_path, new_set))
            manifest.setdefault("vocabSets", []).append({
                "id": set_id,
                "path": rel_path,
                "title": title,
            })
            summary["changes"].append(f"Neu: {rel_path} ({len(normalized_entries)} Vokabeln)")

    elif kind == "exercises":
        if isinstance(payload, list):
            target_mod_id = module_id
            raw_exercises = payload
        elif isinstance(payload, dict):
            target_mod_id = module_id or payload.get("moduleId")
            raw_exercises = payload.get("exercises")
            if raw_exercises is None and "type" in payload:
                raw_exercises = [payload]
        else:
            raise ContentError("Exercises-Payload muss ein JSON-Objekt oder eine JSON-Liste sein.")

        if not target_mod_id or target_mod_id not in modules:
            raise ContentError(
                f"Ungültige oder fehlende moduleId ({target_mod_id!r}). "
                f"Verfügbare Module: {sorted(modules.keys())}"
            )
        if not isinstance(raw_exercises, list) or not raw_exercises:
            raise ContentError("Keine Übungen im Feld 'exercises' gefunden.")

        mod = dict(modules[target_mod_id])
        valid_concepts = {c["id"] for c in mod.get("concepts", [])}
        id_prefix = f"ex_{slugify(target_mod_id.replace('mod_', ''), max_len=12)}"

        new_exercises = []
        for ex in raw_exercises:
            norm_ex, ex_errs = validate_and_normalize_exercise(
                ex, valid_concepts, tables, existing_ex_ids, id_prefix
            )
            errors.extend(ex_errs)
            new_exercises.append(norm_ex)

        if errors:
            raise ContentError(errors)

        mod["exercises"] = list(mod.get("exercises", [])) + new_exercises
        mod_entry = next(m for m in manifest["modules"] if m["id"] == target_mod_id)
        writes.append((content_dir / mod_entry["path"], mod))
        summary["changes"].append(
            f"Erweitert: {mod_entry['path']} (+{len(new_exercises)} Übungen: {[e['id'] for e in new_exercises]})"
        )

    elif kind == "glossary":
        if isinstance(payload, list):
            raw_entries = payload
        elif isinstance(payload, dict):
            raw_entries = payload.get("entries") if "entries" in payload else [payload]
        else:
            raise ContentError("Glossary-Payload muss ein Objekt oder eine Liste sein.")

        if not isinstance(raw_entries, list) or not raw_entries:
            raise ContentError("Keine Glossar-Einträge gefunden.")

        new_entries = []
        for i, item in enumerate(raw_entries):
            if not isinstance(item, dict):
                errors.append(f"Eintrag #{i+1} ist kein Objekt.")
                continue
            term = (item.get("term") or "").strip()
            label = (item.get("everydayLabel") or "").strip()
            expl = (item.get("explanationDe") or "").strip()
            if not term:
                errors.append(f"Eintrag #{i+1}: 'term' fehlt.")
            if not label:
                errors.append(f"Eintrag #{i+1}: 'everydayLabel' fehlt.")
            if not expl:
                errors.append(f"Eintrag #{i+1}: 'explanationDe' fehlt.")
            gid = (item.get("id") or "").strip()
            if not gid:
                gid = f"glos_{slugify(term)}"
            if gid in existing_glossary_ids:
                gid = next_unique_id(gid, existing_glossary_ids)
            else:
                existing_glossary_ids.add(gid)
            new_entries.append({
                "id": gid,
                "term": term,
                "everydayLabel": label,
                "explanationDe": expl,
                "exampleEl": item.get("exampleEl") or None,
                "exampleDe": item.get("exampleDe") or None,
            })

        if errors:
            raise ContentError(errors)

        updated_glossary = dict(glossary)
        updated_glossary["schemaVersion"] = SCHEMA_VERSION
        updated_glossary["entries"] = list(glossary.get("entries", [])) + new_entries
        writes.append((content_dir / "glossary.json", updated_glossary))
        summary["changes"].append(f"Erweitert: glossary.json (+{len(new_entries)} Begriffe)")

    elif kind == "table":
        if not isinstance(payload, dict):
            raise ContentError("Table-Payload muss ein JSON-Objekt sein.")
        tid = (payload.get("id") or "").strip()
        title = (payload.get("title") or "").strip()
        cat = (payload.get("category") or "").strip().upper()
        if not title:
            errors.append("title fehlt in der Tabelle.")
        if not tid:
            tid = f"tbl_{slugify(title)}"
        if not tid.startswith("tbl_"):
            tid = f"tbl_{slugify(tid)}"
        if tid in tables:
            errors.append(f"Tabelle {tid!r} existiert bereits (bestehende IDs nicht überschreiben).")
        if cat not in VALID_TABLE_CATEGORIES:
            errors.append(f"Ungültige category {cat!r}. Erlaubt: {sorted(VALID_TABLE_CATEGORIES)}")

        cols = payload.get("columns") or []
        rows = payload.get("rows") or []
        if not cols:
            errors.append("Tabelle benötigt mindestens 1 Spalte in 'columns'.")
        if not rows:
            errors.append("Tabelle benötigt mindestens 1 Zeile in 'rows'.")

        col_ids = {c.get("id") for c in cols if isinstance(c, dict)}
        for r in rows:
            if not isinstance(r, dict) or not r.get("id"):
                errors.append("Jede Tabellenzeile benötigt eine 'id'.")
                continue
            cells = r.get("cells") or {}
            for cid in cells:
                if cid not in col_ids:
                    errors.append(f"Zeile {r['id']}: unbekannte Spalten-ID {cid!r}.")

        if errors:
            raise ContentError(errors)

        tags = payload.get("tags") or [cat.lower(), slugify(title)]
        table_doc = {
            "schemaVersion": SCHEMA_VERSION,
            "id": tid,
            "category": cat,
            "title": title,
            "subtitle": payload.get("subtitle"),
            "lemma": payload.get("lemma"),
            "columns": cols,
            "rows": rows,
            "compactNotes": payload.get("compactNotes") or [],
            "deepDiveNotes": payload.get("deepDiveNotes") or [],
            "relatedConceptIds": payload.get("relatedConceptIds") or [],
        }
        rel_path = f"tables/{tid}.json"
        writes.append((content_dir / rel_path, table_doc))
        manifest.setdefault("tables", []).append({
            "id": tid,
            "path": rel_path,
            "category": cat,
            "title": title,
            "tags": tags,
        })
        summary["changes"].append(f"Neu: {rel_path} ({len(rows)} Zeilen × {len(cols)} Spalten)")

    elif kind == "module":
        if not isinstance(payload, dict):
            raise ContentError("Module-Payload muss ein JSON-Objekt sein.")
        mid = (payload.get("id") or "").strip()
        title = (payload.get("title") or "").strip()
        subtitle = (payload.get("subtitle") or "").strip()
        cat = (payload.get("category") or "").strip().upper()
        if not title:
            errors.append("title fehlt im Modul.")
        if not mid:
            mid = f"mod_{cat.lower() if cat in VALID_GRAMMAR_CATEGORIES else 'other'}_{len(modules) + 1:02d}"
        if mid in modules:
            errors.append(f"Modul {mid!r} existiert bereits. Zum Ergänzen von Übungen nutze 'import exercises'.")
        if cat not in VALID_GRAMMAR_CATEGORIES:
            errors.append(f"Ungültige category {cat!r}. Erlaubt: {sorted(VALID_GRAMMAR_CATEGORIES)}")

        concepts = payload.get("concepts") or []
        sections = payload.get("theorySections") or []
        raw_exercises = payload.get("exercises") or []
        if not concepts:
            errors.append("Modul benötigt mindestens 1 Eintrag in 'concepts'.")
        if not sections:
            errors.append("Modul benötigt mindestens 1 Abschnitt in 'theorySections'.")
        if not raw_exercises:
            errors.append("Modul benötigt mindestens 1 Übung in 'exercises'.")

        valid_concepts = {c["id"] for c in concepts if isinstance(c, dict) and c.get("id")}
        for sec in sections:
            for cid in sec.get("conceptIds", []):
                if cid not in valid_concepts:
                    errors.append(f"Section {sec.get('id')}: unbekannte conceptId {cid!r}.")
            for tref in sec.get("tableRefs", []):
                if tref not in tables:
                    errors.append(f"Section {sec.get('id')}: unbekannte tableRef {tref!r}.")

        id_prefix = f"ex_{slugify(mid.replace('mod_', ''), max_len=12)}"
        norm_exercises = []
        for ex in raw_exercises:
            norm_ex, ex_errs = validate_and_normalize_exercise(
                ex, valid_concepts, tables, existing_ex_ids, id_prefix
            )
            errors.extend(ex_errs)
            norm_exercises.append(norm_ex)

        if errors:
            raise ContentError(errors)

        order = int(payload.get("order") or (max((m.get("order", 0) for m in manifest["modules"]), default=0) + 1))
        est_min = int(payload.get("estimatedMinutes") or 8)
        prereqs = payload.get("recommendedPrerequisites") or []

        mod_doc: dict[str, Any] = {
            "schemaVersion": SCHEMA_VERSION,
            "id": mid,
            "category": cat,
            "title": title,
            "subtitle": subtitle,
            "concepts": concepts,
            "theorySections": sections,
            "exercises": norm_exercises,
        }
        if payload.get("dialogue"):
            mod_doc["dialogue"] = payload["dialogue"]

        rel_path = f"modules/{mid}.json"
        writes.append((content_dir / rel_path, mod_doc))
        manifest.setdefault("modules", []).append({
            "id": mid,
            "path": rel_path,
            "order": order,
            "category": cat,
            "title": title,
            "subtitle": subtitle,
            "estimatedMinutes": est_min,
            "recommendedPrerequisites": prereqs,
        })
        summary["changes"].append(
            f"Neu: {rel_path} ({len(sections)} Substories, {len(norm_exercises)} Übungen)"
        )
    else:
        raise ContentError(f"Unbekannter Inhaltstyp: {kind!r}")

    old_ver = manifest.get("contentVersion", "0.1.0")
    new_ver = bump_patch_version(old_ver) if bump_version else old_ver
    manifest["contentVersion"] = new_ver
    manifest["updatedAt"] = utc_now_iso()
    writes.append((content_dir / "manifest.json", manifest))

    summary["contentVersion"] = new_ver
    summary["previousContentVersion"] = old_ver

    if not dry_run:
        for path, doc in writes:
            write_json(path, doc)

    return summary


# ---------------------------------------------------------------------------
# Local LLM client (OpenAI-compatible: oMLX :8000, Ollama :11434, LM Studio :1234)
# ---------------------------------------------------------------------------

def resolve_api_url(provider: str, api_url: str | None) -> str:
    if api_url:
        return api_url.rstrip("/")
    env_url = os.environ.get("GREEK4GEEKS_LLM_URL")
    if env_url:
        return env_url.rstrip("/")
    return PROVIDER_URLS[provider]


def detect_default_model(api_url: str, api_key: str) -> str:
    req = urllib.request.Request(
        f"{api_url}/models",
        headers={"Authorization": f"Bearer {api_key}"},
    )
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            models = data.get("data") or []
            if models and isinstance(models[0], dict) and models[0].get("id"):
                return str(models[0]["id"])
    except Exception as exc:
        raise ContentError(
            f"Konnte kein Modell unter {api_url}/models abfragen ({exc}). "
            "Läuft der Server (z. B. oMLX auf Port 8000) oder gib --model an?"
        ) from exc
    raise ContentError(f"Keine geladenen Modelle unter {api_url}/models gefunden.")


def call_local_llm(
    api_url: str,
    model: str,
    api_key: str,
    messages: list[dict[str, str]],
    temperature: float = 0.4,
) -> str:
    body = json.dumps({
        "model": model,
        "messages": messages,
        "temperature": temperature,
    }).encode("utf-8")
    req = urllib.request.Request(
        f"{api_url}/chat/completions",
        data=body,
        headers={
            "Content-Type": "application/json",
            "Authorization": f"Bearer {api_key}",
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=180) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            return data["choices"][0]["message"]["content"]
    except urllib.error.URLError as exc:
        raise ContentError(f"Verbindung zur lokalen KI ({api_url}) fehlgeschlagen: {exc}") from exc


def build_generation_prompt(
    kind: str,
    topic: str,
    count: int,
    module_id: str | None,
    state: dict[str, Any],
) -> tuple[str, str]:
    system_prompt = (
        "Du bist ein präziser Didaktik-Autor für Neugriechisch (App 'greek4geeks', Zielsprache Deutsch → Neugriechisch). "
        "Antworte AUSSCHLIESSLICH mit einem gültigen JSON-Objekt ohne einleitenden Text. "
        "Regeln: Monotonisches Neugriechisch mit korrektem Tonos (ά, έ, ή, ί, ό, ύ, ώ) und Schluss-Sigma (ς); "
        "Erklärungen auf klarem Alltagsdeutsch; keine Gamification."
    )
    template = json.dumps(get_template(kind, module_id), ensure_ascii=False, indent=2)

    extra_context = ""
    if kind == "exercises":
        if not module_id or module_id not in state["modules"]:
            raise ContentError(
                f"Für 'generate exercises' bitte --module angeben. Verfügbar: {sorted(state['modules'].keys())}"
            )
        mod = state["modules"][module_id]
        concepts = [{"id": c["id"], "titleDe": c["titleDe"]} for c in mod.get("concepts", [])]
        extra_context = (
            f"\nZielmodul: {module_id} ({mod['title']})\n"
            f"Erlaubte conceptIds: {json.dumps(concepts, ensure_ascii=False)}\n"
            f"Verfügbare Tabellen-IDs: {sorted(state['tables'].keys())}\n"
        )
    elif kind == "vocab":
        existing_words = [
            e["el"] for vs in state["vocab_sets"].values() for e in vs.get("entries", [])
        ]
        extra_context = (
            f"\nErstelle genau {count} neue Vokabeln. Vermeide Duplikate zu bereits vorhandenen Wörtern: "
            f"{', '.join(existing_words[:60])}\n"
        )

    user_prompt = (
        f"Erstelle neuen Inhalt vom Typ '{kind}' zum Thema: «{topic}».\n"
        f"Gewünschte Anzahl Elemente (Einträge/Übungen): {count}.\n"
        f"{extra_context}\n"
        f"Halte dich exakt an diese JSON-Struktur:\n{template}"
    )
    return system_prompt, user_prompt


# ---------------------------------------------------------------------------
# Subcommand handlers
# ---------------------------------------------------------------------------

def cmd_inspect(args: argparse.Namespace) -> int:
    state = load_repo_state()
    manifest = state["manifest"]
    report = {
        "schemaVersion": manifest.get("schemaVersion"),
        "contentVersion": manifest.get("contentVersion"),
        "modules": [
            {
                "id": m["id"],
                "title": m["title"],
                "category": m["category"],
                "conceptIds": [c["id"] for c in state["modules"][m["id"]].get("concepts", [])],
                "exerciseCount": len(state["modules"][m["id"]].get("exercises", [])),
            }
            for m in manifest.get("modules", [])
        ],
        "tables": [
            {
                "id": t["id"],
                "title": t["title"],
                "category": t["category"],
                "columnIds": [c["id"] for c in state["tables"][t["id"]].get("columns", [])],
                "rowIds": [r["id"] for r in state["tables"][t["id"]].get("rows", [])],
            }
            for t in manifest.get("tables", [])
        ],
        "vocabSets": [
            {
                "id": v["id"],
                "title": v["title"],
                "entryCount": len(state["vocab_sets"][v["id"]].get("entries", [])),
            }
            for v in manifest.get("vocabSets", [])
        ],
        "glossaryIds": [e["id"] for e in state["glossary"].get("entries", [])],
    }

    if args.json:
        print(json.dumps(report, ensure_ascii=False, indent=2))
        return 0

    print(f"greek4geeks Content v{report['contentVersion']} (Schema {report['schemaVersion']})\n")
    print("Module:")
    for m in report["modules"]:
        print(f"  - {m['id']} [{m['category']}] ({m['exerciseCount']} Übungen) · {m['title']}")
        print(f"    conceptIds: {', '.join(m['conceptIds'])}")
    print("\nTabellen:")
    for t in report["tables"]:
        print(f"  - {t['id']} [{t['category']}] · {t['title']}")
        print(f"    cols={t['columnIds']} rows={t['rowIds'][:6]}{'...' if len(t['rowIds']) > 6 else ''}")
    print("\nVokabel-Sets:")
    for v in report["vocabSets"]:
        print(f"  - {v['id']} ({v['entryCount']} Wörter) · {v['title']}")
    print(f"\nGlossar: {len(report['glossaryIds'])} Einträge ({', '.join(report['glossaryIds'])})")
    return 0


def cmd_template(args: argparse.Namespace) -> int:
    print(json.dumps(get_template(args.kind, args.module), ensure_ascii=False, indent=2))
    return 0


def read_input_text(args: argparse.Namespace) -> str:
    if args.file:
        return Path(args.file).read_text(encoding="utf-8")
    if args.clipboard:
        res = subprocess.run(["pbpaste"], capture_output=True, text=True, check=True)
        return res.stdout
    if args.stdin or not sys.stdin.isatty():
        return sys.stdin.read()
    raise ContentError("Keine Eingabequelle angegeben. Nutze --file <pfad>, --stdin oder --clipboard.")


def run_post_hooks(args: argparse.Namespace, summary: dict[str, Any]) -> None:
    if args.dry_run:
        return
    if args.push:
        msg = args.commit_msg or f"content: add {summary['kind']} (v{summary['contentVersion']})"
        subprocess.run([str(ROOT_DIR / "scripts" / "push_content.sh"), msg], cwd=ROOT_DIR, check=True)
    elif args.test:
        subprocess.run([str(ROOT_DIR / "gradlew"), "testDebugUnitTest"], cwd=ROOT_DIR, check=True)


def print_result(summary: dict[str, Any], as_json: bool) -> None:
    if as_json:
        print(json.dumps({"ok": True, **summary}, ensure_ascii=False, indent=2))
        return
    mode = "DRY-RUN OK" if summary["dryRun"] else "Import erfolgreich"
    print(f"✅ {mode} (contentVersion: {summary['previousContentVersion']} → {summary['contentVersion']})")
    for line in summary["changes"]:
        print(f"   • {line}")


def cmd_import(args: argparse.Namespace) -> int:
    raw = read_input_text(args)
    payload = extract_json_payload(raw)
    summary = apply_import(
        args.kind,
        payload,
        module_id=args.module,
        dry_run=args.dry_run,
        bump_version=not args.no_bump,
    )
    run_post_hooks(args, summary)
    print_result(summary, args.json)
    return 0


def cmd_generate(args: argparse.Namespace) -> int:
    api_url = resolve_api_url(args.provider, args.api_url)
    api_key = os.environ.get("GREEK4GEEKS_LLM_API_KEY", "local")
    model = args.model or os.environ.get("GREEK4GEEKS_LLM_MODEL") or detect_default_model(api_url, api_key)

    state = load_repo_state()
    system_prompt, user_prompt = build_generation_prompt(
        args.kind, args.topic, args.count, args.module, state
    )
    messages = [
        {"role": "system", "content": system_prompt},
        {"role": "user", "content": user_prompt},
    ]

    if not args.json:
        print(f"🤖 Generiere '{args.kind}' über {api_url} (Modell: {model}) ...")

    last_errors: list[str] = []
    for attempt in range(1, args.retries + 2):
        reply = call_local_llm(api_url, model, api_key, messages)
        try:
            payload = extract_json_payload(reply)
            summary = apply_import(
                args.kind,
                payload,
                module_id=args.module,
                dry_run=args.dry_run,
                bump_version=not args.no_bump,
            )
            run_post_hooks(args, summary)
            print_result(summary, args.json)
            return 0
        except ContentError as exc:
            last_errors = exc.errors
            if attempt <= args.retries:
                if not args.json:
                    print(f"⚠️  Versuch {attempt} ungültig ({len(last_errors)} Fehler) – bitte lokale KI um Korrektur ...")
                messages.append({"role": "assistant", "content": reply})
                messages.append({
                    "role": "user",
                    "content": (
                        "Deine JSON-Ausgabe hatte folgende Validierungsfehler:\n- "
                        + "\n- ".join(last_errors)
                        + "\nBitte gib das korrigierte, vollständige JSON-Objekt ohne Zusatztext aus."
                    ),
                })

    raise ContentError(last_errors)


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="add_content.py",
        description="Sicherer Content-Importer & lokaler KI-Generator für greek4geeks.",
    )
    sub = parser.add_subparsers(dest="command", required=True)

    p_inspect = sub.add_parser("inspect", help="Listet vorhandene Module, Concept-IDs, Tabellen & Sets auf.")
    p_inspect.add_argument("--json", action="store_true", help="Maschinenlesbare JSON-Ausgabe.")
    p_inspect.set_defaults(func=cmd_inspect)

    p_tpl = sub.add_parser("template", help="Gibt eine gültige JSON-Vorlage für einen Inhaltstyp aus.")
    p_tpl.add_argument("kind", choices=["vocab", "exercises", "module", "table", "glossary"])
    p_tpl.add_argument("--module", help="Optionale Ziel-moduleId für exercises.")
    p_tpl.set_defaults(func=cmd_template)

    def add_common_write_flags(p: argparse.ArgumentParser) -> None:
        p.add_argument("--module", help="Ziel-Modul-ID (für exercises, z. B. mod_syntax_01).")
        p.add_argument("--dry-run", action="store_true", help="Nur validieren, nichts schreiben.")
        p.add_argument("--no-bump", action="store_true", help="contentVersion in manifest.json nicht erhöhen.")
        p.add_argument("--test", action="store_true", help="Anschließend ./gradlew testDebugUnitTest ausführen.")
        p.add_argument("--push", action="store_true", help="Anschließend per scripts/push_content.sh auf main pushen.")
        p.add_argument("--commit-msg", help="Optionale Commit-Nachricht für --push.")
        p.add_argument("--json", action="store_true", help="Maschinenlesbare JSON-Ausgabe.")

    p_imp = sub.add_parser("import", help="Importiert & validiert JSON (aus Datei, stdin oder Clipboard).")
    p_imp.add_argument("kind", choices=["vocab", "exercises", "module", "table", "glossary"])
    p_imp.add_argument("--file", help="Pfad zur JSON- oder Markdown-Datei.")
    p_imp.add_argument("--stdin", action="store_true", help="Von Standardeingabe lesen.")
    p_imp.add_argument("--clipboard", action="store_true", help="Aus macOS-Zwischenablage (pbpaste) lesen.")
    add_common_write_flags(p_imp)
    p_imp.set_defaults(func=cmd_import)

    p_gen = sub.add_parser("generate", help="Lässt eine lokale KI (oMLX/Ollama/LM Studio) Inhalte erzeugen & importiert sie.")
    p_gen.add_argument("kind", choices=["vocab", "exercises", "module", "table", "glossary"])
    p_gen.add_argument("topic", help="Thema auf Deutsch, z. B. 'Gesundheit & Apotheke'.")
    p_gen.add_argument("--count", type=int, default=15, help="Anzahl gewünschter Einträge/Übungen (Standard: 15).")
    p_gen.add_argument("--provider", choices=list(PROVIDER_URLS.keys()), default="omlx", help="Standard: omlx (Port 8000).")
    p_gen.add_argument("--api-url", help="Eigene OpenAI-kompatible Base-URL (überschreibt --provider).")
    p_gen.add_argument("--model", help="Modellname (sonst automatisch über /models erkannt).")
    p_gen.add_argument("--retries", type=int, default=2, help="Selbstkorrektur-Versuche bei Validierungsfehlern.")
    add_common_write_flags(p_gen)
    p_gen.set_defaults(func=cmd_generate)

    return parser


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    as_json = getattr(args, "json", False)
    try:
        return args.func(args)
    except ContentError as exc:
        if as_json:
            print(json.dumps({"ok": False, "errors": exc.errors}, ensure_ascii=False, indent=2))
        else:
            print("❌ Validierungs-/Importfehler:", file=sys.stderr)
            for err in exc.errors:
                print(f"   • {err}", file=sys.stderr)
        return 1
    except subprocess.CalledProcessError as exc:
        if as_json:
            print(json.dumps({"ok": False, "errors": [f"Befehl fehlgeschlagen (Exit {exc.returncode})"]}))
        else:
            print(f"❌ Nachgelagerter Befehl fehlgeschlagen (Exit {exc.returncode}).", file=sys.stderr)
        return exc.returncode or 1


if __name__ == "__main__":
    raise SystemExit(main())
