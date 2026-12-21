#!/usr/bin/env bash
# Push Phase 1 model files and compatibility vectors to the running emulator/device.
# Usage: ANDROID_SERIAL=emulator-5556 benchmarks/android/push_vectors.sh
# Set ANDROID_SERIAL explicitly: adb may have more than one device attached.
# Requires: app installed and launched at least once (so its external files dir exists),
#           adb on PATH, and models already fetched into .tools/models/.
set -euo pipefail

ADB="${ADB:-adb}"
SERIAL="${ANDROID_SERIAL:?Set ANDROID_SERIAL (for example emulator-5556) so the files go to the right device}"
PKG="com.memento.app"
# Use the app's own external files root. Do not create a subdirectory from the shell: on API 36
# a shell-created subdirectory keeps shell-only traversal permissions and the app cannot read it.
# The app must have been launched once so its external files directory exists (owner = app UID).
DEST="/sdcard/Android/data/${PKG}/files"

"$ADB" -s "$SERIAL" shell test -d "$DEST" || { echo "Missing $DEST — install and launch the app once first." >&2; exit 1; }
"$ADB" -s "$SERIAL" push benchmarks/android_vectors/. "$DEST"/
"$ADB" -s "$SERIAL" push .tools/models/sensevoice-small/sensevoice_small_q8.tflite "$DEST"/
"$ADB" -s "$SERIAL" push .tools/models/whisper-tiny/whisper_tiny_30s_i8.tflite "$DEST"/
"$ADB" -s "$SERIAL" shell ls -l "$DEST"
