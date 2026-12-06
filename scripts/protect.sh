#!/usr/bin/env bash
# Lock NetBlockr onto the phone connected over ADB: uninstall protection, VPN permission,
# always-on VPN and Private DNS off. Works for F-Droid installs too.
set -euo pipefail
PKG=io.github.dotaziz.netblockr
adb shell dpm set-active-admin --user 0 $PKG/.AdminReceiver 2>&1 | grep -v already || true
adb shell appops set $PKG ACTIVATE_VPN allow
adb shell settings put secure always_on_vpn_app $PKG
adb shell settings put secure always_on_vpn_lockdown 0
adb shell settings put global private_dns_mode off
"$(dirname "$0")/setup.sh" status
