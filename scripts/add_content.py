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
from collections import Counter
import datetime as dt
import json
import os
import re
import subprocess
import sys
import unicodedata
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

try:
    import greek_lexicon  # noqa: E402
except ImportError:  # pragma: no cover - optional when run standalone without sibling file
    greek_lexicon = None  # type: ignore[assignment]

ROOT_DIR = SCRIPT_DIR.parent
CONTENT_DIR = ROOT_DIR / "app" / "src" / "main" / "assets" / "content"
MANIFEST_PATH = CONTENT_DIR / "manifest.json"
GLOSSARY_PATH = CONTENT_DIR / "glossary.json"

SCHEMA_VERSION = "0.1.0"
VALID_GRAMMAR_CATEGORIES = {"ASPECT", "PASSIVE", "CASES", "CLITICS", "SYNTAX", "OTHER"}
VALID_TABLE_CATEGORIES = {"VERBS", "NOUNS", "ADJECTIVES", "PRONOUNS", "ARTICLES", "ALPHABET", "OTHER"}
VALID_EXERCISE_TYPES = {"CLOZE_MC", "SENTENCE_ORDER", "TABLE_DRILL", "CONTRAST_CHOICE"}
VALID_GREEK_ARTICLES = {"ο", "η", "το", "οι", "τα"}
ARTICLELESS_POS = {"Verb", "Adjektiv", "Adverb", "Ausdruck", "Konjunktion", "Präposition"}
VALID_PARTS_OF_SPEECH = {
    "Nomen",
    "Verb",
    "Adjektiv",
    "Adverb",
    "Ausdruck",
    "Pronomen",
    "Präposition",
    "Konjunktion",
    "Zahlwort",
}
VOCAB_ENTRY_ALLOWED_KEYS = {
    "id",
    "el",
    "article",
    "de",
    "partOfSpeech",
    "extraForm",
    "exampleEl",
    "exampleDe",
    "audioRef",
}
GLOSSARY_ENTRY_ALLOWED_KEYS = {
    "id",
    "term",
    "everydayLabel",
    "explanationDe",
    "exampleEl",
    "exampleDe",
}
POS_ALIASES = {
    "substantiv": "Nomen",
    "noun": "Nomen",
    "verb": "Verb",
    "adjektiv": "Adjektiv",
    "adjective": "Adjektiv",
    "adverb": "Adverb",
    "ausdruck": "Ausdruck",
    "phrase": "Ausdruck",
    "pronomen": "Pronomen",
    "präposition": "Präposition",
    "konjunktion": "Konjunktion",
    "zahlwort": "Zahlwort",
}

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
GREEK_CHAR_RE = re.compile(r"[\u0370-\u03FF\u1F00-\u1FFF]")
LATIN_CHAR_RE = re.compile(r"[A-Za-zÀ-ÖØ-öø-ÿ]")
POLYTONIC_GREEK_RE = re.compile(r"[\u1F00-\u1FFF]")
GRAMMAR_MARKER_IN_DE_RE = re.compile(
    r"\b(?:Aorist|Konjunktiv|Genitiv|Plural|Präsens|Perfekt|Imperativ|Konj|Gen|Pl)\.?\s*:",
    re.IGNORECASE,
)
FINAL_SIGMA_ERR_RE = re.compile(r"[\u0370-\u03FF]σ(?=$|[\s.,;:!?()«»\"'/])")
GREEK_WORD_TOKEN_RE = re.compile(r"[\u0370-\u03FF\u1F00-\u1FFF]+")
LATIN_WORD_TOKEN_RE = re.compile(r"[A-Za-zÀ-ÖØ-öø-ÿ0-9]+")
MIN_EXAMPLE_WORDS = 3


def find_disallowed_script_chars(text: str) -> list[str]:
    """Return letters or script-specific marks outside Latin and Greek (strict whitelist)."""
    bad: list[str] = []
    for ch in text:
        cat = unicodedata.category(ch)
        if cat.startswith("L") or cat.startswith("M"):
            name = unicodedata.name(ch, "")
            if "LATIN" not in name and "GREEK" not in name and not name.startswith("COMBINING "):
                if ch not in bad:
                    bad.append(ch)
    return bad


def check_text_hygiene(value: Any, field_label: str, *, greek_field: bool = False) -> list[str]:
    """Detect LLM token artifacts, foreign scripts, mixed Greek+Latin, polytonic, and wrong final sigma."""
    if not isinstance(value, str) or not value:
        return []
    errs: list[str] = []
    if TOKEN_ARTIFACT_RE.search(value):
        errs.append(f"{field_label}: Enthält LLM-Token-Artefakt (<|...|>) in {value!r}.")
    disallowed = find_disallowed_script_chars(value)
    if disallowed:
        sample = "".join(disallowed[:6])
        errs.append(
            f"{field_label}: Enthält nicht erlaubte Fremdschriftzeichen ({sample!r}) in {value!r} "
            "(erlaubt sind ausschließlich Lateinisch und monotonisches Griechisch)."
        )
    if greek_field:
        if POLYTONIC_GREEK_RE.search(value):
            errs.append(
                f"{field_label}: Enthält polytonische Akzente in {value!r} (erlaubt ist nur monotonisches Neugriechisch)."
            )
        if FINAL_SIGMA_ERR_RE.search(value):
            errs.append(
                f"{field_label}: Falsches Wortende 'σ' statt Schluss-Sigma 'ς' in {value!r}."
            )
        for word in re.findall(r"[^\s.,;:!?()«»\"'/-]+", value):
            if GREEK_CHAR_RE.search(word) and LATIN_CHAR_RE.search(word):
                errs.append(
                    f"{field_label}: Gemischtes Griechisch+Latein im selben Wort ({word!r}) – Tippfehler/Halluzination."
                )
    return errs


def normalize_part_of_speech(raw: str | None) -> tuple[str | None, str | None]:
    """Normalize partOfSpeech to canonical German labels, returning (value, error)."""
    text = (raw or "").strip()
    if not text:
        return None, None
    if text in VALID_PARTS_OF_SPEECH or text.startswith("Verb ("):
        return text, None
    mapped = POS_ALIASES.get(text.casefold())
    if mapped:
        return mapped, None
    return None, (
        f"Ungültiges partOfSpeech {text!r}. Erlaubt: {sorted(VALID_PARTS_OF_SPEECH)}"
    )


