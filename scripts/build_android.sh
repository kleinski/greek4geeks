#!/bin/bash
set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

echo "🔨 Building greek4geeks Android APKs (release + debug)..."
cd "$ROOT_DIR"

if [ -z "${JAVA_HOME:-}" ] || [ ! -d "$JAVA_HOME" ]; then
    if [ -d "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" ]; then
        export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
    elif [ -d "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" ]; then
        export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
    elif /usr/libexec/java_home -v 17 >/dev/null 2>&1; then
        export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
    elif /usr/libexec/java_home >/dev/null 2>&1; then
        export JAVA_HOME="$(/usr/libexec/java_home)"
    fi
fi

if [ -z "${ANDROID_HOME:-}" ] && [ -d "$HOME/Library/Android/sdk" ]; then
    export ANDROID_HOME="$HOME/Library/Android/sdk"
fi

VERSION="$(cat "$ROOT_DIR/VERSION" | tr -d '[:space:]')"
./gradlew assembleRelease assembleDebug

OUT_REL="$ROOT_DIR/greek4geeks-${VERSION}-android-release.apk"
OUT_DBG="$ROOT_DIR/greek4geeks-${VERSION}-android-debug.apk"
cp "$ROOT_DIR/app/build/outputs/apk/release/app-release.apk" "$OUT_REL"
cp "$ROOT_DIR/app/build/outputs/apk/debug/app-debug.apk" "$OUT_DBG"

GDRIVE_DIR="${GREEK4GEEKS_APK_COPY_DIR:-$HOME/Google Drive/Meine Ablage/greek4geeks}"
if [ -d "$GDRIVE_DIR" ]; then
    cp "$OUT_REL" "$GDRIVE_DIR/"
    echo "☁️  Copied Release APK to: $GDRIVE_DIR/$(basename "$OUT_REL")"
fi

echo ""
echo "✅ Build successful!"
echo "📦 Release APK: $OUT_REL"
echo "📦 Debug APK:   $OUT_DBG"
