#!/usr/bin/env python3
"""
greek4geeks – Local Kaikki.org Modern Greek SQLite Lexicon & Validator

Builds a compact SQLite lexicon from Kaikki.org's Greek Wiktionary extract
(https://kaikki.org/dictionary/Greek/kaikki.org-dictionary-Greek.jsonl.gz)
and provides:
  1. Compact `lookup_word()` for the MCP tool `lookup_greek_word` (~40-80 tokens).
  2. Automatic `validate_vocab_entry()` for `add_content.py` to catch wrong
     articles/genders, missing/wrong Tonos, and hallucinated words.
"""

from __future__ import annotations

import argparse
import datetime as dt
import gzip
import io
import json
import os
import re
import sqlite3
import sys
import unicodedata
import urllib.request
from pathlib import Path
from typing import Any

KAIKKI_GREEK_URL = "https://kaikki.org/dictionary/Greek/kaikki.org-dictionary-Greek.jsonl.gz"
KAIKKI_EL_EXTRACT_URL = "https://kaikki.org/dictionary/downloads/el/el-extract.jsonl.gz"
DEFAULT_DB_PATH = Path.home() / ".cache" / "greek4geeks" / "greek_lexicon.sqlite3"

POS_DE_MAP = {
    "noun": "Nomen",
    "verb": "Verb",
    "adj": "Adjektiv",
    "adv": "Adverb",
    "phrase": "Ausdruck",
    "intj": "Ausdruck",
    "proverb": "Ausdruck",
    "pron": "Pronomen",
    "prep": "Präposition",
    "conj": "Konjunktion",
    "num": "Zahlwort",
    "name": "Eigenname",
    "article": "Artikel",
    "particle": "Partikel",
}

GENDER_TO_ARTICLES = {
    "m": ["ο"],
    "f": ["η"],
    "n": ["το"],
    "m-p": ["οι"],
    "f-p": ["οι"],
    "n-p": ["τα"],
    "mf": ["ο", "η"],
    "m/f": ["ο", "η"],
    "m-f": ["ο", "η"],
}

LOW_PRIORITY_TAGS = frozenset(
    {"rare", "archaic", "katharevousa", "dated", "obsolete", "poetic", "dialectal", "colloquial"}
)
GREEK_WORD_RE = re.compile(r"^[\u0370-\u03FF\u1F00-\u1FFF]+$")
ARTICLE_PREFIX_RE = re.compile(r"^(?:ο|η|το|οι|τα)\s+", flags=re.IGNORECASE)
EXPANSION_GENDER_RE = re.compile(
    r"\)\s+(m pl|f pl|n pl|m-p|f-p|n-p|m,\s*f|mf|m|f|n)(?=\s|\(|$)"
)


def get_db_path(db_path: Path | None = None) -> Path:
    if db_path is not None:
        return Path(db_path)
    env_path = os.environ.get("GREEK4GEEKS_LEXICON_DB")
    if env_path:
        return Path(env_path).expanduser()
    return DEFAULT_DB_PATH


def normalize_key(word: str) -> str:
    cleaned = ARTICLE_PREFIX_RE.sub("", unicodedata.normalize("NFC", word.strip()))
    cleaned = re.sub(r"\s+", " ", cleaned).strip()
    return cleaned.casefold()


def strip_greek_accents(word: str) -> str:
    key = normalize_key(word)
    decomposed = unicodedata.normalize("NFD", key)
    stripped = "".join(ch for ch in decomposed if unicodedata.category(ch) != "Mn")
    return unicodedata.normalize("NFC", stripped).replace("ς", "σ")


