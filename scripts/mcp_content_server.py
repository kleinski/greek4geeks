#!/usr/bin/env -S uv run --script
# /// script
# requires-python = ">=3.11"
# dependencies = [
#   "mcp>=1.2.0",
# ]
# ///
"""
greek4geeks – Local MCP Content Server (stdio)

Exposes scripts/add_content.py as focused, typed MCP tools so local AI agents
(Agy, Codex, Pi, Hermes, etc.) can add new Greek learning content directly via
structured tool calls — without shell escaping or manual manifest.json edits.

Start directly with uv (from repository root):
  uv run "$(pwd)/scripts/mcp_content_server.py"
"""

from __future__ import annotations

import subprocess
import sys
from pathlib import Path
from typing import Annotated, Any, Literal

from pydantic import BaseModel, ConfigDict, Field

# Allow importing sibling add_content.py regardless of working directory
SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

try:
    from mcp.server.mcpserver import MCPServer as _ServerClass  # pyright: ignore[reportMissingImports]
except ImportError:
    from mcp.server.fastmcp import FastMCP as _ServerClass  # pyright: ignore[reportMissingImports]

import add_content as ac  # noqa: E402
import greek_lexicon as gl  # noqa: E402

mcp = _ServerClass(
    name="greek4geeks-content",
    instructions=(
        "Verwalte Lerninhalte für greek4geeks (Deutsch → Neugriechisch) strikt über diese Tools. "
        "Ablauf: 1) inspect_content() für Gesamtstatistik/Sets und ggf. get_vocab_set(set_id) statt großer Rohdateien; "
        "2) Bis zu 10 Wortkandidaten gesammelt über lookup_greek_words(words, target_set_id) in einem Aufruf prüfen "
        "(sortiert automatisch in validNew, linkable und rejected; maximal 1 Nachzieh-Runde für counts.replacementNeeded); "
        "3) Danach erst schreiben: einmalig add_vocab_set (max. 10 validNew-Einträge) und ggf. einmalig link_vocab_entries; "
        "4) run_content_tests() ausführen."
    ),
)


PartOfSpeechLiteral = Literal[
    "Nomen",
    "Verb",
    "Adjektiv",
    "Adverb",
    "Ausdruck",
    "Pronomen",
    "Präposition",
    "Konjunktion",
    "Zahlwort",
]
GreekArticleLiteral = Literal["ο", "η", "το", "οι", "τα"]


class VocabEntryInput(BaseModel):
    """Strict input schema for a Greek vocabulary entry in MCP tool calls."""

    model_config = ConfigDict(extra="forbid")

    el: str = Field(
        description="Neugriechisches Wort ohne Artikel (monotonisch, z. B. 'φτιάχνω' oder 'σερβιτόρος')."
    )
    de: str = Field(
        description="Nur die deutsche Übersetzung ohne deutschen Artikel und ohne Grammatik-Zusätze (z. B. 'machen, zubereiten' oder 'Kellner')."
    )
    partOfSpeech: PartOfSpeechLiteral = Field(
        description="Wortart (exakt einer der erlaubten Werte)."
    )
    article: GreekArticleLiteral | None = Field(
        default=None,
        description="Griechischer Artikel bei Nomen ('ο', 'η', 'το', 'οι', 'τα'); bei Verben/Adjektiven/Adverbien weglassen oder null (wird bei Nomen ggf. automatisch ergänzt).",
    )
    extraForm: str | None = Field(
        default=None,
        description="Grammatik-Zusatzform, z. B. 'Aorist: έφτιαξα · Konj.: να φτιάξω', 'Gen.: του σερβιτόρου · Pl.: οι σερβιτόροι' oder 'πρωινός / πρωινή / πρωινό' (wird ggf. automatisch aus dem Wörterbuch ergänzt).",
    )
    exampleEl: str = Field(
        description="Natürlicher griechischer Beispielsatz mit mindestens 3 Wörtern und diesem Wort in korrekter Schreibweise."
    )
    exampleDe: str = Field(
        description="Deutsche Übersetzung des Beispielsatzes (mindestens 3 Wörter)."
    )


class GlossaryEntryInput(BaseModel):
    """Strict input schema for a glossary entry in MCP tool calls."""

    model_config = ConfigDict(extra="forbid")

    term: str = Field(description="Grammatik-Fachbegriff (z. B. 'Aorist').")
    everydayLabel: str = Field(description="Kurze alltagssprachliche Erklärung.")
    explanationDe: str = Field(description="Verständliche Erklärung auf Deutsch.")
    exampleEl: str | None = Field(default=None, description="Optionaler griechischer Beispielsatz.")
    exampleDe: str | None = Field(default=None, description="Optionale deutsche Übersetzung des Beispielsatzes.")


