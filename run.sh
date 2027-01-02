#!/usr/bin/env bash
# Build ZapLink and launch it on the default available Android emulator.
#
# Behaviour:
#   - If an emulator/device is already connected, it is reused.
#   - Otherwise the first AVD reported by `emulator -list-avds` is started
#     (override with AVD_NAME=<avd>).
#   - The debug build is then compiled, installed, and launched.
#
# Prerequisites: JDK 17 and an Android SDK with `platform-tools` and
# `emulator`. The SDK is taken from ANDROID_HOME / ANDROID_SDK_ROOT,
# then local.properties (sdk.dir), then the usual default locations.

set -euo pipefail

cd "$(dirname "$0")"

PACKAGE_ID="com.zaplink"
ACTIVITY="com.zaplink/.MainActivity"
APK="app/build/outputs/apk/debug/app-debug.apk"
BOOT_TIMEOUT_SECONDS=180
DEVICE_TIMEOUT_SECONDS=120

log() {
    printf '[run.sh] %s\n' "$*"
}

fail() {
    printf '[run.sh] ERROR: %s\n' "$*" >&2
    exit 1
}

# ---------------------------------------------------------------- SDK ----
find_sdk() {
    local candidate
    for candidate in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}"; do
        if [ -n "$candidate" ] && [ -x "$candidate/platform-tools/adb" ]; then
            printf '%s' "$candidate"
            return 0
        fi
    done

    if [ -f local.properties ]; then
        candidate="$(sed -n 's/^sdk\.dir=//p' local.properties | head -n 1 | sed 's/\\ / /g')"
        if [ -n "$candidate" ] && [ -x "$candidate/platform-tools/adb" ]; then
            printf '%s' "$candidate"
            return 0
        fi
    fi

    for candidate in "$HOME/Android/Sdk" "$HOME/Library/Android/sdk" \
        "/opt/android-sdk" "/usr/lib/android-sdk"; do
        if [ -x "$candidate/platform-tools/adb" ]; then
            printf '%s' "$candidate"
            return 0
        fi
    done

    return 1
}

SDK_DIR="$(find_sdk)" || fail "Android SDK not found. Set ANDROID_HOME (or sdk.dir in local.properties)."
export ANDROID_HOME="$SDK_DIR"
ADB="$SDK_DIR/platform-tools/adb"
EMULATOR="$SDK_DIR/emulator/emulator"
[ -x "$ADB" ] || fail "adb not found at $ADB"
[ -x "$EMULATOR" ] || fail "emulator binary not found at $EMULATOR"
command -v java >/dev/null 2>&1 || fail "java not found on PATH (JDK 17 required)."

# ------------------------------------------------------------- Device ----
# Prints the serial of the first device in state "device", or nothing.
find_device() {
    "$ADB" devices 2>/dev/null \
        | awk 'NR > 1 && $2 == "device" { print $1; exit }'
}

wait_for_device() {
    local deadline=$((SECONDS + DEVICE_TIMEOUT_SECONDS)) serial
    while [ "$SECONDS" -lt "$deadline" ]; do
        serial="$(find_device)"
        if [ -n "$serial" ]; then
            printf '%s' "$serial"
            return 0
        fi
        sleep 2
    done
    return 1
}

wait_for_boot() {
    local serial="$1" deadline=$((SECONDS + BOOT_TIMEOUT_SECONDS))
    while [ "$SECONDS" -lt "$deadline" ]; do
        if [ "$("$ADB" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then
            return 0
        fi
        sleep 2
    done
    return 1
}

"$ADB" start-server

SERIAL="$(find_device || true)"
if [ -n "$SERIAL" ]; then
    log "Using already-connected device: $SERIAL"
else
    AVD="${AVD_NAME:-}"
    if [ -z "$AVD" ]; then
        AVD="$( "$EMULATOR" -list-avds 2>/dev/null | head -n 1 )"
    fi
    [ -n "$AVD" ] || fail "No device connected and no AVD found (emulator -list-avds is empty)."
    case "$("$EMULATOR" -list-avds 2>/dev/null)" in
        *"$AVD"*) ;;
        *) fail "AVD '$AVD' not found. Available: $($EMULATOR -list-avds | tr '\n' ' ')" ;;
    esac

    log "No device connected; starting emulator AVD '$AVD'..."
    nohup "$EMULATOR" -avd "$AVD" \
        >>"${TMPDIR:-/tmp}/zaplink-emulator-$AVD.log" 2>&1 &
    disown

    SERIAL="$(wait_for_device)" || fail "Timed out waiting for emulator '$AVD' to appear in 'adb devices'."
    log "Emulator is up: $SERIAL"
fi

wait_for_boot "$SERIAL" || fail "Timed out waiting for '$SERIAL' to finish booting (sys.boot_completed != 1)."
log "Device '$SERIAL' booted."

# --------------------------------------------------------------- Build ----
log "Compiling debug build..."
./gradlew assembleDebug

[ -f "$APK" ] || fail "Expected APK not found at $APK after build."

log "Installing $APK on $SERIAL..."
"$ADB" -s "$SERIAL" install -r "$APK"

# -------------------------------------------------------------- Launch ----
log "Launching $ACTIVITY..."
"$ADB" -s "$SERIAL" shell am start -W -n "$ACTIVITY"

log "Done: ZapLink launched on $SERIAL."
#adb forward tcp:8080 tcp:8080
