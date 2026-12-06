#!/usr/bin/env bash
# Build NetBlockr from source, install it on the phone connected over ADB and protect it.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew assembleRelease -q -Pnetblockr.selfSign
adb install -r app/build/outputs/apk/release/app-release.apk
scripts/protect.sh