def strip_leading_german_article(de: str, part_of_speech: str | None) -> str:
    """Remove leading 'der/die/das ' from German noun translations."""
    if part_of_speech != "Nomen":
        return de
    return re.sub(r"^(?:der|die|das)\s+(?=[A-ZÄÖÜ])", "", de, flags=re.IGNORECASE).strip()


LEADING_GREEK_ARTICLE_RE = re.compile(r"^(ο|η|το|οι|τα)\s+(.+)$", re.IGNORECASE)


def extract_leading_article(el: str) -> tuple[str | None, str]:
    """Split a leading Greek article ('ο/η/το/οι/τα ') from `el` if present."""
    match = LEADING_GREEK_ARTICLE_RE.match(el.strip())
    if not match:
        return None, el.strip()
    return match.group(1).lower(), match.group(2).strip()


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


def normalize_vocab_key(el: str, article: str | None = None) -> str:
    """Normalize a Greek vocabulary string for reliable duplicate comparison."""
    cleaned = strip_duplicate_article(el.strip(), article)
    if article is None:
        _, cleaned = extract_leading_article(cleaned)
    cleaned = re.sub(r"\s+", " ", cleaned).strip()
    return unicodedata.normalize("NFC", cleaned).casefold()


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


def _resolve_vocab_sets(
    vocab_sets: dict[str, dict[str, Any]],
) -> tuple[dict[str, tuple[str, dict[str, Any]]], dict[str, list[dict[str, Any]]]]:
    """Build canonical ID index and per-set resolved entry lists including sharedEntryIds."""
    canonical_by_id: dict[str, tuple[str, dict[str, Any]]] = {}
    for set_id, vs in vocab_sets.items():
        for entry in vs.get("entries", []):
            eid = (entry.get("id") or "").strip()
            if eid and eid not in canonical_by_id:
                canonical_by_id[eid] = (set_id, entry)

    resolved_by_set: dict[str, list[dict[str, Any]]] = {}
    for set_id, vs in vocab_sets.items():
        entries = list(vs.get("entries", []))
        seen_ids = {e.get("id") for e in entries if e.get("id")}
        for shared_id in vs.get("sharedEntryIds") or []:
            if shared_id in seen_ids:
                continue
            ref = canonical_by_id.get(shared_id)
            if ref is not None:
                seen_ids.add(shared_id)
                resolved_entry = dict(ref[1])
                resolved_by_set.setdefault(set_id, entries)
                entries.append(resolved_entry)
        resolved_by_set[set_id] = entries
    return canonical_by_id, resolved_by_set


def find_vocab_word_in_sets(word: str, content_dir: Path = CONTENT_DIR) -> list[str]:
    """Return '<set_id>:<entry_id>' (or '<set_id>:shared:<entry_id>') refs where a Greek word exists."""
    stripped = re.sub(r"^(?:ο|η|το|οι|τα)\s+", "", word.strip(), flags=re.IGNORECASE)
    target_key = normalize_vocab_key(stripped)
    if not target_key:
        return []
    vocab_sets = load_repo_state(content_dir)["vocab_sets"]
    canonical_by_id, _ = _resolve_vocab_sets(vocab_sets)
    hits: list[str] = []
    for set_id, vs in vocab_sets.items():
        for entry in vs.get("entries", []):
            ek = normalize_vocab_key(entry.get("el") or "", entry.get("article"))
            if ek == target_key:
                hits.append(f"{set_id}:{entry.get('id', '?')}")
        own_ids = {e.get("id") for e in vs.get("entries", []) if e.get("id")}
        for shared_id in vs.get("sharedEntryIds") or []:
            if shared_id in own_ids:
                continue
            ref = canonical_by_id.get(shared_id)
            if ref is None:
                continue
            ek = normalize_vocab_key(ref[1].get("el") or "", ref[1].get("article"))
            if ek == target_key:
                hits.append(f"{set_id}:shared:{shared_id}")
    return hits


def _pick_default_article(articles: list[str]) -> str | None:
    """Return a single default Greek article when unambiguous or common-gender ('ο'/'η')."""
    uniq = list(dict.fromkeys(a for a in articles if a in VALID_GREEK_ARTICLES))
    if len(uniq) == 1:
        return uniq[0]
    if set(uniq) == {"ο", "η"}:
        return "ο"
    return None


