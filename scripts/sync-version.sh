#!/bin/bash
set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
VERSION="$(cat "$ROOT_DIR/VERSION" | tr -d '[:space:]')"

GRADLE_FILE="$ROOT_DIR/app/build.gradle.kts"
if [ -f "$GRADLE_FILE" ]; then
    gsed -i -E "s/(versionName\s*=\s*\")[^\"]+(\")/\1${VERSION}\2/" "$GRADLE_FILE" 2>/dev/null || \
        sed -i '' -E "s/(versionName[[:space:]]*=[[:space:]]*\")[^\"]+(\")/\1${VERSION}\2/" "$GRADLE_FILE"
fi

echo "  ✓ Synced versionName = $VERSION in app/build.gradle.kts"
