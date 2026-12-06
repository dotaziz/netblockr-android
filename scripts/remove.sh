#!/usr/bin/env bash
# The only way to remove a locked NetBlockr: over ADB, with the lock password if one is set.
set -euo pipefail
PKG=io.github.dotaziz.netblockr
# adb shell re-parses arguments on the phone, so values are single-quoted for its shell.
quote() { local q="'\\''"; printf "'%s'" "${1//\'/$q}"; }
read -rsp "NetBlockr password (Enter if none): " password; echo
extra=(--ez release true)
[ -n "$password" ] && extra+=(--es password "$(quote "$password")")
adb shell cmd deviceidle tempwhitelist -d 15000 $PKG >/dev/null
reply=$(adb shell am broadcast -n $PKG/.ControlReceiver "${extra[@]}")
if [[ "$reply" == *error=* ]]; then echo "Refused: wrong or missing password. Nothing was removed." >&2; exit 1; fi
adb shell settings delete secure always_on_vpn_app
adb shell settings delete secure always_on_vpn_lockdown
adb uninstall $PKG