def classify_vocab_candidates(
    words: list[str],
    *,
    target_set_id: str | None = None,
    content_dir: Path = CONTENT_DIR,
    db_path: Path | None = None,
) -> dict[str, Any]:
    """Batch-check 1–10 Greek candidate words and split into validNew, linkable, and rejected."""
    if not isinstance(words, list) or not words or not all(isinstance(w, str) for w in words):
        raise ContentError("words muss eine nicht-leere Liste aus griechischen Wörtern sein.")

    clean_target = (target_set_id or "").strip() or None
    vocab_sets = load_repo_state(content_dir)["vocab_sets"]
    canonical_by_id, resolved_by_set = _resolve_vocab_sets(vocab_sets)

    in_target_keys: set[str] = set()
    if clean_target and clean_target in resolved_by_set:
        for entry in resolved_by_set[clean_target]:
            ek = normalize_vocab_key(entry.get("el") or "", entry.get("article"))
            if ek:
                in_target_keys.add(ek)

    other_sets_by_key: dict[str, list[dict[str, str]]] = {}
    for eid, (sid, entry) in canonical_by_id.items():
        if clean_target and sid == clean_target:
            continue
        ek = normalize_vocab_key(entry.get("el") or "", entry.get("article"))
        if ek:
            other_sets_by_key.setdefault(ek, []).append(
                {
                    "setId": sid,
                    "entryId": eid,
                    "el": entry.get("el") or "",
                    "de": entry.get("de") or "",
                }
            )

    valid_new: list[dict[str, Any]] = []
    linkable: list[dict[str, Any]] = []
    rejected: list[dict[str, Any]] = []
    seen_keys: set[str] = set()

    for raw_word in words:
        raw_clean = raw_word.strip()
        if not raw_clean:
            rejected.append({"word": raw_word, "reason": "Leerer Eintrag."})
            continue

        _, bare_word = extract_leading_article(raw_clean)
        hyg_errs = check_text_hygiene(bare_word, "word", greek_field=True)
        if hyg_errs:
            rejected.append({"word": raw_clean, "reason": "; ".join(hyg_errs)})
            continue

        key = normalize_vocab_key(bare_word)
        if key in seen_keys:
            rejected.append({"word": bare_word, "reason": "Doppelt in dieser Anfrage."})
            continue
        seen_keys.add(key)

        if clean_target and key in in_target_keys:
            rejected.append(
                {"word": bare_word, "reason": f"Existiert bereits im Ziel-Set {clean_target!r}."}
            )
            continue

        if key in other_sets_by_key:
            existing_refs = other_sets_by_key[key]
            linkable.append(
                {
                    "el": existing_refs[0]["el"],
                    "linkEntryId": existing_refs[0]["entryId"],
                    "existing": existing_refs,
                }
            )
            continue

        if greek_lexicon is None:
            raise ContentError("Lokales Wörterbuch nicht verfügbar.")
        res = greek_lexicon.lookup_word(bare_word, db_path=db_path)
        if not res.get("available"):
            raise ContentError(res.get("error") or "Lokales Wörterbuch nicht verfügbar.")

        if not res.get("found"):
            rej: dict[str, Any] = {
                "word": bare_word,
                "reason": "Nicht im Neugriechisch-Wörterbuch gefunden.",
            }
            if res.get("suggestions"):
                rej["suggestions"] = res["suggestions"]
            rejected.append(rej)
            continue

        matches = res.get("matches") or []
        best = next((m for m in matches if not m.get("isFormOf")), matches[0])
        item: dict[str, Any] = {
            "el": best["word"],
            "partOfSpeech": best["partOfSpeech"],
        }
        articles = best.get("articles") or []
        default_art = _pick_default_article(articles)
        if default_art:
            item["article"] = default_art
        elif articles:
            item["article"] = articles[0]
        if best.get("extraForm"):
            item["extraForm"] = best["extraForm"]
        if best.get("glosses"):
            item["glosses"] = best["glosses"]
        valid_new.append(item)

    return {
        "ok": True,
        "targetSetId": clean_target,
        "validNew": valid_new,
        "linkable": linkable,
        "rejected": rejected,
        "counts": {
            "requested": len(words),
            "validNew": len(valid_new),
            "linkable": len(linkable),
            "rejected": len(rejected),
            "replacementNeeded": len(rejected),
        },
    }


def _pos_counts(entries: list[dict[str, Any]]) -> dict[str, int]:
    counts = Counter((e.get("partOfSpeech") or "Wort") for e in entries)
    return dict(counts.most_common())


def build_content_overview(content_dir: Path = CONTENT_DIR) -> dict[str, Any]:
    """Build a compact, token-efficient summary of all content sets, modules, tables, and totals."""
    state = load_repo_state(content_dir)
    manifest = state["manifest"]
    canonical_by_id, resolved_by_set = _resolve_vocab_sets(state["vocab_sets"])
    modules_out = [
        {
            "id": m["id"],
            "title": m["title"],
            "category": m["category"],
            "conceptIds": [c["id"] for c in state["modules"][m["id"]].get("concepts", [])],
            "sectionCount": len(state["modules"][m["id"]].get("theorySections", [])),
            "exerciseCount": len(state["modules"][m["id"]].get("exercises", [])),
        }
        for m in manifest.get("modules", [])
    ]
    tables_out = [
        {
            "id": t["id"],
            "title": t["title"],
            "category": t["category"],
            "columnIds": [c["id"] for c in state["tables"][t["id"]].get("columns", [])],
            "rowIds": [r["id"] for r in state["tables"][t["id"]].get("rows", [])],
        }
        for t in manifest.get("tables", [])
    ]
    vocab_out = []
    for v in manifest.get("vocabSets", []):
        vs = state["vocab_sets"][v["id"]]
        entries = resolved_by_set.get(v["id"], vs.get("entries", []))
        shared_count = len(entries) - len(vs.get("entries", []))
        item_out: dict[str, Any] = {
            "id": v["id"],
            "title": v["title"],
            "subtitle": vs.get("subtitle"),
            "entryCount": len(entries),
            "posCounts": _pos_counts(entries),
        }
        if shared_count > 0:
            item_out["sharedCount"] = shared_count
        vocab_out.append(item_out)
    glossary_ids = [e["id"] for e in state["glossary"].get("entries", [])]
    return {
        "schemaVersion": manifest.get("schemaVersion"),
        "contentVersion": manifest.get("contentVersion"),
        "totals": {
            "modules": len(modules_out),
            "exercises": sum(m["exerciseCount"] for m in modules_out),
            "tables": len(tables_out),
            "vocabSets": len(vocab_out),
            "vocabEntries": len(canonical_by_id),
            "glossaryEntries": len(glossary_ids),
        },
        "modules": modules_out,
        "tables": tables_out,
        "vocabSets": vocab_out,
        "glossaryIds": glossary_ids,
    }


def get_vocab_set_overview(
    set_id: str,
    *,
    content_dir: Path = CONTENT_DIR,
    include_examples: bool = False,
) -> dict[str, Any]:
    """Return a compact summary of a vocab set (words list + 2 style samples) or full entries."""
    vocab_sets = load_repo_state(content_dir)["vocab_sets"]
    if set_id not in vocab_sets:
        raise ContentError(
            f"Unbekannte set_id {set_id!r}. Verfügbar: {sorted(vocab_sets.keys())}"
        )
    vs = vocab_sets[set_id]
    _, resolved_by_set = _resolve_vocab_sets(vocab_sets)
    entries = resolved_by_set.get(set_id, vs.get("entries", []))
    canonical_entries = vs.get("entries", [])
    shared_ids = list(vs.get("sharedEntryIds") or [])
    base: dict[str, Any] = {
        "id": set_id,
        "title": vs.get("title"),
        "subtitle": vs.get("subtitle"),
        "entryCount": len(entries),
        "posCounts": _pos_counts(entries),
    }
    if shared_ids:
        base["sharedEntryIds"] = shared_ids
    if include_examples:
        base["entries"] = entries
        return base
    base["words"] = [
        f"{e['article']} {e['el']} ({e['de']})" if e.get("article") else f"{e['el']} ({e['de']})"
        for e in entries
    ]
    base["sampleEntries"] = canonical_entries[-2:] if canonical_entries else entries[-2:]
    return base