def _extract_articles(rec: dict[str, Any], *, is_form_of: int = 0) -> list[str]:
    articles: list[str] = []

    def add_code(code: str | None) -> None:
        if not code:
            return
        mapped = GENDER_TO_ARTICLES.get(code.strip().lower())
        if mapped:
            for art in mapped:
                if art not in articles:
                    articles.append(art)

    for ht in rec.get("head_templates") or []:
        if not isinstance(ht, dict):
            continue
        args = ht.get("args") or {}
        if isinstance(args, dict):
            for key in ("g", "g2", "g3"):
                add_code(args.get(key))
            if ht.get("name") == "el-noun":
                add_code(args.get("1"))
        expansion = ht.get("expansion") or ""
        if expansion and not articles:
            for match in EXPANSION_GENDER_RE.findall(expansion):
                code = match.replace(" pl", "-p").replace(", ", "").replace(" ", "")
                add_code(code)

    if not articles:
        for entry in rec.get("forms") or []:
            if not isinstance(entry, dict) or entry.get("source") != "header":
                continue
            tags = set(entry.get("tags") or [])
            is_pl = "plural" in tags and "singular" not in tags
            if "masculine" in tags:
                add_code("m-p" if is_pl else "m")
            if "feminine" in tags:
                add_code("f-p" if is_pl else "f")
            if "neuter" in tags:
                add_code("n-p" if is_pl else "n")

    if is_form_of and articles:
        senses = rec.get("senses") or []
        sense_tags = {
            t
            for s in senses
            if isinstance(s, dict)
            for t in (s.get("tags") or [])
        }
        if "plural" in sense_tags and "singular" not in sense_tags:
            plural_map = {"ο": "οι", "η": "οι", "το": "τα"}
            articles = list(dict.fromkeys(plural_map.get(a, a) for a in articles))

    return articles


def _pick_form(
    forms: list[dict[str, Any]],
    required_tags: set[str],
    *,
    forbidden_tags: set[str] | None = None,
) -> str | None:
    best: tuple[int, str] | None = None
    for entry in forms:
        if not isinstance(entry, dict):
            continue
        form_text = (entry.get("form") or "").strip()
        if not form_text or form_text == "-" or form_text.startswith("{"):
            continue
        tags = set(entry.get("tags") or [])
        if "romanization" in tags or "table-tags" in tags or "no-table-tags" in tags:
            continue
        if not required_tags.issubset(tags):
            continue
        if forbidden_tags and (forbidden_tags & tags):
            continue
        penalty = len(tags & LOW_PRIORITY_TAGS)
        if best is None or penalty < best[0]:
            best = (penalty, form_text)
            if penalty == 0:
                break
    return best[1] if best else None


def _build_extra_form(word: str, pos: str, articles: list[str], forms: list[dict[str, Any]]) -> str | None:
    if not forms:
        return None

    if pos in ("noun", "name"):
        parts: list[str] = []
        gen_sg = _pick_form(forms, {"genitive", "singular"})
        if gen_sg:
            if articles == ["η"]:
                gen_art = "της "
            elif articles in (["οι"], ["τα"]):
                gen_art = "των "
            elif any(a in articles for a in ("ο", "το")):
                gen_art = "του "
            else:
                gen_art = ""
            parts.append(f"Gen.: {gen_art}{gen_sg}")

        nom_pl = _pick_form(forms, {"nominative", "plural"}) or _pick_form(forms, {"plural"})
        if nom_pl and nom_pl != word:
            if articles == ["το"] or articles == ["τα"]:
                pl_art = "τα "
            elif any(a in articles for a in ("ο", "η", "οι")):
                pl_art = "οι "
            else:
                pl_art = ""
            parts.append(f"Pl.: {pl_art}{nom_pl}")
        return " · ".join(parts) if parts else None

    if pos == "verb":
        parts = []
        aorist = _pick_form(
            forms,
            {"active", "indicative", "past", "perfective", "first-person", "singular"},
        ) or _pick_form(forms, {"past"}, forbidden_tags={"passive", "imperfect", "participle"})
        if aorist:
            parts.append(f"Aorist: {aorist}")

        subj = _pick_form(
            forms,
            {"active", "dependent", "first-person", "perfective", "singular"},
        )
        if subj:
            subj_str = subj if subj.startswith("να ") else f"να {subj}"
            parts.append(f"Konj.: {subj_str}")
        return " · ".join(parts) if parts else None

    if pos == "adj":
        fem = _pick_form(forms, {"feminine", "nominative", "singular"}) or _pick_form(
            forms, {"feminine"}, forbidden_tags={"plural"}
        )
        neut = _pick_form(forms, {"neuter", "nominative", "singular"}) or _pick_form(
            forms, {"neuter"}, forbidden_tags={"plural"}
        )
        if fem and neut:
            return f"{word} / {fem} / {neut}"
        return None

    return None


