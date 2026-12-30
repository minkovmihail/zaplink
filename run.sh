#!/usr/bin/env bash
#
# run.sh — Start the installed emulator (if not already running), build
# ZapLink, install it, and launch it.
#
# Usage:
#   ./run.sh              # start emulator if needed, then build & run
#   ./run.sh --no-emulator  # skip emulator launch (device must be connected)

set -euo pipefail

cd "$(dirname "$0")"

APP_ID="com.zaplink"
MAIN_ACTIVITY=".MainActivity"
BOOT_TIMEOUT_SECONDS=300

# --- Locate SDK -------------------------------------------------------
SDK=""
if [[ -n "${ANDROID_HOME:-}" && -x "$ANDROID_HOME/emulator/emulator" ]]; then
    SDK="$ANDROID_HOME"
elif [[ -n "${ANDROID_SDK_ROOT:-}" && -x "$ANDROID_SDK_ROOT/emulator/emulator" ]]; then
    SDK="$ANDROID_SDK_ROOT"
elif [[ -f "local.properties" ]]; then
    sdk_prop="$(grep -E '^sdk[.]dir=' local.properties | cut -d'=' -f2- | tr -d '\r')"
    if [[ -n "$sdk_prop" && -x "$sdk_prop/emulator/emulator" ]]; then
        SDK="$sdk_prop"
    fi
fi
if [[ -z "$SDK" && -x "$HOME/Android/Sdk/emulator/emulator" ]]; then
    SDK="$HOME/Android/Sdk"
fi

if [[ -z "$SDK" ]]; then
    echo "ERROR: Android SDK (with emulator) not found." >&2
    echo "       Set ANDROID_HOME or sdk.dir in local.properties." >&2
    exit 1
fi

ADB="$SDK/platform-tools/adb"
EMULATOR="$SDK/emulator/emulator"

if [[ ! -x "$ADB" ]]; then
    echo "ERROR: adb not found at $ADB" >&2
    exit 1
fi

# --- Pick an AVD -------------------------------------------------------
pick_avd() {
    # Use ZAPLINK_AVD if set, otherwise the first installed AVD.
    if [[ -n "${ZAPLINK_AVD:-}" ]]; then
        echo "$ZAPLINK_AVD"
    else
        "$EMULATOR" -list-avds | head -n 1
    fi
}

# --- Start emulator if none is connected -------------------------------
START_EMULATOR=true
for arg in "$@"; do
    case "$arg" in
        --no-emulator) START_EMULATOR=false ;;
    esac
done

if [[ "$START_EMULATOR" == true ]]; then
    RUNNING_DEVICE="$("$ADB" devices | awk 'NR > 1 && $2 == "device" {print $1}' | head -n 1)"

    if [[ -z "$RUNNING_DEVICE" ]]; then
        AVD="$(pick_avd)"
        if [[ -z "$AVD" ]]; then
            echo "ERROR: No AVDs installed. Create one with Android Studio," >&2
            echo "       or set ZAPLINK_AVD=<name>." >&2
            exit 1
        fi
        echo "Starting emulator '$AVD'..."
        nohup "$EMULATOR" -avd "$AVD" >/dev/null 2>&1 &
        EMULATOR_PID=$!

        echo "Waiting for emulator to come online (timeout: ${BOOT_TIMEOUT_SECONDS}s)..."
        "$ADB" wait-for-device

        echo "Waiting for boot to complete..."
        BOOTED=""
        for ((i = 0; i < BOOT_TIMEOUT_SECONDS; i += 5)); do
            BOOT_STATE="$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
            if [[ "$BOOT_STATE" == "1" ]]; then
                BOOTED=true
                break
            fi
            if ! kill -0 "$EMULATOR_PID" 2>/dev/null; then
                echo "ERROR: Emulator process exited unexpectedly." >&2
                exit 1
            fi
            sleep 5
        done

        if [[ -z "$BOOTED" ]]; then
            echo "ERROR: Emulator did not finish booting within ${BOOT_TIMEOUT_SECONDS}s." >&2
            exit 1
        fi
        echo "Emulator booted."
    else
        echo "Using already-running device: $RUNNING_DEVICE"
    fi
fi

# --- Build, install, launch --------------------------------------------
echo "Building debug APK..."
./gradlew assembleDebug

echo "Installing on emulator..."
"$ADB" install -r app/build/outputs/apk/debug/app-debug.apk

echo "Launching $APP_ID/$MAIN_ACTIVITY ..."
"$ADB" shell am start -n "$APP_ID/$MAIN_ACTIVITY"

echo "Done. ZapLink is running."

#adb forward tcp:8080 tcp:8080