def next_unique_id(prefix: str, existing: set[str], start: int = 1) -> str:
    n = start
    while True:
        candidate = f"{prefix}_{n:03d}"
        if candidate not in existing:
            existing.add(candidate)
            return candidate
        n += 1


def infer_id_prefix_and_start(
    existing_items: list[dict[str, Any]], fallback_prefix: str
) -> tuple[str, int]:
    """Infer the dominant '<prefix>_<NNN>' pattern and next sequence number for a collection."""
    counts: Counter[str] = Counter()
    max_nums: dict[str, int] = {}
    for entry in existing_items:
        eid = (entry.get("id") or "").strip()
        match = re.match(r"^(.+)_(\d+)$", eid)
        if not match:
            continue
        prefix, num = match.group(1), int(match.group(2))
        counts[prefix] += 1
        if num > max_nums.get(prefix, 0):
            max_nums[prefix] = num
    if counts:
        best_prefix = max(counts, key=lambda p: (counts[p], max_nums[p]))
        return best_prefix, max_nums[best_prefix] + 1
    return fallback_prefix, 1


def infer_vocab_id_prefix_and_start(
    existing_entries: list[dict[str, Any]], set_id: str
) -> tuple[str, int]:
    """Infer the dominant '<prefix>_<NNN>' pattern and next sequence number for a vocab set."""
    fallback = f"voc_{slugify(set_id.replace('vocset_', ''), max_len=8)}"
    return infer_id_prefix_and_start(existing_entries, fallback)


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

def _exercise_dedup_key(ex: dict[str, Any]) -> str:
    ex_type = ex.get("type") or ""
    if ex_type == "CLOZE_MC":
        core = ex.get("sentenceTemplateEl") or ""
    elif ex_type == "SENTENCE_ORDER":
        core = " ".join(ex.get("correctOrder") or []) or (ex.get("speakText") or "")
    elif ex_type == "TABLE_DRILL":
        blanks = sorted(
            f"{c.get('rowId')}:{c.get('colId')}" for c in (ex.get("blankCells") or []) if isinstance(c, dict)
        )
        core = f"{ex.get('tableRef') or ''}|{','.join(blanks)}"
    elif ex_type == "CONTRAST_CHOICE":
        core = ex.get("promptDe") or ""
    else:
        core = json.dumps(ex, sort_keys=True, ensure_ascii=False)
    return unicodedata.normalize("NFC", re.sub(r"\s+", " ", f"{ex_type}::{core}").strip()).casefold()