def _extract_glosses(senses: list[dict[str, Any]], max_items: int = 3, max_chars: int = 150) -> str:
    collected: list[str] = []
    seen: set[str] = set()
    for sense in senses:
        if not isinstance(sense, dict):
            continue
        for gloss in sense.get("glosses") or []:
            if not isinstance(gloss, str):
                continue
            g = re.sub(r"\s+", " ", gloss.strip())
            if not g or g.lower() in seen:
                continue
            seen.add(g.lower())
            collected.append(g)
            break
        if len(collected) >= max_items:
            break
    joined = "; ".join(collected)
    if len(joined) > max_chars:
        joined = joined[: max_chars - 1].rstrip() + "…"
    return joined


def _is_form_of_record(rec: dict[str, Any]) -> int:
    if "form-of" in (rec.get("tags") or []):
        return 1
    for ht in rec.get("head_templates") or []:
        if isinstance(ht, dict):
            args = ht.get("args") or {}
            if isinstance(args, dict):
                kind_arg = str(args.get("2") or "")
                if kind_arg.endswith("f") and kind_arg[:-1] in {"noun", "verb", "adj", "adv", "pron", "num"}:
                    return 1
    senses = rec.get("senses") or []
    if senses and all(
        isinstance(s, dict) and ("form-of" in (s.get("tags") or []) or bool(s.get("form_of")))
        for s in senses
    ):
        return 1
    return 0


def parse_kaikki_record(rec: dict[str, Any]) -> dict[str, Any] | None:
    """Extract a compact lexicon row from a single Kaikki JSONL record."""
    if not isinstance(rec, dict):
        return None
    lang_code = rec.get("lang_code")
    if lang_code not in (None, "el"):
        return None
    word = (rec.get("word") or "").strip()
    if not word:
        return None

    pos = (rec.get("pos") or "other").strip().lower()
    pos_de = POS_DE_MAP.get(pos, "Wort")
    is_form_of = _is_form_of_record(rec)
    articles = _extract_articles(rec, is_form_of=is_form_of) if pos in ("noun", "name", "pron") else []
    forms = rec.get("forms") or []
    extra_form = _build_extra_form(word, pos, articles, forms)
    glosses = _extract_glosses(rec.get("senses") or [])

    return {
        "key": normalize_key(word),
        "key_no_accent": strip_greek_accents(word),
        "word": word,
        "pos": pos,
        "pos_de": pos_de,
        "articles": json.dumps(articles, ensure_ascii=False),
        "extra_form": extra_form,
        "glosses": glosses,
        "is_form_of": is_form_of,
    }


def _open_jsonl_stream(source: Path | str) -> io.BufferedReader:
    src_str = str(source)
    if src_str.startswith(("http://", "https://")):
        req = urllib.request.Request(
            src_str,
            headers={"User-Agent": "greek4geeks-lexicon-builder/1.0"},
        )
        resp = urllib.request.urlopen(req, timeout=120)
        return resp  # type: ignore[return-value]
    return Path(src_str).open("rb")


def _iter_jsonl_records(source: Path | str):
    is_gzip = str(source).endswith(".gz")
    raw_stream = _open_jsonl_stream(source)
    try:
        if is_gzip:
            gz_stream = gzip.GzipFile(fileobj=raw_stream, mode="rb")
            text_stream: io.TextIOBase = io.TextIOWrapper(gz_stream, encoding="utf-8")
        else:
            text_stream = io.TextIOWrapper(raw_stream, encoding="utf-8")

        for line in text_stream:
            line = line.strip()
            if not line:
                continue
            yield json.loads(line)
    finally:
        raw_stream.close()


