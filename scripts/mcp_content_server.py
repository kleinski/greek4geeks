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

Start directly with uv:
  uv run /Users/kleinski/DEVEL/greek4geeks/scripts/mcp_content_server.py
"""

from __future__ import annotations

import subprocess
import sys
from pathlib import Path
from typing import Any

# Allow importing sibling add_content.py regardless of working directory
SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

try:
    from mcp.server.mcpserver import MCPServer as _ServerClass  # pyright: ignore[reportMissingImports]
except ImportError:
    from mcp.server.fastmcp import FastMCP as _ServerClass  # pyright: ignore[reportMissingImports]

import add_content as ac  # noqa: E402

mcp = _ServerClass(
    name="greek4geeks-content",
    instructions=(
        "Verwalte Lerninhalte für die Android-App greek4geeks (Deutsch → Neugriechisch). "
        "Rufe zuerst inspect_content() auf, um bestehende Modul-, Concept-, Tabellen- und Vokabel-IDs "
        "zu prüfen. Nutze danach die typisierten add_*-Tools (optional zuerst mit dry_run=true) "
        "und prüfe am Ende mit run_content_tests(). Regeln: Monotonisches Neugriechisch mit Tonos "
        "(ά, έ, ή, ί, ό, ύ, ώ) und Schluss-Sigma (ς), klare Erklärungen auf Alltagsdeutsch."
    ),
)


def _run_import(kind: str, payload: Any, *, module_id: str | None = None, dry_run: bool = False) -> dict[str, Any]:
    try:
        summary = ac.apply_import(
            kind,
            payload,
            module_id=module_id,
            dry_run=dry_run,
            bump_version=True,
        )
        return {"ok": True, **summary}
    except ac.ContentError as exc:
        return {"ok": False, "errors": exc.errors}
    except Exception as exc:  # pragma: no cover - safety net for MCP transport
        return {"ok": False, "errors": [f"Unerwarteter Fehler: {exc}"]}


@mcp.tool()
def inspect_content() -> dict[str, Any]:
    """Listet aktuelle contentVersion, alle Module (inkl. conceptIds), Tabellen (inkl. rowIds/colIds), Vokabel-Sets und Glossar-IDs auf."""
    state = ac.load_repo_state()
    manifest = state["manifest"]
    return {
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


@mcp.tool()
def get_content_template(kind: str, module_id: str | None = None) -> dict[str, Any]:
    """Gibt eine gültige JSON-Vorlage für einen Inhaltstyp zurück. kind: 'vocab' | 'exercises' | 'glossary' | 'table' | 'module'."""
    try:
        return {"ok": True, "kind": kind, "template": ac.get_template(kind, module_id)}
    except ac.ContentError as exc:
        return {"ok": False, "errors": exc.errors}


@mcp.tool()
def add_vocab_set(
    title: str,
    entries: list[dict[str, Any]],
    set_id: str | None = None,
    subtitle: str | None = None,
    dry_run: bool = False,
) -> dict[str, Any]:
    """
    Erstellt ein neues Vokabel-Set oder erweitert ein bestehendes (wenn set_id bereits existiert).
    Jeder Eintrag in entries benötigt mindestens: el (Griechisch mit Tonos), de (Deutsch).
    Optional pro Eintrag: article ('ο'/'η'/'το'), partOfSpeech, extraForm, exampleEl, exampleDe.
    IDs, manifest.json und contentVersion werden automatisch verwaltet.
    """
    payload: dict[str, Any] = {
        "title": title,
        "entries": entries,
    }
    if set_id:
        payload["id"] = set_id
    if subtitle:
        payload["subtitle"] = subtitle
    return _run_import("vocab", payload, dry_run=dry_run)


@mcp.tool()
def add_exercises(
    module_id: str,
    exercises: list[dict[str, Any]],
    dry_run: bool = False,
) -> dict[str, Any]:
    """
    Fügt einem bestehenden Grammatik-Modul neue Übungen hinzu (CLOZE_MC, SENTENCE_ORDER, TABLE_DRILL, CONTRAST_CHOICE).
    Rufe vorher inspect_content() auf, um gültige module_id, conceptIds und tableRef-Koordinaten zu erhalten.
    """
    return _run_import("exercises", {"moduleId": module_id, "exercises": exercises}, module_id=module_id, dry_run=dry_run)


@mcp.tool()
def add_glossary_entries(
    entries: list[dict[str, Any]],
    dry_run: bool = False,
) -> dict[str, Any]:
    """
    Fügt neue Begriffe zu glossary.json hinzu.
    Jeder Eintrag benötigt: term, everydayLabel, explanationDe (optional: exampleEl, exampleDe, id).
    """
    return _run_import("glossary", {"entries": entries}, dry_run=dry_run)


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
