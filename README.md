# Private DNS Changer

One-tap on/off for Android's **Private DNS**, set to a provider you choose in advance.

- **Home screen widget:** tap to turn Private DNS on (using your chosen provider) or off.
- **Quick Settings tile:** the same toggle in the buttons above the notification list.
- **In-app:** pick the provider (Cloudflare, Google, Quad9, Mullvad, Control D, AdGuard, DNS4EU, DNS.SB, CleanBrowsing, OpenDNS, ad-blocking and family filters, a NextDNS configuration ID or your own hostname) and use the big on/off switch. The *No ads*, *No malware* and *No adult content* chips narrow the list to the providers that block all of the selected topics.
- **Favourites:** star providers; a tap on the widget or tile can step through them, and the 2×2 widget lists them.
- **Pause:** Private DNS off for 5 min, 15 min or 1 h, then back on by itself (from the app, a launcher shortcut or automation).
- **Network rules:** e.g. off on Wi-Fi, your provider on mobile data or while a VPN is on.
- **Safe switching:** after you pick a provider the app watches Android test it, and switches back if the connection stops working. The main screen shows whether the provider in use is answering.
- **Launcher shortcuts and automation** (Tasker, MacroDroid), protected by a token.
- English and Portuguese.

Built with Kotlin, Jetpack Compose (Material 3), Hilt, DataStore and the Gradle Kotlin DSL with a version catalog (AGP 9.5, Kotlin 2.4, Gradle 9.8).

## Demo

[![Private DNS Changer demo: grant the permission once over ADB, then toggle Private DNS in one tap](docs/demo/brag.gif)](docs/demo/brag.mp4)

*22-second launch video (animated preview; click for the full-quality MP4 with sound): the one-time `adb shell pm grant` command, the in-app switch and provider list, then the widget and Quick Settings tile. Made with [/brag](https://github.com/latent-spaces/brag); the source scene and render scripts are in [`docs/demo/source`](docs/demo/source).*

The terminal command shown in the video is the only setup the app needs:

```sh
adb shell pm grant org.neteinstein.privatednschanger android.permission.WRITE_SECURE_SETTINGS
```

## Setup

Android only lets apps change Private DNS if they hold `WRITE_SECURE_SETTINGS`. Apps can't request that permission at runtime, so you grant it once over ADB:

1. Install the app.
2. Enable **USB debugging** on the phone and connect it to your computer.
3. Run:

   ```sh
   adb shell pm grant org.neteinstein.privatednschanger android.permission.WRITE_SECURE_SETTINGS
   ```

If the permission is missing, the app shows this command with a copy button.

> **Upgrading from an early build?** The package name changed from `com.neteinstein.privatednschanger`
> to `org.neteinstein.privatednschanger`, so Android treats it as a different app. Uninstall the old one,
> install the new one, and run the `pm grant` command above again (the old grant doesn't carry over).

### Notes

- The grant **survives reboots and app updates**. You lose it only if you uninstall the app, or clear its data and reinstall.
- **Xiaomi / MIUI / HyperOS:** also turn on *USB debugging (Security settings)* in Developer options. Without it, `pm grant` fails with a `SecurityException`.
- **No PC?** If [Shizuku](https://shizuku.rikka.app/) is running, tap *Grant with Shizuku* in the app: it runs the same `pm grant` command through Shizuku (after Shizuku's own prompt). On Android 11+ you can also use *Wireless debugging* and run the command from a terminal app on the phone.

## How it works

The app writes the hidden `Settings.Global` keys:

| Key | Values |
| --- | --- |
| `private_dns_mode` | `off`, `opportunistic` (Automatic), `hostname` |
| `private_dns_specifier` | provider hostname, e.g. `dns.google` |

It writes the specifier before the mode, so the system never switches to `hostname` mode with an empty host. See `PrivateDnsManager.kt`.

## Widget and Quick Settings tile

1. In the app, tap the provider you want. That's the one the widget and tile turn on.
2. Add the toggles:
   - **Widget:** tap *Add widget* in the app, or long-press the home screen → Widgets → Private DNS Changer. It works at 1×1 (icon only), 2×1 and wider (icon plus status) and 2×2 and taller (plus your favourite providers to pick from). It can be resized.
   - **Quick Settings tile:** tap *Add quick tile* in the app, or pull down Quick Settings → edit (pencil) → drag *Private DNS* into the active tiles.
3. Tap either one to switch between **Off** and **your provider** (or, with *Tap cycles through favourites* on, to step through your starred providers and then Off). Long-pressing the tile opens the app.

If the permission hasn't been granted yet, the widget shows *Setup needed*, the tile shows as unavailable, and tapping either one opens the app.

## Pause, rules and the connection check

- **Pause** turns Private DNS off and schedules a WorkManager job that brings the provider back. An
  ongoing notification counts down and has *Resume now*. Turning Private DNS on yourself ends the pause.
- **Network rules** (off by default) act when the default network changes type: Wi-Fi, mobile data,
  or a VPN on top of either (the VPN rule wins). A rule can turn Private DNS off or to Automatic; when
  you leave that network, your provider comes back. Rules only act when you move to another network,
  so a change you make yourself sticks until then. They match the network type only: matching a
  Wi-Fi network by name would need background location access.
- **The connection check** needs no internet permission: after a switch the app waits for Android to
  re-validate the network through the new provider (`NET_CAPABILITY_VALIDATED` plus
  `LinkProperties.privateDnsServerName`). If that doesn't happen within about 20 seconds while you
  are connected, it restores the previous setting.

## Automation

Turn on *Allow automation apps* in the app, then send an explicit broadcast, e.g. Tasker → *Send Intent*:

| Field | Value |
| --- | --- |
| Action | `org.neteinstein.privatednschanger.action.TURN_ON`, `TURN_OFF`, `SET_AUTOMATIC`, `TOGGLE`, `PAUSE` or `RESUME` |
| Extras | `token:<token from the app>`, optionally `host:dns.example.com` (TURN_ON) or `minutes:30` (PAUSE) |
| Package | `org.neteinstein.privatednschanger` |
| Class | `org.neteinstein.privatednschanger.automation.AutomationReceiver` |
| Target | Broadcast Receiver |

```sh
adb shell am broadcast -n org.neteinstein.privatednschanger/.automation.AutomationReceiver \
  -a org.neteinstein.privatednschanger.action.PAUSE --es token <token> --ei minutes 10
```

Broadcasts without the right token, or while automation is off, are ignored. *New token* invalidates the old one.

## Build

```sh
./gradlew assembleDebug                                    # APK in app/build/outputs/apk/debug/
./gradlew ktlintCheck :app:lintDebug                       # style + Android Lint
./gradlew :app:testDebugUnitTest :app:verifyRoborazziDebug # Robolectric tests + screenshots
./gradlew assembleRelease && ./scripts/verify-obfuscation.sh
```

Requires JDK 21 and Android SDK platform 37.2 (`scripts/setup-android-sdk.sh` installs it).

## CI/CD

PR checks (ktlint + Android Lint, debug build, minified release with an obfuscation check, unit and
screenshot tests, coverage), signed releases from `main` to GitHub Releases and optionally the Play
Console, a Conventional Commits PR-title check and Dependabot. See [CI_CD.md](CI_CD.md) for the
details and the secrets to set up.

## Play Store

The listing text, graphics, privacy policy and Play Console answers (including the `adb` instructions
for the app reviewer) are in [`store-listing/`](store-listing/README.md).