def _strip_ids(items: list[Any]) -> list[dict[str, Any]]:
    out: list[dict[str, Any]] = []
    for item in items:
        if isinstance(item, BaseModel):
            data = item.model_dump(exclude_none=False)
        elif isinstance(item, dict):
            data = dict(item)
        else:
            out.append(item)
            continue
        data.pop("id", None)
        out.append(data)
    return out


def _run_import(
    kind: str,
    payload: Any,
    *,
    module_id: str | None = None,
    dry_run: bool = False,
    allow_unknown_words: bool = False,
    allow_cross_set_duplicate: bool = True,
    require_existing_set: bool = False,
) -> dict[str, Any]:
    try:
        summary = ac.apply_import(
            kind,
            payload,
            module_id=module_id,
            dry_run=dry_run,
            bump_version=True,
            allow_unknown_words=allow_unknown_words,
            strict=True,
            allow_cross_set_duplicate=allow_cross_set_duplicate,
            require_existing_set=require_existing_set,
        )
        return {"ok": True, **summary}
    except ac.ContentError as exc:
        return {"ok": False, "errors": exc.errors}
    except Exception as exc:  # pragma: no cover - safety net for MCP transport
        return {"ok": False, "errors": [f"Unerwarteter Fehler: {exc}"]}


@mcp.tool()
def inspect_content() -> dict[str, Any]:
    """Listet totals (Anzahl Sets, Vokabeln, Module, Übungen, Tabellen, Glossar) sowie alle Module, Tabellen, Vokabel-Sets (inkl. entryCount & posCounts) und Glossar-IDs auf."""
    return ac.build_content_overview()


@mcp.tool()
def get_vocab_set(set_id: str, include_examples: bool = False) -> dict[str, Any]:
    """Zeigt kompakte Übersicht eines Vokabel-Sets (Anzahl, Wortarten, alle vorhandenen Wörter + 2 Stil-Beispiele; mit include_examples=true alle vollen Einträge)."""
    try:
        return {"ok": True, **ac.get_vocab_set_overview(set_id, include_examples=include_examples)}
    except ac.ContentError as exc:
        return {"ok": False, "errors": exc.errors}


@mcp.tool()
def get_content_template(kind: str, module_id: str | None = None) -> dict[str, Any]:
    """Gibt eine gültige JSON-Vorlage für einen Inhaltstyp zurück. kind: 'vocab' | 'exercises' | 'glossary' | 'table' | 'module'."""
    try:
        return {"ok": True, "kind": kind, "template": ac.get_template(kind, module_id)}
    except ac.ContentError as exc:
        return {"ok": False, "errors": exc.errors}


@mcp.tool()
def lookup_greek_word(word: str) -> dict[str, Any]:
    """Schlägt ein neugriechisches Wort im lokalen Wörterbuch nach (Artikel, Wortart, Genitiv/Plural/Aorist, Bedeutung) und zeigt unter inSets an, falls es schon in einem Vokabelset existiert."""
    res = gl.lookup_word(word)
    in_sets = ac.find_vocab_word_in_sets(word)
    if in_sets:
        res["inSets"] = in_sets
    return res


@mcp.tool()
def lookup_greek_words(
    words: Annotated[
        list[str],
        Field(
            min_length=1,
            max_length=10,
            description="1 bis 10 griechische Wortkandidaten für die Batch-Prüfung.",
        ),
    ],
    target_set_id: str | None = None,
) -> dict[str, Any]:
    """Prüft 1–10 griechische Wörter in einem Aufruf gegen Wörterbuch & bestehende Sets und sortiert sie direkt in validNew (neu anlegbar), linkable (per link_vocab_entries verknüpfbar) und rejected (inkl. counts.replacementNeeded)."""
    try:
        return ac.classify_vocab_candidates(words, target_set_id=target_set_id)
    except ac.ContentError as exc:
        return {"ok": False, "errors": exc.errors}
    except Exception as exc:  # pragma: no cover - safety net for MCP transport
        return {"ok": False, "errors": [f"Unerwarteter Fehler: {exc}"]}


