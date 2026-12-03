#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
SKILL_PATH="${GREEK4GEEKS_PI_SKILL:-$HOME/.pi/agent/skills/greek4geeks-content/SKILL.md}"
MODEL="${GREEK4GEEKS_PI_MODEL:-omlx/gemma-4-26b-a4b-it-4bit}"
OMLX_HOST="${GREEK4GEEKS_OMLX_HOST:-127.0.0.1}"
OMLX_PORT="${GREEK4GEEKS_OMLX_PORT:-8000}"

if [ ! -f "$SKILL_PATH" ]; then
    echo "❌ Skill nicht gefunden: $SKILL_PATH" >&2
    exit 1
fi

if ! nc -z "$OMLX_HOST" "$OMLX_PORT" >/dev/null 2>&1; then
    echo "⚠️  oMLX ist unter ${OMLX_HOST}:${OMLX_PORT} nicht erreichbar." >&2
    echo "   Bitte oMLX zuerst starten und erneut ausführen." >&2
    exit 1
fi

cd "$ROOT_DIR"

if [ $# -eq 0 ]; then
    set -- "Ich möchte neue Vokabeln hinzufügen"
fi

exec pi \
    --model "$MODEL" \
    --thinking off \
    --no-builtin-tools \
    --tools 'mcp__greek4geeks_content__*' \
    --no-context-files \
    --no-skills \
    --append-system-prompt "$SKILL_PATH" \
    --no-session \
    "$@"