def validate_and_normalize_exercise(
    ex: dict[str, Any],
    valid_concept_ids: set[str],
    tables: dict[str, dict[str, Any]],
    existing_ex_ids: set[str],
    id_prefix: str,
    *,
    start: int = 1,
) -> tuple[dict[str, Any], list[str]]:
    errors: list[str] = []
    if not isinstance(ex, dict):
        return {}, ["Übung ist kein JSON-Objekt."]

    ex = dict(ex)
    ex_id = (ex.get("id") or "").strip()
    if not ex_id or ex_id in existing_ex_ids:
        ex_id = next_unique_id(id_prefix, existing_ex_ids, start=start)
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

    for field in ("promptDe", "explanationDe", "hintDe", "translationDe"):
        errors.extend(check_text_hygiene(ex.get(field), f"{ex_id}.{field}"))
    for field in ("sentenceTemplateEl", "speakText"):
        errors.extend(check_text_hygiene(ex.get(field), f"{ex_id}.{field}", greek_field=True))

    if ex_type == "CLOZE_MC":
        tpl = ex.get("sentenceTemplateEl") or ""
        if "___" not in tpl:
            errors.append(f"{ex_id}: CLOZE_MC benötigt '___' in sentenceTemplateEl.")
        opts = ex.get("options") or []
        for idx_opt, opt in enumerate(opts if isinstance(opts, list) else []):
            errors.extend(check_text_hygiene(opt, f"{ex_id}.options[{idx_opt}]", greek_field=True))
        idx = ex.get("correctOptionIndex")
        if not isinstance(opts, list) or len(opts) < 2:
            errors.append(f"{ex_id}: CLOZE_MC benötigt mindestens 2 options.")
        elif not isinstance(idx, int) or idx < 0 or idx >= len(opts):
            errors.append(f"{ex_id}: correctOptionIndex {idx!r} außerhalb von 0..{len(opts)-1}.")
        if not ex.get("speakText") and isinstance(opts, list) and isinstance(idx, int) and 0 <= idx < len(opts):
            ex["speakText"] = tpl.replace("___", opts[idx])

    elif ex_type == "SENTENCE_ORDER":
        tokens = ex.get("tokens") or []
        for idx_tok, tok in enumerate(tokens if isinstance(tokens, list) else []):
            errors.extend(check_text_hygiene(tok, f"{ex_id}.tokens[{idx_tok}]", greek_field=True))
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
    check_lexicon: bool = True,
    allow_unknown_words: bool = False,
    lexicon_db_path: Path | None = None,
    strict: bool = False,
    allow_cross_set_duplicate: bool = True,
    require_existing_set: bool = False,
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

        if require_existing_set:
            if not set_id or set_id not in vocab_sets:
                raise ContentError(
                    f"Unbekannte oder fehlende set_id ({set_id!r}). "
                    f"Verfügbare Sets: {sorted(vocab_sets.keys())}. "
                    "Setze create_new_set=true nur für ein wirklich neues Thema."
                )
            if not title:
                title = (vocab_sets[set_id].get("title") or "").strip()
        else:
            if not title:
                errors.append("title fehlt im Vokabel-Set.")
            if not set_id:
                set_id = f"vocset_{slugify(title)}"
            if not set_id.startswith("vocset_"):
                set_id = f"vocset_{slugify(set_id)}"

        if set_id not in vocab_sets and title:
            norm_title = unicodedata.normalize("NFC", re.sub(r"\s+", " ", title).strip()).casefold()
            for vid, vs in vocab_sets.items():
                existing_title = unicodedata.normalize(
                    "NFC", re.sub(r"\s+", " ", (vs.get("title") or "").strip())
                ).casefold()
                if existing_title and existing_title == norm_title:
                    errors.append(
                        f"Ein Vokabel-Set mit dem Titel {title!r} existiert bereits (set_id={vid!r}). "
                        f"Nutze set_id={vid!r}, um es zu erweitern."
                    )
                    break

        raw_entries = payload.get("entries")
        if not isinstance(raw_entries, list) or not raw_entries:
            errors.append("entries muss eine nicht-leere Liste sein.")
            raw_entries = []

        canonical_by_id, _ = _resolve_vocab_sets(vocab_sets)
        existing_el_in_target: dict[str, str] = {}
        if set_id in vocab_sets:
            for existing_entry in vocab_sets[set_id].get("entries", []):
                ek = normalize_vocab_key(
                    existing_entry.get("el") or "",
                    existing_entry.get("article"),
                )
                if ek and ek not in existing_el_in_target:
                    existing_el_in_target[ek] = existing_entry.get("id", "?")
            for shared_id in vocab_sets[set_id].get("sharedEntryIds") or []:
                ref = canonical_by_id.get(shared_id)
                if ref is None:
                    continue
                ek = normalize_vocab_key(ref[1].get("el") or "", ref[1].get("article"))
                if ek and ek not in existing_el_in_target:
                    existing_el_in_target[ek] = f"shared:{shared_id}"

        existing_el_other_sets: dict[str, list[str]] = {}
        for vid, vs in vocab_sets.items():
            if vid == set_id:
                continue
            for existing_entry in vs.get("entries", []):
                ek = normalize_vocab_key(
                    existing_entry.get("el") or "",
                    existing_entry.get("article"),
                )
                if ek:
                    existing_el_other_sets.setdefault(ek, []).append(
                        f"{vid}:{existing_entry.get('id', '?')}"
                    )

        id_prefix, next_start = infer_vocab_id_prefix_and_start(
            vocab_sets.get(set_id, {}).get("entries", []), set_id
        )
        normalized_entries: list[dict[str, Any]] = []
        seen_el_in_batch: set[str] = set()
        warnings: list[str] = []
        for i, entry in enumerate(raw_entries):
            if not isinstance(entry, dict):
                errors.append(f"Eintrag #{i+1} ist kein Objekt.")
                continue
            if strict:
                unknown_keys = sorted(set(entry.keys()) - VOCAB_ENTRY_ALLOWED_KEYS)
                if unknown_keys:
                    errors.append(
                        f"Eintrag #{i+1}: Unbekannte Felder {unknown_keys}. "
                        "Erlaubte Felder: el, de, partOfSpeech, article, extraForm, exampleEl, exampleDe."
                    )
            pos, pos_err = normalize_part_of_speech(entry.get("partOfSpeech"))
            if pos_err:
                errors.append(f"Eintrag #{i+1}: {pos_err}")

            article = (entry.get("article") or "").strip() or None
            if article is not None and article not in VALID_GREEK_ARTICLES:
                errors.append(
                    f"Eintrag #{i+1}: Ungültiger Artikel {article!r}. Erlaubt: {sorted(VALID_GREEK_ARTICLES)} oder null."
                )
            raw_el = (entry.get("el") or "").strip()
            if article is not None:
                el = strip_duplicate_article(raw_el, article)
            elif pos in (None, "Nomen"):
                leading_art, bare_el = extract_leading_article(raw_el)
                if leading_art is not None:
                    article = leading_art
                    el = bare_el
                else:
                    el = raw_el
            else:
                el = raw_el
            de = (entry.get("de") or "").strip()

            extra_form = (entry.get("extraForm") or "").strip() or None
            example_el = (entry.get("exampleEl") or "").strip() or None
            example_de = (entry.get("exampleDe") or "").strip() or None

            if not el:
                errors.append(f"Eintrag #{i+1}: 'el' fehlt.")
            if not de:
                errors.append(f"Eintrag #{i+1}: 'de' fehlt.")
            if el:
                el_key = normalize_vocab_key(el, article)
                if el_key in seen_el_in_batch:
                    errors.append(f"Eintrag #{i+1}: Doppeltes griechisches Wort im Batch ({el!r}).")
                elif el_key in existing_el_in_target:
                    errors.append(
                        f"Eintrag #{i+1}: Vokabel {el!r} existiert bereits im Set {set_id!r} "
                        f"(ID: {existing_el_in_target[el_key]}). Keine Dubletten erlaubt."
                    )
                elif el_key in existing_el_other_sets:
                    refs = ", ".join(existing_el_other_sets[el_key])
                    if not allow_cross_set_duplicate:
                        errors.append(
                            f"Eintrag #{i+1}: Vokabel {el!r} existiert bereits in anderem Set ({refs}). "
                            f"Wähle ein anderes Wort oder verlinke die bestehende ID mit link_vocab_entries(set_id={set_id!r}, entry_ids=[...])."
                        )
                    else:
                        warnings.append(
                            f"Eintrag #{i+1}: {el!r} existiert bereits in anderem Set ({refs})."
                        )
                seen_el_in_batch.add(el_key)

            # Lookup for optional POS inference & auto-fill of article / extraForm
            lex_lookup: dict[str, Any] | None = None
            if check_lexicon and el and greek_lexicon is not None:
                res_l = greek_lexicon.lookup_word(el, db_path=lexicon_db_path)
                if res_l.get("available") and res_l.get("found"):
                    lex_lookup = res_l

            if pos is None and lex_lookup:
                lemma_matches = [m for m in lex_lookup["matches"] if not m.get("isFormOf")] or lex_lookup["matches"]
                pos_candidates = list(dict.fromkeys(m["partOfSpeech"] for m in lemma_matches if m.get("partOfSpeech") in VALID_PARTS_OF_SPEECH))
                if len(pos_candidates) == 1:
                    pos = pos_candidates[0]
                elif pos_candidates and not strict:
                    pos = pos_candidates[0]

            if pos is None:
                if strict:
                    errors.append(
                        f"Eintrag #{i+1}: partOfSpeech fehlt. Erlaubt: {sorted(VALID_PARTS_OF_SPEECH)}."
                    )
                    pos = "Nomen"
                else:
                    pos = "Wort"

            if lex_lookup:
                matching_pos = [
                    m for m in lex_lookup["matches"]
                    if m.get("partOfSpeech") == pos and not m.get("isFormOf")
                ] or [m for m in lex_lookup["matches"] if m.get("partOfSpeech") == pos]
                if pos == "Nomen" and article is None:
                    art_cands = list(dict.fromkeys(a for m in matching_pos for a in m.get("articles", [])))
                    auto_art = _pick_default_article(art_cands)
                    if auto_art is not None:
                        article = auto_art
                lex_extra_form = next(
                    (m["extraForm"] for m in matching_pos if m.get("extraForm")),
                    None,
                )
                if lex_extra_form and (strict or extra_form is None):
                    extra_form = lex_extra_form

            if article is not None:
                el = strip_duplicate_article(el, article)

            if pos == "Nomen" and article is None and strict:
                errors.append(f"Eintrag #{i+1}: 'article' ('ο'/'η'/'το') fehlt für Nomen {el!r}.")
            elif pos in ARTICLELESS_POS and article is not None:
                errors.append(
                    f"Eintrag #{i+1}: 'article' muss bei {pos} null/leer sein (erhalten: {article!r})."
                )

            de = strip_leading_german_article(de, pos)

            if strict:
                if de and (GREEK_CHAR_RE.search(de) or GRAMMAR_MARKER_IN_DE_RE.search(de)):
                    errors.append(
                        f"Eintrag #{i+1}: 'de' darf nur die deutsche Übersetzung enthalten – "
                        "keine griechischen Wörter oder Grammatikformen (diese gehören in 'extraForm')."
                    )
                el_words = GREEK_WORD_TOKEN_RE.findall(example_el or "")
                if (
                    not example_el
                    or len(el_words) < MIN_EXAMPLE_WORDS
                    or normalize_vocab_key(re.sub(r"[^\w\s]", "", example_el)) == normalize_vocab_key(el)
                ):
                    errors.append(
                        f"Eintrag #{i+1}: Gültiger griechischer Beispielsatz 'exampleEl' mit mindestens "
                        f"{MIN_EXAMPLE_WORDS} Wörtern erforderlich."
                    )
                de_words = LATIN_WORD_TOKEN_RE.findall(example_de or "")
                if not example_de or len(de_words) < MIN_EXAMPLE_WORDS:
                    errors.append(
                        f"Eintrag #{i+1}: Deutsche Übersetzung 'exampleDe' mit mindestens "
                        f"{MIN_EXAMPLE_WORDS} Wörtern erforderlich."
                    )
                if pos in {"Nomen", "Verb", "Adjektiv"} and not extra_form:
                    errors.append(
                        f"Eintrag #{i+1}: 'extraForm' (z. B. Genitiv/Plural, Aorist/Konjunktiv oder Adjektiv-Formen) erforderlich."
                    )

            errors.extend(check_text_hygiene(el, f"Eintrag #{i+1}.el", greek_field=True))
            errors.extend(check_text_hygiene(de, f"Eintrag #{i+1}.de"))
            errors.extend(check_text_hygiene(extra_form, f"Eintrag #{i+1}.extraForm", greek_field=True))
            errors.extend(check_text_hygiene(example_el, f"Eintrag #{i+1}.exampleEl", greek_field=True))
            errors.extend(check_text_hygiene(example_de, f"Eintrag #{i+1}.exampleDe"))

            if check_lexicon and el and greek_lexicon is not None:
                lex_errs, lex_warns = greek_lexicon.validate_vocab_entry(
                    el,
                    article,
                    part_of_speech=pos,
                    db_path=lexicon_db_path,
                    allow_unknown_words=allow_unknown_words,
                )
                errors.extend(f"Eintrag #{i+1}: {msg}" for msg in lex_errs)
                warnings.extend(f"Eintrag #{i+1}: {msg}" for msg in lex_warns)

            eid = (entry.get("id") or "").strip()
            if not eid or eid in existing_vocab_ids:
                eid = next_unique_id(id_prefix, existing_vocab_ids, start=next_start)
            else:
                existing_vocab_ids.add(eid)
            norm = {
                "id": eid,
                "el": el,
                "article": article,
                "de": de,
                "partOfSpeech": pos,
                "extraForm": extra_form,
                "exampleEl": example_el,
                "exampleDe": example_de,
            }
            if entry.get("audioRef"):
                norm["audioRef"] = entry["audioRef"]
            normalized_entries.append(norm)

        if errors:
            raise ContentError(errors)

        if warnings:
            summary["warnings"] = warnings
        summary["createdEntries"] = normalized_entries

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
        fallback_ex_prefix = f"ex_{slugify(target_mod_id.replace('mod_', ''), max_len=12)}"
        id_prefix, next_ex_start = infer_id_prefix_and_start(mod.get("exercises", []), fallback_ex_prefix)

        existing_ex_keys = {_exercise_dedup_key(ex) for ex in mod.get("exercises", []) if isinstance(ex, dict)}
        seen_ex_in_batch: set[str] = set()

        new_exercises = []
        for idx_ex, ex in enumerate(raw_exercises):
            norm_ex, ex_errs = validate_and_normalize_exercise(
                ex, valid_concepts, tables, existing_ex_ids, id_prefix, start=next_ex_start
            )
            errors.extend(ex_errs)
            if isinstance(ex, dict):
                ex_key = _exercise_dedup_key(norm_ex)
                if ex_key in existing_ex_keys or ex_key in seen_ex_in_batch:
                    errors.append(f"Übung #{idx_ex+1}: Doppelte Übung im Modul {target_mod_id!r}.")
                seen_ex_in_batch.add(ex_key)
            new_exercises.append(norm_ex)

        if errors:
            raise ContentError(errors)

        mod["exercises"] = list(mod.get("exercises", [])) + new_exercises
        mod_entry = next(m for m in manifest["modules"] if m["id"] == target_mod_id)
        writes.append((content_dir / mod_entry["path"], mod))
        created_ex_ids = [e["id"] for e in new_exercises]
        summary["createdIds"] = created_ex_ids
        summary["changes"].append(
            f"Erweitert: {mod_entry['path']} (+{len(new_exercises)} Übungen: {created_ex_ids})"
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

        existing_terms = {
            unicodedata.normalize("NFC", re.sub(r"\s+", " ", (e.get("term") or "").strip())).casefold(): e.get("id", "?")
            for e in glossary.get("entries", [])
            if e.get("term")
        }
        seen_terms_in_batch: set[str] = set()

        new_entries = []
        for i, item in enumerate(raw_entries):
            if not isinstance(item, dict):
                errors.append(f"Eintrag #{i+1} ist kein Objekt.")
                continue
            if strict:
                unknown_keys = sorted(set(item.keys()) - GLOSSARY_ENTRY_ALLOWED_KEYS)
                if unknown_keys:
                    errors.append(
                        f"Eintrag #{i+1}: Unbekannte Felder {unknown_keys}. "
                        "Erlaubte Felder: term, everydayLabel, explanationDe, exampleEl, exampleDe."
                    )
            term = (item.get("term") or "").strip()
            label = (item.get("everydayLabel") or "").strip()
            expl = (item.get("explanationDe") or "").strip()
            ex_el = (item.get("exampleEl") or "").strip() or None
            ex_de = (item.get("exampleDe") or "").strip() or None
            if not term:
                errors.append(f"Eintrag #{i+1}: 'term' fehlt.")
            else:
                term_key = unicodedata.normalize("NFC", re.sub(r"\s+", " ", term)).casefold()
                if term_key in seen_terms_in_batch:
                    errors.append(f"Eintrag #{i+1}: Doppelter Glossar-Begriff im Batch ({term!r}).")
                elif term_key in existing_terms:
                    errors.append(
                        f"Eintrag #{i+1}: Begriff {term!r} existiert bereits im Glossar "
                        f"(ID: {existing_terms[term_key]})."
                    )
                seen_terms_in_batch.add(term_key)
            if not label:
                errors.append(f"Eintrag #{i+1}: 'everydayLabel' fehlt.")
            if not expl:
                errors.append(f"Eintrag #{i+1}: 'explanationDe' fehlt.")
            errors.extend(check_text_hygiene(term, f"Eintrag #{i+1}.term"))
            errors.extend(check_text_hygiene(label, f"Eintrag #{i+1}.everydayLabel"))
            errors.extend(check_text_hygiene(expl, f"Eintrag #{i+1}.explanationDe"))
            errors.extend(check_text_hygiene(ex_el, f"Eintrag #{i+1}.exampleEl", greek_field=True))
            errors.extend(check_text_hygiene(ex_de, f"Eintrag #{i+1}.exampleDe"))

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
                "exampleEl": ex_el,
                "exampleDe": ex_de,
            })

        if errors:
            raise ContentError(errors)

        updated_glossary = dict(glossary)
        updated_glossary["schemaVersion"] = SCHEMA_VERSION
        updated_glossary["entries"] = list(glossary.get("entries", [])) + new_entries
        writes.append((content_dir / "glossary.json", updated_glossary))
        summary["createdIds"] = [e["id"] for e in new_entries]
        summary["changes"].append(f"Erweitert: glossary.json (+{len(new_entries)} Begriffe)")

    elif kind == "table":
        if not isinstance(payload, dict):
            raise ContentError("Table-Payload muss ein JSON-Objekt sein.")
        tid = (payload.get("id") or "").strip()
        title = (payload.get("title") or "").strip()
        cat = (payload.get("category") or "").strip().upper()
        if not title:
            errors.append("title fehlt in der Tabelle.")
        else:
            norm_title = unicodedata.normalize("NFC", re.sub(r"\s+", " ", title)).casefold()
            for existing_tid, existing_tbl in tables.items():
                et = unicodedata.normalize("NFC", re.sub(r"\s+", " ", (existing_tbl.get("title") or "").strip())).casefold()
                if et and et == norm_title:
                    errors.append(f"Eine Tabelle mit Titel {title!r} existiert bereits (ID: {existing_tid!r}).")
                    break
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

        errors.extend(check_text_hygiene(title, "table.title"))
        errors.extend(check_text_hygiene(payload.get("subtitle"), "table.subtitle"))
        errors.extend(check_text_hygiene(payload.get("lemma"), "table.lemma"))
        for note in payload.get("compactNotes") or []:
            errors.extend(check_text_hygiene(note, "table.compactNotes"))
        for note in payload.get("deepDiveNotes") or []:
            errors.extend(check_text_hygiene(note, "table.deepDiveNotes"))

        col_ids = {c.get("id") for c in cols if isinstance(c, dict)}
        for r in rows:
            if not isinstance(r, dict) or not r.get("id"):
                errors.append("Jede Tabellenzeile benötigt eine 'id'.")
                continue
            cells = r.get("cells") or {}
            for cid, cell in cells.items():
                if cid not in col_ids:
                    errors.append(f"Zeile {r['id']}: unbekannte Spalten-ID {cid!r}.")
                elif isinstance(cell, dict):
                    errors.extend(check_text_hygiene(cell.get("text"), f"table.{r['id']}.{cid}.text", greek_field=True))
                    errors.extend(check_text_hygiene(cell.get("textDe"), f"table.{r['id']}.{cid}.textDe"))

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
        summary["createdIds"] = [tid]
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
        else:
            norm_title = unicodedata.normalize("NFC", re.sub(r"\s+", " ", title)).casefold()
            for existing_mid, existing_mod in modules.items():
                em = unicodedata.normalize("NFC", re.sub(r"\s+", " ", (existing_mod.get("title") or "").strip())).casefold()
                if em and em == norm_title:
                    errors.append(f"Ein Modul mit Titel {title!r} existiert bereits (ID: {existing_mid!r}).")
                    break
        if not mid:
            mid = f"mod_{cat.lower() if cat in VALID_GRAMMAR_CATEGORIES else 'other'}_{len(modules) + 1:02d}"
        if mid in modules:
            errors.append(f"Modul {mid!r} existiert bereits. Zum Ergänzen von Übungen nutze 'import exercises'.")
        if cat not in VALID_GRAMMAR_CATEGORIES:
            errors.append(f"Ungültige category {cat!r}. Erlaubt: {sorted(VALID_GRAMMAR_CATEGORIES)}")

        errors.extend(check_text_hygiene(title, "module.title"))
        errors.extend(check_text_hygiene(subtitle, "module.subtitle"))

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
            for ex_item in sec.get("examples", []) if isinstance(sec, dict) else []:
                if isinstance(ex_item, dict):
                    errors.extend(check_text_hygiene(ex_item.get("el"), f"Section {sec.get('id')}.example.el", greek_field=True))
                    errors.extend(check_text_hygiene(ex_item.get("de"), f"Section {sec.get('id')}.example.de"))

        dlg = payload.get("dialogue")
        if isinstance(dlg, dict):
            for line in dlg.get("lines") or []:
                if isinstance(line, dict):
                    errors.extend(check_text_hygiene(line.get("el"), "module.dialogue.el", greek_field=True))
                    errors.extend(check_text_hygiene(line.get("de"), "module.dialogue.de"))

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
        if dlg:
            mod_doc["dialogue"] = dlg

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
        summary["createdIds"] = [mid]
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


