#!/usr/bin/env bash
#
# build-and-run.sh — Build ZapLink, install it on the running emulator,
# and launch the app.
#
# Usage:
#   ./build-and-run.sh
#
# Requirements:
#   - An Android emulator (or device) is already started and visible
#     to adb (`adb devices` shows it as "device", not "offline").
#   - The Android SDK platform-tools (adb) is on PATH, or ANDROID_HOME
#     / ANDROID_SDK_ROOT is set.

set -euo pipefail

cd "$(dirname "$0")"

APP_ID="com.zaplink"
MAIN_ACTIVITY=".MainActivity"

# --- Locate adb -------------------------------------------------------
if command -v adb >/dev/null 2>&1; then
    ADB="adb"
elif [[ -n "${ANDROID_HOME:-}" && -x "$ANDROID_HOME/platform-tools/adb" ]]; then
    ADB="$ANDROID_HOME/platform-tools/adb"
elif [[ -n "${ANDROID_SDK_ROOT:-}" && -x "$ANDROID_SDK_ROOT/platform-tools/adb" ]]; then
    ADB="$ANDROID_SDK_ROOT/platform-tools/adb"
elif [[ -f "$HOME/Android/Sdk/platform-tools/adb" ]]; then
    ADB="$HOME/Android/Sdk/platform-tools/adb"
else
    echo "ERROR: adb not found. Start an emulator and make sure adb is on PATH," >&2
    echo "       or set ANDROID_HOME / ANDROID_SDK_ROOT." >&2
    exit 1
fi

# --- Check for a connected emulator/device ----------------------------
echo "Checking for connected devices..."
DEVICES="$("$ADB" devices | awk 'NR > 1 && $2 == "device" {print $1}')"

if [[ -z "$DEVICES" ]]; then
    echo "ERROR: No emulator/device found. Start one with:" >&2
    echo "  \$ANDROID_HOME/emulator/emulator -list-avds   # list available AVDs" >&2
    echo "  \$ANDROID_HOME/emulator/emulator -avd <name>  # start one" >&2
    exit 1
fi

echo "Using device: $DEVICES"

# --- Build, install, launch -------------------------------------------
echo "Building debug APK..."
./gradlew assembleDebug

echo "Installing on emulator..."
"$ADB" install -r app/build/outputs/apk/debug/app-debug.apk

echo "Launching $APP_ID/$MAIN_ACTIVITY ..."
"$ADB" shell am start -n "$APP_ID/$MAIN_ACTIVITY"

echo "Done. ZapLink is running on the emulator."