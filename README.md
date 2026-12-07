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

**[Download the latest APK](https://github.com/dotaziz/netblockr-android/releases/latest)**, open it on your phone and allow the install. F-Droid is coming soon.

Or build it with a phone connected over ADB:

```sh
scripts/install.sh
```

Needs the Android SDK and JDK 17.

## Use

Open the app and follow the short setup. You can also open it by dialing `*#*#6382#*#*`.

There is no password reset. A forgotten password needs safe mode or a factory reset.

## Privacy

NetBlockr doesn't collect anything. There's no account, no analytics, no ads and no tracking. What it blocks is logged only on your phone, and it never leaves it. The only thing NetBlockr downloads is the blocklists, from GitHub, once a week.

## How it works

NetBlockr runs a local VPN on the phone that only carries DNS lookups, the step where an app asks for a website's address. Your actual traffic doesn't pass through it and goes straight to the network. Traffic to known encrypted-DNS servers is routed into the VPN and dropped, so apps and browsers can't skip the filter.

Each lookup is checked against the blocklists, your own blocked websites and your schedules. Blocked names get `0.0.0.0`, so the ad, tracker or site never loads. Everything else goes to your DNS provider, Quad9 unless you pick another. Safe search is forced on Google, Bing and DuckDuckGo.

The lists are [StevenBlack's hosts](https://github.com/StevenBlack/hosts), downloaded on first start and refreshed weekly.

When the setup is locked, an accessibility service guards the Settings screens that would turn NetBlockr off (uninstall, deactivate, force stop, VPN disconnect, Private DNS), and can close web browsers if you choose. It reads screen text only inside Settings and the package installer, and never stores it. Device admin stops it being uninstalled from the phone.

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
