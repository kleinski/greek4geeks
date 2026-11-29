#!/bin/bash
set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

VERSION="$(cat "$ROOT_DIR/VERSION" | tr -d '[:space:]')"
TAG="v$VERSION"

# Optional CLI arguments:
#   $1         Commit message (runs non-interactively when provided)
#   $2 ... $N  Optional new untracked files/paths to include in the commit
COMMIT_MSG="${1:-}"
if [ $# -ge 1 ]; then
    shift
fi
EXTRA_FILES=("$@")

echo "======================================="
echo "  greek4geeks - Release $TAG"
echo "======================================="
echo ""

cd "$ROOT_DIR"

# Guard: never overwrite an already-published Git tag
if git rev-parse "$TAG" >/dev/null 2>&1; then
    echo "❌ Tag $TAG already exists. Bump VERSION before releasing."
    exit 1
fi

# 1. Sync version across Gradle
echo "[1/5] Syncing version $VERSION..."
"$SCRIPT_DIR/sync-version.sh"

# 2. Run Android unit tests
echo "[2/5] Running Android unit tests..."
if [ -z "${JAVA_HOME:-}" ] || [ ! -d "$JAVA_HOME" ]; then
    if [ -d "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" ]; then
        export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
    elif [ -d "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" ]; then
        export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
    elif /usr/libexec/java_home -v 17 >/dev/null 2>&1; then
        # shellcheck disable=SC2155
        export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
    fi
fi
if [ -z "${ANDROID_HOME:-}" ] && [ -d "$HOME/Library/Android/sdk" ]; then
    export ANDROID_HOME="$HOME/Library/Android/sdk"
fi
./gradlew testDebugUnitTest

# 3. Build Android APK
echo "[3/5] Building Android artifact..."
"$SCRIPT_DIR/build_android.sh"

# 4. Commit, tag & push to GitHub
echo "[4/5] Committing, tagging & pushing to GitHub..."
git add -u
if [ ${#EXTRA_FILES[@]} -gt 0 ]; then
    git add "${EXTRA_FILES[@]}"
fi

if ! git diff --cached --quiet; then
    git status --short
    if [ -n "$COMMIT_MSG" ]; then
        MSG="$COMMIT_MSG"
    else
        MSG="chore: release $TAG"
    fi
    git commit -m "$MSG"
fi

git tag "$TAG"
git push -u origin main
git push origin "$TAG"
echo "  ✓ Tag $TAG pushed"

# 5. Publish GitHub Release
echo "[5/5] Publishing GitHub Release..."
uv run "$SCRIPT_DIR/publish_release.py"

echo ""
echo "======================================="
echo "  Done! Released greek4geeks $TAG"
echo "======================================="
