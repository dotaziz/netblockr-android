# NetBlockr UI

Positioning: **an on-device ad and tracker blocker that anyone can set up in a minute**, with site
blocking, schedules and locks for families and focus, and a technical mode for people who want the details.

## Two audiences, one app
- **Everyday mode (default).** Plain words, no explanations needed. Never show: DNS, VPN, StevenBlack,
  hosts, domains counts, ADB, accessibility, device admin, resolver, upstream, DoH. Say instead:
  "Ads & trackers", "Websites", "Apps", "Protection", "Lock", "Stop it being switched off", "Stop it being uninstalled".
- **Technical mode** (opt-in, Settings → Technical mode, `Nb.technical` / `state.technical`). Adds: raw
  domains and block reasons, DNS provider and custom servers, allowed list (whitelist with globs),
  blocklist names and counts, list refresh, filter/VPN/guard/admin states, ADB commands. Wrap extras in
  `TechnicalOnly { }`. Technical mode adds detail; it never removes everyday features.

## Copy
- Short. A screen title plus at most one lead sentence. No paragraphs explaining how things work.
- Verbs on buttons ("Block a website", "Add schedule", "Turn on"). Sentence case. No em dashes.
- Time as 24h `time(minute)` from Common.kt; days as Mon..Sun.

## Visual rules (inspired by RunIt)
1. White canvas (`Nb.colors.canvas`), ink text (`ink`, `inkMuted`, `inkFaint`). Headings 600, tight tracking.
2. Emphasis via tinted `Panel(tone)`, not shadows. Cards are `NbCard` (white, 1px border, radius lg).
3. Big radii: panels `xl` (28), cards `lg` (20), inputs 16, buttons and labels full pills.
4. `Eyebrow` pill labels open sections; `Kicker` for small uppercase group captions; `SectionIntro` for intros.
5. Maroon (`Tone.Maroon`, `ButtonStyle.Primary`) for primary action and active state. Navy (`Tone.Navy`) as
   at most one strong anchor surface per screen. Other tones by meaning: Green = protected/allowed,
   Coral = ads & trackers/blocked, Blue = social, Sun = schedules/attention, Lavender = your own sites,
   Neutral = misc. No gradients.
6. **Icons only where they're necessary or standard.** Bottom navigation (icon + label), back, close,
   remove (×), row chevron, add (+) on add actions, copy, external links, and a warning glyph on real
   alerts. Don't decorate: no icon tiles beside rows, no icons on every label, stat or status. Meaning
   comes first from words, type weight, colour and layout.
7. `PillButton` (shrinks on press), `ChoicePill`/`PillFlow` for multi-select (selected = tinted fill and border), `FilterTabs` for tab filters,
   `SwitchRow` for toggles, `RowDivider` between rows in a card, `StatTile` for numbers, `EmptyState` for empties.
8. Gentle motion: `FadeIn(index)` on sections, never on every item of long lists.
9. Spacing: gutter 20 (`ScreenColumn` applies it), section gap 20-28, card padding 16-24, hit targets ≥ 44dp.

## Structure
- `Shell.kt`: `AppState`, `AppActions`, tabs (Home, Schedules, Activity, Settings), `BlockKind` labels.
- One file per screen: `Home.kt`, `Schedules.kt` (+ `ScheduleEditor.kt`), `Activity.kt`, `Settings.kt`, `Setup.kt`.
- `Components.kt` and `Theme.kt` are shared: extend, don't fork. `Common.kt`: `Protections`, `Logo`,
  `PasswordField`, `PasswordDialog`, `time()`.
- A locked setup (`state.locked`) is read-only: show what's set, hide edit controls, offer
  "Unlock" (password lock, `PasswordDialog` + `actions.unlock`) or the computer note (ADB lock, technical mode
  shows `scripts/setup.sh unlock`).
