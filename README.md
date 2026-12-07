<p align="center"><img src="fastlane/metadata/android/en-US/images/icon.png" width="96" alt="NetBlockr logo"></p>

# NetBlockr for Android

Block ads and trackers on every app, on your phone. No account, nothing leaves the phone, and it's open source. The Android companion to [NetBlockr](https://github.com/dotaziz/netblockr).

> **On a computer?** [NetBlockr for desktop](https://github.com/dotaziz/netblockr) blocks the same lists on Linux, macOS and Windows through the hosts file and DNS.

- **Ads and trackers, everywhere.** Blocked in every app and browser, not just one. Malware sites too. Turn on fake news, gambling and adult content blocking with a tap.
- **Websites and social media.** Block any website you like, or pick social media site by site: Facebook, Instagram, WhatsApp, Threads, X, Reddit, LinkedIn, TikTok, Snapchat, Pinterest, Tumblr, Twitch, Bluesky and dating sites.
- **Schedules.** Decide when sites open and when they don't, like LinkedIn on weekdays 19:00 to 20:00, or YouTube closed on school nights. Pause a schedule without deleting it.
- **Ready-made starting points.** Ads & trackers only, Light, Home, Focus and Kids fill in the setup for you.
- **Locks for families and focus.** No lock, a password lock, or a computer lock that only a computer can undo. Optionally close web browsers while locked.
- **Always allowed.** Keep a website reachable even if a list blocks it.
- **Activity.** See what was blocked today and this week.
- **Safe search** is forced on Google, Bing and DuckDuckGo, and browsers' built-in encrypted DNS is blocked so the filter can't be skipped.
- **Technical mode.** For people who want the details: DNS provider (Quad9, Cloudflare, Google, OpenDNS, CleanBrowsing, AdGuard, your network's or your own servers), blocklist names, counts and updates, patterns in the allowed list, raw blocked domains in the activity log, and the state of every protection.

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

Open NetBlockr and follow the short guided setup:

1. **Welcome.**
2. **Allow filtering.** Android asks once to let NetBlockr filter the phone.
3. **Choose what to block.** Ads and trackers are always on; add categories, social media and your own websites.
4. **Lock (optional).** Pick no lock, a password lock or a computer lock. Locking walks you through the guard that stops NetBlockr being switched off (**Settings → Accessibility → NetBlockr**; if it's greyed out, **Settings → Apps → NetBlockr → ⋮ → Allow restricted settings**) and the protection that stops it being uninstalled.

After that the app has four tabs:

- **Home**: whether you're protected, what was blocked, and quick actions.
- **Schedules**: when social media and your own websites open and close. Schedules can be paused.
- **Activity**: what was blocked and when.
- **Settings**: what to block, your blocked websites, always allowed websites, lock and protection, and Technical mode.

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