def link_vocab_entries(
    set_id: str,
    entry_ids: list[str],
    *,
    content_dir: Path = CONTENT_DIR,
    dry_run: bool = False,
    bump_version: bool = True,
) -> dict[str, Any]:
    """Link existing canonical vocab entry IDs from other sets via sharedEntryIds."""
    state = load_repo_state(content_dir)
    manifest = state["manifest"]
    vocab_sets = state["vocab_sets"]

    clean_set_id = (set_id or "").strip()
    if not clean_set_id or clean_set_id not in vocab_sets:
        raise ContentError(
            f"Unbekannte oder fehlende set_id ({clean_set_id!r}). "
            f"Verfügbare Sets: {sorted(vocab_sets.keys())}."
        )
    if not isinstance(entry_ids, list) or not entry_ids:
        raise ContentError("entry_ids muss eine nicht-leere Liste von Eintrags-IDs sein.")

    canonical_by_id, _ = _resolve_vocab_sets(vocab_sets)
    target_set = dict(vocab_sets[clean_set_id])
    own_entries = list(target_set.get("entries", []))
    own_ids = {e.get("id") for e in own_entries if e.get("id")}
    existing_shared = list(target_set.get("sharedEntryIds") or [])
    existing_shared_set = set(existing_shared)

    existing_el_keys: set[str] = set()
    for e in own_entries:
        ek = normalize_vocab_key(e.get("el") or "", e.get("article"))
        if ek:
            existing_el_keys.add(ek)
    for sid in existing_shared:
        ref = canonical_by_id.get(sid)
        if ref is not None:
            ek = normalize_vocab_key(ref[1].get("el") or "", ref[1].get("article"))
            if ek:
                existing_el_keys.add(ek)

    errors: list[str] = []
    linked_ids: list[str] = []
    linked_words: list[str] = []
    seen_batch_ids: set[str] = set()
    seen_batch_el_keys: set[str] = set()

    for idx, raw_id in enumerate(entry_ids):
        if not isinstance(raw_id, str) or not raw_id.strip():
            errors.append(f"ID #{idx+1}: Ungültige oder leere Eintrags-ID.")
            continue
        eid = raw_id.strip()
        if eid in seen_batch_ids:
            errors.append(f"ID #{idx+1}: Doppelte ID im Batch ({eid!r}).")
            continue
        seen_batch_ids.add(eid)

        if eid not in canonical_by_id:
            errors.append(f"ID #{idx+1}: Unbekannte Eintrags-ID {eid!r}.")
            continue
        if eid in own_ids:
            errors.append(f"ID #{idx+1}: {eid!r} gehört bereits direkt zum Set {clean_set_id!r}.")
            continue
        if eid in existing_shared_set:
            errors.append(f"ID #{idx+1}: {eid!r} ist bereits in {clean_set_id!r} verlinkt.")
            continue

        _, ref_entry = canonical_by_id[eid]
        ek = normalize_vocab_key(ref_entry.get("el") or "", ref_entry.get("article"))
        if ek and (ek in existing_el_keys or ek in seen_batch_el_keys):
            errors.append(
                f"ID #{idx+1}: Wort {ref_entry.get('el')!r} ({eid}) existiert bereits im Set {clean_set_id!r}."
            )
            continue
        if ek:
            seen_batch_el_keys.add(ek)

        linked_ids.append(eid)
        label = (
            f"{ref_entry['article']} {ref_entry['el']} ({eid})"
            if ref_entry.get("article")
            else f"{ref_entry['el']} ({eid})"
        )
        linked_words.append(label)

    if errors:
        raise ContentError(errors)

    target_set["sharedEntryIds"] = existing_shared + linked_ids
    old_ver = manifest.get("contentVersion", "0.1.0")
    new_ver = bump_patch_version(old_ver) if bump_version else old_ver
    manifest["contentVersion"] = new_ver
    manifest["updatedAt"] = utc_now_iso()

    rel_path = next(
        (v["path"] for v in manifest.get("vocabSets", []) if v.get("id") == clean_set_id),
        f"vocab/{clean_set_id}.json",
    )
    if not dry_run:
        write_json(content_dir / rel_path, target_set)
        write_json(content_dir / "manifest.json", manifest)

    return {
        "kind": "vocab_link",
        "dryRun": dry_run,
        "setId": clean_set_id,
        "linkedIds": linked_ids,
        "linkedWords": linked_words,
        "contentVersion": new_ver,
        "previousContentVersion": old_ver,
        "changes": [f"Verlinkt in {rel_path} (+{len(linked_ids)} sharedEntryIds)"],
    }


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
