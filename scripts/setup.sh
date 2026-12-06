#!/usr/bin/env bash
# Control NetBlockr over ADB: scripts/setup.sh unlock|lock|on|off|browsers-allow|browsers-block|open|status|log
# Unlocking, switching off and allowing browsers ask for the lock password when one is set.
set -euo pipefail
PKG=io.github.dotaziz.netblockr
# adb shell re-parses arguments on the phone, so values are single-quoted for its shell.
quote() { local q="'\\''"; printf "'%s'" "${1//\'/$q}"; }
needs_password=false
case "${1:-status}" in
    unlock) extra=(--ez locked false); needs_password=true ;;
    lock) extra=(--ez locked true) ;;
    on) extra=(--ez enabled true) ;;
    off) extra=(--ez enabled false); needs_password=true ;;
    browsers-allow) extra=(--ez block_browsers false); needs_password=true ;;
    browsers-block) extra=(--ez block_browsers true) ;;
    open) adb shell am start -n $PKG/.MainActivity >/dev/null && echo "Opened NetBlockr on the phone."; exit 0 ;;
    status) extra=() ;;
    log) extra=(--ez log true) ;;
    *) echo "Usage: $0 unlock|lock|on|off|browsers-allow|browsers-block|open|status|log" >&2; exit 1 ;;
esac
if $needs_password; then
    read -rsp "NetBlockr password (Enter if none): " password; echo
    [ -n "$password" ] && extra+=(--es password "$(quote "$password")")
fi
# A short background allowance lets the receiver start the filter even with the screen locked.
adb shell cmd deviceidle tempwhitelist -d 15000 $PKG >/dev/null
# Print the receiver's reply (the text between data=" and the closing quote, possibly multi-line).
reply=$(adb shell am broadcast -n $PKG/.ControlReceiver "${extra[@]}" | sed -n '/data="/,$p' | sed '1s/.*data="//; $s/"$//')
echo "$reply"
case "$reply" in error=*) echo "Refused: wrong or missing password." >&2; exit 1 ;; esac
[ "${1:-}" = unlock ] && echo "Unlocked: open NetBlockr on the phone to change the setup, then save it." || true
