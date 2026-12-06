<p align="center"><img src="fastlane/metadata/android/en-US/images/icon.png" width="96" alt="NetBlockr logo"></p>

# NetBlockr for Android

A system-wide content blocker for Android that parents and non-technical people can set up in a few minutes, and that stays on. The Android companion to [NetBlockr](https://github.com/dotaziz/netblockr).

> **On a computer?** [NetBlockr for desktop](https://github.com/dotaziz/netblockr) blocks the same lists on Linux, macOS and Windows through the hosts file and DNS.

- **StevenBlack lists, your choice.** Ads and malware are always blocked; add fake news, gambling and adult content from the [StevenBlack hosts](https://github.com/StevenBlack/hosts) lists.
- **Social media, site by site.** Block any of Facebook, Instagram, WhatsApp, Threads, X, Reddit, LinkedIn, TikTok, Snapchat, Pinterest, Tumblr, Twitch, Bluesky and dating sites.
- **Profiles.** Home, Focus, Kids, Work and Guest fill in the setup for you.
- **Schedules.** Open or block sites at set times, like LinkedIn on weekdays 19:00–20:00.
- **Whitelist and DNS provider.** Quad9, Cloudflare, Google, OpenDNS, CleanBrowsing, AdGuard, your network's DNS or your own.
- **Activity log.** See what was blocked and when.
- **Safe search** is forced on Google, Bing and DuckDuckGo, and browsers' built-in encrypted DNS (DoH) is blocked so the filter can't be skipped.
- **Three lock modes**, chosen during setup:
  - **No lock**: an on/off switch, and the setup can be edited any time.
  - **Password lock**: changing or switching off needs your password, on the phone.
  - **Computer lock**: only a computer over ADB can change, switch off or remove it, plus your password if you set one.

## How it works

NetBlockr runs a local VPN that only carries DNS lookups (plus traffic to known encrypted-DNS servers, which is dropped). All other traffic goes straight to the network. Blocked names resolve to `0.0.0.0`; everything else goes to your DNS provider, with Quad9 as fallback. The lists are downloaded from GitHub on first start and refreshed weekly. No accounts, no analytics.

When the setup is locked, an accessibility service guards the Settings screens that would turn NetBlockr off (uninstall, deactivate, force stop, VPN disconnect, Private DNS), and can close web browsers if you choose. It reads screen text only inside Settings and the package installer, and never stores it. Device admin stops it being uninstalled from the phone.

## Install

From F-Droid (coming soon), or build it yourself with a phone connected over ADB:

```sh
scripts/install.sh    # build, install and protect
```

Building needs the Android SDK and a JDK 17 (Gradle finds it automatically).

## Set up

Open NetBlockr and follow the steps: allow the filter, pick a profile, adjust lists, social media, schedules and DNS, then choose a lock mode. The lock step walks you through the guard (**Settings → Accessibility → NetBlockr**; if it's greyed out, **Settings → Apps → NetBlockr → ⋮ → Allow restricted settings**) and uninstall protection.

For the computer lock, `scripts/protect.sh` also sets always-on VPN and turns Private DNS off over ADB.

### Opening NetBlockr

Tap its icon, or dial `*#*#6382#*#*` (6382 spells NETB) in the Phone app. The dialer code also works in builds without an icon, as does `scripts/setup.sh open` from a computer.

There is no password reset. A forgotten password can only be escaped with safe mode or a factory reset.

## Computer lock: change or remove it

```sh
scripts/setup.sh unlock          # reopen the setup on the phone (asks for the password)
scripts/setup.sh off             # switch protection off (asks for the password); on to switch back
scripts/setup.sh browsers-block  # close web browsers when they open (browsers-allow to undo)
scripts/setup.sh status
scripts/setup.sh log             # recent activity
scripts/setup.sh open            # open the app (for builds without an icon)
scripts/remove.sh                # uninstall (asks for the password)
```

### Personal builds

`local.properties` (not tracked) can harden your own build:

```properties
netblockr.alwaysBlocked=twitter,reddit          # social sites that can never be unblocked
netblockr.alwaysCategories=fakenews,gambling,porn  # lists that can never be turned off
netblockr.forceLock=true                        # computer lock is the only lock mode
netblockr.hideIcon=true                         # no launcher icon; open with *#*#6382#*#* or scripts/setup.sh open
```

Site keys: `facebook`, `instagram`, `whatsapp`, `threads`, `twitter`, `reddit`, `linkedin`, `tiktok`, `snapchat`, `pinterest`, `tumblr`, `twitch`, `bluesky`, `dating`, `other`. Category keys: `fakenews`, `gambling`, `porn`.

## Limits

- Safe mode starts the phone without third-party apps, so the guard isn't running there.
- A factory reset removes everything.
- Apps with their own hard-coded DNS servers outside the list of known encrypted-DNS providers aren't covered.
- Google Play Protect may flag the app, because it combines an accessibility service with a device admin.

## Credits

Blocklists by [StevenBlack/hosts](https://github.com/StevenBlack/hosts) and [Sinfonietta/hostfiles](https://github.com/Sinfonietta/hostfiles) (MIT).

## License

[MIT](LICENSE)
