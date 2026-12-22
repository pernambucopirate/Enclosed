<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="96" alt="Enclosed icon">

# Enclosed

**A free, private and hard-to-bypass app blocker for Android.**

[Português (Brasil)](README.pt-BR.md) · [Privacy](PRIVACY.md) · [Contributing](CONTRIBUTING.md) · [License: GPL-3.0](LICENSE)

</div>

Enclosed blocks the apps (and websites) that steal your time by combining **daily time limits**, **open limits**
and **blocking periods** — with focus sessions, a "stay off your phone" mode, usage statistics and a
**Strict Mode** designed so you can't turn it off on impulse.

- 🔒 **Nothing leaves your device.** No Internet permission, no ads, no analytics, no account.
- 📱 **Android 7.0 or newer**, phones, tablets, foldables and landscape screens.
- 🌍 **10 languages:** English, Português, Español, 中文（简体）, हिन्दी, Français, العربية, বাংলা, Русский, اردو.
- 🌑 Pure black (AMOLED) Material 3 interface with your system colors (Android 12+).

## Screenshots

<table>
<tr>
<td align="center"><img src="docs/screenshots/01-home.png" width="200" alt="Home screen"><br><sub>Home: protection status, rules and focus</sub></td>
<td align="center"><img src="docs/screenshots/02-statistics.png" width="200" alt="Statistics screen"><br><sub>Statistics: today and the last 7 days</sub></td>
<td align="center"><img src="docs/screenshots/03-statistics-details.png" width="200" alt="Statistics details"><br><sub>Usage by purpose, goal and most used apps</sub></td>
<td align="center"><img src="docs/screenshots/04-strict-mode.png" width="200" alt="Strict Mode screen"><br><sub>Strict Mode, with duration choice</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/05-usage-purposes.png" width="200" alt="Usage purposes screen"><br><sub>Usage purposes: what you're going to do when opening apps</sub></td>
<td align="center"><img src="docs/screenshots/06-blocking-period.png" width="200" alt="Blocking screen"><br><sub>Blocking screen when a rule is active</sub></td>
<td align="center"><img src="docs/screenshots/07-stay-off-phone.png" width="200" alt="Stay Off Your Phone screen"><br><sub>Stay Off Your Phone, with the pinned timer</sub></td>
<td></td>
</tr>
</table>

## Features

| | |
|---|---|
| **Rules** | Group apps (e.g. social media) with a daily time limit (*shared* or *per app*), a daily **open limit** and/or **blocking periods** (they can cross midnight). Whatever comes first blocks. |
| **Websites** | Each rule also blocks its apps' websites (instagram.com, youtube.com, tiktok.com…) plus any address you add, in Chrome, Firefox, Edge, Brave, Opera, Samsung Internet, DuckDuckGo and Vivaldi. Time on those sites counts toward the limit. |
| **Pause before opening** | A breathing screen with a countdown (5–30 s) before the app opens — continue or give up. |
| **Usage purposes** | Ask "what are you going to do?" when opening apps like ChatGPT or YouTube, and see time split into studying, working, killing time… Productive time can be excluded from your daily goal. |
| **Focus now** | Block chosen apps right away for any duration, also from a Quick Settings tile. |
| **Stay Off Your Phone** | Lock the whole phone for a while, except calls and up to 3 apps, with a pinned timer screen and optional battery saver. |
| **Statistics** | Screen time (only while the screen is on and unlocked), unlocks, blocks, 7-day chart, most used apps, picture-in-picture time, daily goal and streak. |
| **Hidden notifications** | Notifications from blocked apps are snoozed and come back when the block ends. |
| **Strict Mode** | For a period you choose, rules can only get stricter and every Settings screen that could disable Enclosed is closed immediately. Changing the clock doesn't help. |
| **Device Owner (optional)** | Blocked apps are suspended by Android itself; safe mode, uninstalling, date/time changes and USB debugging are blocked during Strict Mode. |

## Install

