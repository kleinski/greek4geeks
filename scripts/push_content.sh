#!/bin/bash
set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
COMMIT_MSG="${1:-content: update learning content}"

cd "$ROOT_DIR"

echo "======================================="
echo "  greek4geeks - Content Update Push"
echo "======================================="

if [ -z "${JAVA_HOME:-}" ] || [ ! -d "$JAVA_HOME" ]; then
    if [ -d "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" ]; then
        export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
    elif [ -d "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" ]; then
        export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
    fi
fi
if [ -z "${ANDROID_HOME:-}" ] && [ -d "$HOME/Library/Android/sdk" ]; then
    export ANDROID_HOME="$HOME/Library/Android/sdk"
fi

echo "[1/2] Validating content via unit tests..."
./gradlew testDebugUnitTest

echo "[2/2] Committing & pushing to origin/main..."
git add -A
if ! git diff --cached --quiet; then
    git status --short
    git commit -m "$COMMIT_MSG"
fi
git push origin main

CONTENT_VER="$(jq -r .contentVersion app/src/main/assets/content/manifest.json)"
echo ""
echo "✅ Content v${CONTENT_VER} live on GitHub main!"