def build_lexicon_db(
    source: Path | str = KAIKKI_GREEK_URL,
    db_path: Path | None = None,
    *,
    supplement_source: Path | str | None = None,
) -> dict[str, Any]:
    """Stream Kaikki Greek JSONL(.gz) into an indexed local SQLite database."""
    target_path = get_db_path(db_path)
    target_path.parent.mkdir(parents=True, exist_ok=True)
    tmp_path = target_path.with_suffix(".sqlite3.tmp")
    if tmp_path.exists():
        tmp_path.unlink()

    conn = sqlite3.connect(str(tmp_path))
    try:
        conn.execute("PRAGMA journal_mode = OFF;")
        conn.execute("PRAGMA synchronous = OFF;")
        conn.execute("PRAGMA temp_store = MEMORY;")
        conn.execute(
            """
            CREATE TABLE entries (
                key TEXT NOT NULL,
                key_no_accent TEXT NOT NULL,
                word TEXT NOT NULL,
                pos TEXT NOT NULL,
                pos_de TEXT NOT NULL,
                articles TEXT NOT NULL,
                extra_form TEXT,
                glosses TEXT NOT NULL,
                is_form_of INTEGER NOT NULL DEFAULT 0
            )
            """
        )
        conn.execute("CREATE TABLE meta (k TEXT PRIMARY KEY, v TEXT NOT NULL)")

        batch: list[tuple[Any, ...]] = []
        row_count = 0
        lemma_count = 0
        primary_keys: set[str] = set()

        def flush_batch() -> None:
            if batch:
                conn.executemany("INSERT INTO entries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)", batch)
                batch.clear()

        def add_row(parsed: dict[str, Any]) -> None:
            nonlocal row_count, lemma_count
            row_count += 1
            if not parsed["is_form_of"]:
                lemma_count += 1
            batch.append(
                (
                    parsed["key"],
                    parsed["key_no_accent"],
                    parsed["word"],
                    parsed["pos"],
                    parsed["pos_de"],
                    parsed["articles"],
                    parsed["extra_form"],
                    parsed["glosses"],
                    parsed["is_form_of"],
                )
            )
            if len(batch) >= 5000:
                flush_batch()

        for rec in _iter_jsonl_records(source):
            parsed = parse_kaikki_record(rec)
            if parsed is None:
                continue
            primary_keys.add(parsed["key"])
            add_row(parsed)

        if supplement_source:
            for rec in _iter_jsonl_records(supplement_source):
                if rec.get("lang_code") != "el":
                    continue
                parsed = parse_kaikki_record(rec)
                if parsed is None or parsed["is_form_of"]:
                    continue
                if parsed["key"] in primary_keys:
                    continue
                add_row(parsed)

        flush_batch()

        conn.execute("CREATE INDEX idx_entries_key ON entries (key)")
        conn.execute("CREATE INDEX idx_entries_key_no_accent ON entries (key_no_accent)")
        built_at = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
        conn.executemany(
            "INSERT INTO meta (k, v) VALUES (?, ?)",
            [
                ("source", str(source)),
                ("supplement_source", str(supplement_source or "")),
                ("built_at", built_at),
                ("row_count", str(row_count)),
                ("lemma_count", str(lemma_count)),
            ],
        )
        conn.commit()
    finally:
        conn.close()

    tmp_path.replace(target_path)
    return {
        "dbPath": str(target_path),
        "rowCount": row_count,
        "lemmaCount": lemma_count,
        "sizeBytes": target_path.stat().st_size,
    }


def _query_exact(conn: sqlite3.Connection, key: str) -> list[dict[str, Any]]:
    rows = conn.execute(
        """
        SELECT word, pos, pos_de, articles, extra_form, glosses, is_form_of
        FROM entries
        WHERE key = ?
        ORDER BY is_form_of ASC, CASE pos WHEN 'noun' THEN 0 WHEN 'verb' THEN 1 WHEN 'adj' THEN 2 ELSE 3 END
        """,
        (key,),
    ).fetchall()
    out: list[dict[str, Any]] = []
    for word, pos, pos_de, articles_json, extra_form, glosses, is_form_of in rows:
        out.append(
            {
                "word": word,
                "pos": pos,
                "partOfSpeech": pos_de,
                "articles": json.loads(articles_json),
                "extraForm": extra_form,
                "glosses": glosses,
                "isFormOf": bool(is_form_of),
            }
        )
    return out


