#!/usr/bin/env bash
# Build + install + launch the OCR app. No subagent needed — run this directly:
#   ./build_install.sh            # stage variant: medium models load from assets (no download)
#   ./build_install.sh debug      # debug variant: medium models download on demand
set -euo pipefail

VARIANT="${1:-stage}"            # stage | debug
PKG="com.example.myapplication"
ACTIVITY="$PKG/.MainActivity"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"

case "$VARIANT" in
  stage) TASK="assembleStage";  APK="app/build/outputs/apk/stage/app-stage.apk" ;;
  debug) TASK="assembleDebug";  APK="app/build/outputs/apk/debug/app-debug.apk" ;;
  *) echo "unknown variant: $VARIANT (use stage|debug)"; exit 1 ;;
esac

cd "$(dirname "$0")"
echo ">> Building $VARIANT ..."
./gradlew "$TASK"

echo ">> Installing $APK ..."
adb install -r "$APK"

echo ">> Launching ..."
adb shell am start -n "$ACTIVITY" >/dev/null

echo ">> Done. Streaming OCR logs (Ctrl-C to stop):"
adb logcat -c
adb logcat OnnxSessionManager:I TextDetector:I "*:S"