Download `Enclosed.apk` from the [Releases](https://github.com/pernambucopirate/Enclosed/releases) page and open it,
or install it from a computer:

```bash
adb install -r Enclosed.apk
```

> Some Android versions show **"Restricted setting"** when enabling Accessibility for apps installed outside a store:
> open *App info → ⋮ → Allow restricted settings* and try again. Installing with `adb` usually avoids this.

## First setup

Open Enclosed: the **Set up in 1 minute** card takes you to each screen.

1. **Usage access** — measures screen time.
2. **Accessibility** → *Enclosed · Protection* — detects and blocks the open app.
3. **Uninstall protection** (device administrator) — recommended.
4. **Unrestricted battery** — keeps the system from pausing Enclosed.
5. **Notification access** — optional, to hide notifications of blocked apps.

**Accessibility always on (recommended).** Android sometimes turns off Accessibility for sideloaded apps.
Run this once with the phone connected by USB and Enclosed will turn it back on by itself (this also enables
the battery saver option of *Stay Off Your Phone*):

```bash
adb shell pm grant io.github.pernambucopirate.enclosed android.permission.WRITE_SECURE_SETTINGS
```

**Device Owner (optional, maximum shielding).** Temporarily remove all accounts in *Settings → Passwords & accounts*,
then run:

```bash
adb shell dpm set-device-owner io.github.pernambucopirate.enclosed/.service.AdminReceiver
```

Add your accounts back afterwards. To undo it: *Protection tab → Remove Device Owner* (outside Strict Mode).

> ⚠️ Strict Mode has no off switch until the deadline. The only real way out is waiting or a factory reset.
> Choose durations carefully.

## Older Android versions

Everything works from Android 7.0, with a few differences imposed by the system:

| Android | Difference |
|---|---|
| 7.x | Notifications of blocked apps are dismissed instead of snoozed; picture-in-picture is not tracked. |
| 7.x – 8.x | Screen time counts the foreground app even with the screen locked (newer versions only count real screen time). |
| 7.x – 12 | Language is chosen inside the app (Android 13+ also shows it in *Settings → App languages*). The Quick Settings tile must be added manually. |

## Build from source

Requirements: JDK 17 and the Android SDK (Android Studio does both).

```bash
git clone https://github.com/pernambucopirate/Enclosed.git
cd Enclosed
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Without a signing key the release build is signed with the debug key. To use your own key, create
`app/keystore.properties` (it is ignored by Git):

```properties
storeFile=release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

The GitHub Actions workflow builds the APK on every push and publishes a Release when you push a `v*` tag.
To sign it there, add the secrets `ENCLOSED_KEYSTORE_BASE64`, `ENCLOSED_KEYSTORE_PASSWORD`,
`ENCLOSED_KEY_ALIAS` and `ENCLOSED_KEY_PASSWORD`.

### Project structure

```
app/src/main/java/io/github/pernambucopirate/enclosed/
  core/      pure logic (rules engine, usage accumulator, sites) — testable without Android
  data/      state (Store), usage, permissions, Device Owner policy
  i18n/      language selection and localized formatting
  service/   Accessibility service, notifications, admin, Quick Settings tile, watchdog
  ui/        Jetpack Compose screens
```

## Known limitations

- Browsers not listed above don't get websites blocked (block the whole browser in a rule if needed).
- If a browser changes its address bar in an update, website blocking in it may stop until Enclosed is updated.
- During Strict Mode, Enclosed can only be updated with `adb install -r` (the package installer is blocked).
- Don't enable Android's "Advanced Protection" mode: it turns off Accessibility for apps that aren't accessibility tools.

## Support the project

I created this project for myself and, after using it, decided to share it with others. Thank you for using it.

- ☕ [Ko-fi](https://ko-fi.com/pernambucopirate)
- 🇧🇷 Pix: `7794a7c2-b1c8-4f7a-af95-3ae05116a46c`

## License

Enclosed is free software: you can redistribute it and/or modify it under the terms of the
[GNU General Public License v3.0](LICENSE) or (at your option) any later version.