def _query_suggestions(conn: sqlite3.Connection, word: str, limit: int = 5) -> list[str]:
    key_no_acc = strip_greek_accents(word)
    rows = conn.execute(
        """
        SELECT DISTINCT word
        FROM entries
        WHERE key_no_accent = ?
        ORDER BY is_form_of ASC
        LIMIT ?
        """,
        (key_no_acc, limit),
    ).fetchall()
    return [r[0] for r in rows]


def lookup_word(word: str, db_path: Path | None = None, limit: int = 4) -> dict[str, Any]:
    """Return a compact, token-efficient dictionary entry for a Modern Greek word."""
    resolved = get_db_path(db_path)
    if not resolved.is_file():
        return {
            "available": False,
            "error": (
                f"Lokales Wörterbuch fehlt ({resolved}). "
                "Baue es mit: uv run scripts/greek_lexicon.py build"
            ),
        }

    key = normalize_key(word)
    if not key:
        return {"available": True, "found": False, "word": word, "suggestions": []}

    conn = sqlite3.connect(f"file:{resolved}?mode=ro", uri=True)
    try:
        raw_matches = _query_exact(conn, key)
        if not raw_matches:
            suggestions = _query_suggestions(conn, word)
            return {
                "available": True,
                "found": False,
                "word": word,
                "suggestions": suggestions,
            }

        compact_matches: list[dict[str, Any]] = []
        seen_sigs: set[tuple[Any, ...]] = set()
        for m in raw_matches:
            sig = (m["word"], m["partOfSpeech"], tuple(m["articles"]), m["extraForm"])
            if sig in seen_sigs:
                continue
            seen_sigs.add(sig)
            item: dict[str, Any] = {
                "word": m["word"],
                "partOfSpeech": m["partOfSpeech"],
            }
            if m["articles"]:
                item["articles"] = m["articles"]
            if m["extraForm"]:
                item["extraForm"] = m["extraForm"]
            if m["glosses"]:
                item["glosses"] = m["glosses"]
            if m["isFormOf"]:
                item["isFormOf"] = True
            compact_matches.append(item)
            if len(compact_matches) >= limit:
                break

        return {
            "available": True,
            "found": True,
            "word": word,
            "matches": compact_matches,
        }
    finally:
        conn.close()


