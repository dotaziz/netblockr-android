<p align="center"><img src="fastlane/metadata/android/en-US/images/icon.png" width="96" alt="NetBlockr logo"></p>

# NetBlockr for Android

Block ads and trackers in every app on your phone. No account, nothing leaves the phone, open source.

On a computer? Use [NetBlockr for desktop](https://github.com/dotaziz/netblockr).

## Features

- **Ads and trackers** blocked everywhere, plus malware.
- **Websites and social media**: block any site, or pick social apps one by one.
- **Schedules**: choose when sites open and when they're blocked.
- **Locks**: none, a password, or a computer lock for families and focus.
- **Activity**: see what was blocked.
- **Technical mode** (optional): DNS provider, blocklists, raw domains and system state.

## Install

From F-Droid (coming soon), or build it with a phone connected over ADB:

```sh
scripts/install.sh
```

Needs the Android SDK and JDK 17.

## Use

Open the app and follow the short setup. You can also open it by dialing `*#*#6382#*#*`.

There is no password reset. A forgotten password needs safe mode or a factory reset.

## How it works

A local VPN carries only DNS lookups. Blocked names resolve to `0.0.0.0`; everything else goes to your DNS provider (Quad9 by default). Lists come from GitHub and refresh weekly. When locked, an accessibility service guards the Settings screens that would switch NetBlockr off, and device admin stops it being uninstalled.

## Computer lock

```sh
scripts/setup.sh unlock    # reopen the setup on the phone
scripts/setup.sh off       # switch off (on to switch back)
scripts/setup.sh status
scripts/remove.sh          # uninstall
```

Personal builds can be hardened in `local.properties`: `netblockr.alwaysBlocked`, `netblockr.alwaysCategories`, `netblockr.forceLock`, `netblockr.hideIcon`.

## Limits

- Safe mode and factory reset get around it.
- Apps with hard-coded DNS servers aren't covered.
- Play Protect may flag it (accessibility service plus device admin).

## Credits

Blocklists by [StevenBlack/hosts](https://github.com/StevenBlack/hosts) and [Sinfonietta/hostfiles](https://github.com/Sinfonietta/hostfiles) (MIT).

## License

[MIT](LICENSE)