@mcp.tool()
def add_vocab_set(
    entries: Annotated[
        list[VocabEntryInput],
        Field(
            min_length=1,
            max_length=10,
            description="1 bis maximal 10 Vokabel-Einträge pro Aufruf (für größere Sets mehrere Aufrufe nutzen).",
        ),
    ],
    set_id: str | None = None,
    title: str | None = None,
    subtitle: str | None = None,
    create_new_set: bool = False,
    dry_run: bool = False,
) -> dict[str, Any]:
    """
    Erweitert ein bestehendes Vokabel-Set (Standard: create_new_set=false mit bestehender set_id)
    oder legt bei create_new_set=true ein neues Set an (max. 10 Einträge pro Aufruf).
    Strikt-Regeln: Jeder Eintrag braucht el (Neugriechisch), de (Deutsch ohne Artikel), partOfSpeech,
    exampleEl, exampleDe (article & extraForm ergänzt der Server ggf. aus dem Wörterbuch).
    Eintrags-IDs werden immer automatisch vom Server vergeben; Wörterbuch- und Dublettenprüfung sind immer aktiv
    (bereits vorhandene Wörter aus anderen Sets stattdessen mit link_vocab_entries verknüpfen).
    """
    payload: dict[str, Any] = {
        "entries": _strip_ids(entries),
    }
    if title:
        payload["title"] = title
    if set_id:
        payload["id"] = set_id
    if subtitle:
        payload["subtitle"] = subtitle
    return _run_import(
        "vocab",
        payload,
        dry_run=dry_run,
        allow_unknown_words=False,
        allow_cross_set_duplicate=False,
        require_existing_set=not create_new_set,
    )


@mcp.tool()
def link_vocab_entries(
    set_id: str,
    entry_ids: Annotated[
        list[str],
        Field(
            min_length=1,
            max_length=20,
            description="1 bis 20 bestehende kanonische Eintrags-IDs aus anderen Sets (z. B. ['voc_sh_010'] aus lookup_greek_word().inSets).",
        ),
    ],
    dry_run: bool = False,
) -> dict[str, Any]:
    """Verlinkt bestehende Vokabel-IDs aus anderen Sets als sharedEntryIds in ein Ziel-Set (geteilter FSRS-Fortschritt, keine Dublette)."""
    try:
        summary = ac.link_vocab_entries(set_id, entry_ids, dry_run=dry_run, bump_version=True)
        return {"ok": True, **summary}
    except ac.ContentError as exc:
        return {"ok": False, "errors": exc.errors}
    except Exception as exc:  # pragma: no cover - safety net for MCP transport
        return {"ok": False, "errors": [f"Unerwarteter Fehler: {exc}"]}


@mcp.tool()
def add_exercises(
    module_id: str,
    exercises: list[dict[str, Any]],
    dry_run: bool = False,
) -> dict[str, Any]:
    """
    Fügt einem bestehenden Grammatik-Modul neue Übungen hinzu (CLOZE_MC, SENTENCE_ORDER, TABLE_DRILL, CONTRAST_CHOICE).
    Eintrags-IDs werden automatisch fortlaufend vergeben; Dubletten werden abgelehnt.
    Rufe vorher inspect_content() auf, um gültige module_id, conceptIds und tableRef-Koordinaten zu erhalten.
    """
    return _run_import(
        "exercises",
        {"moduleId": module_id, "exercises": _strip_ids(exercises)},
        module_id=module_id,
        dry_run=dry_run,
    )


@mcp.tool()
def add_glossary_entries(
    entries: list[GlossaryEntryInput],
    dry_run: bool = False,
) -> dict[str, Any]:
    """
    Fügt neue Begriffe zu glossary.json hinzu (IDs werden automatisch vergeben, doppelte Begriffe abgelehnt).
    Jeder Eintrag benötigt: term, everydayLabel, explanationDe (optional: exampleEl, exampleDe).
    """
    return _run_import("glossary", {"entries": _strip_ids(entries)}, dry_run=dry_run)


@mcp.tool()
def add_table(
    table: dict[str, Any],
    dry_run: bool = False,
) -> dict[str, Any]:
    """
    Erstellt eine neue Referenz-Tabelle unter tables/ und registriert sie in manifest.json.
    Rufe vorher get_content_template('table') auf, um das genaue Schema zu sehen.
    """
    return _run_import("table", table, dry_run=dry_run)


@mcp.tool()
def add_module(
    module: dict[str, Any],
    dry_run: bool = False,
) -> dict[str, Any]:
    """
    Erstellt ein neues Grammatik-Modul unter modules/ (inkl. concepts, theorySections, exercises, optional dialogue)
    und registriert es in manifest.json. Rufe vorher get_content_template('module') auf.
    """
    return _run_import("module", module, dry_run=dry_run)


@mcp.tool()
def run_content_tests() -> dict[str, Any]:
    """Führt ./gradlew testDebugUnitTest aus, um alle JSON-Inhalte, IDs und Referenzen gegen die Android-App-DTOs zu validieren."""
    try:
        res = subprocess.run(
            [str(ac.ROOT_DIR / "gradlew"), "testDebugUnitTest"],
            cwd=ac.ROOT_DIR,
            capture_output=True,
            text=True,
            timeout=180,
        )
        tail = "\n".join((res.stdout + "\n" + res.stderr).strip().splitlines()[-25:])
        return {
            "ok": res.returncode == 0,
            "exitCode": res.returncode,
            "outputTail": tail,
        }
    except Exception as exc:
        return {"ok": False, "errors": [str(exc)]}


if __name__ == "__main__":
    mcp.run(transport="stdio")