def validate_vocab_entry(
    el: str,
    article: str | None,
    *,
    part_of_speech: str | None = None,
    db_path: Path | None = None,
    allow_unknown_words: bool = False,
) -> tuple[list[str], list[str]]:
    """
    Validate a single-word Modern Greek vocab entry against the local Kaikki DB.

    Returns (errors, warnings). Skips gracefully when the DB file is absent or
    when `el` is a multi-word phrase / contains punctuation or Latin characters.
    """
    resolved = get_db_path(db_path)
    if not resolved.is_file():
        return [], []

    cleaned = ARTICLE_PREFIX_RE.sub("", unicodedata.normalize("NFC", (el or "").strip())).strip()
    if not cleaned or not GREEK_WORD_RE.match(cleaned):
        return [], []

    key = cleaned.casefold()
    errors: list[str] = []
    warnings: list[str] = []

    conn = sqlite3.connect(f"file:{resolved}?mode=ro", uri=True)
    try:
        matches = _query_exact(conn, key)
        if not matches:
            suggestions = _query_suggestions(conn, cleaned)
            if suggestions:
                errors.append(
                    f"Wort {cleaned!r} hat fehlenden/falschen Tonos oder Schreibfehler. "
                    f"Meintest du: {', '.join(suggestions[:3])}?"
                )
            elif not allow_unknown_words:
                errors.append(
                    f"Wort {cleaned!r} nicht im Neugriechisch-Wörterbuch gefunden "
                    "(Tippfehler/Halluzination? Prüfe das Wort mit lookup_greek_word und wähle ein gültiges neugriechisches Wort)."
                )
            return errors, warnings

        if article:
            art = article.strip()
            noun_matches = [m for m in matches if m["pos"] in ("noun", "name")]
            noun_articles: list[str] = []
            for m in noun_matches:
                for a in m["articles"]:
                    if a not in noun_articles:
                        noun_articles.append(a)

            if noun_articles:
                if art not in noun_articles:
                    extra_hint = ""
                    for m in noun_matches:
                        if m["extraForm"]:
                            extra_hint = f" ({m['extraForm']})"
                            break
                    errors.append(
                        f"Falscher Artikel {art!r} für {cleaned!r}. "
                        f"Laut Wörterbuch: {' / '.join(noun_articles)}{extra_hint}."
                    )
            elif not noun_matches:
                pos_labels = sorted({m["partOfSpeech"] for m in matches})
                adj_matches = [m for m in matches if m["pos"] == "adj"]
                if adj_matches:
                    substantivized_noun: tuple[str, list[str]] | None = None
                    for adj in adj_matches:
                        extra = adj.get("extraForm") or ""
                        for cand in [p.strip() for p in extra.split("/")]:
                            ckey = normalize_key(cand)
                            if not ckey or ckey == key:
                                continue
                            cand_nouns = [
                                cm
                                for cm in _query_exact(conn, ckey)
                                if cm["pos"] in ("noun", "name") and not cm["isFormOf"]
                            ]
                            if cand_nouns:
                                cand_arts = [a for cn in cand_nouns for a in cn["articles"]]
                                substantivized_noun = (cand, list(dict.fromkeys(cand_arts)))
                                break
                        if substantivized_noun:
                            break
                    if substantivized_noun:
                        noun_word, noun_arts = substantivized_noun
                        art_hint = f" ({' / '.join(noun_arts)})" if noun_arts else ""
                        errors.append(
                            f"{cleaned!r} ist laut Wörterbuch ein Adjektiv; "
                            f"das zugehörige Nomen lautet {noun_word!r}{art_hint}."
                        )
                    else:
                        warnings.append(
                            f"{cleaned!r} ist im Wörterbuch nur als Adjektiv geführt (Substantivierung mit {art!r} bitte prüfen)."
                        )
                else:
                    warnings.append(
                        f"{cleaned!r} ist im Wörterbuch als {', '.join(pos_labels)} ohne Artikel-Angabe geführt."
                    )

        return errors, warnings
    finally:
        conn.close()


def main() -> int:
    parser = argparse.ArgumentParser(description="greek4geeks Local Kaikki Greek Lexicon")
    sub = parser.add_subparsers(dest="cmd", required=True)

    p_build = sub.add_parser("build", help="Download/build SQLite lexicon from Kaikki.org")
    p_build.add_argument("--source", default=KAIKKI_GREEK_URL, help="Path or URL to .jsonl(.gz)")
    p_build.add_argument(
        "--supplement",
        default=KAIKKI_EL_EXTRACT_URL,
        help="Optional secondary Greek Wiktionary .jsonl(.gz) for missing lemmas",
    )
    p_build.add_argument("--no-supplement", action="store_true", help="Skip secondary dump")
    p_build.add_argument("--db", default=None, help="Output SQLite DB path")

    p_lookup = sub.add_parser("lookup", help="Look up a Modern Greek word")
    p_lookup.add_argument("word", help="Greek word to look up")
    p_lookup.add_argument("--db", default=None, help="SQLite DB path")

    args = parser.parse_args()
    if args.cmd == "build":
        supp = None if args.no_supplement else (args.supplement or None)
        res = build_lexicon_db(
            source=args.source,
            db_path=Path(args.db) if args.db else None,
            supplement_source=supp,
        )
        print(json.dumps(res, ensure_ascii=False, indent=2))
        return 0
    if args.cmd == "lookup":
        res = lookup_word(args.word, db_path=Path(args.db) if args.db else None)
        print(json.dumps(res, ensure_ascii=False, indent=2))
        return 0
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
