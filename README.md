# Private DNS Changer

An Android app that switches the system **Private DNS** setting (Off / Automatic / a provider hostname) without digging through Settings. It also has a **Quick Settings tile** that toggles between Off and your last used provider.

Built with Kotlin, Jetpack Compose (Material 3), Hilt, DataStore and the Gradle Kotlin DSL with a version catalog (AGP 9.5, Kotlin 2.4, Gradle 9.8).

## Setup

Android only lets apps change Private DNS if they hold `WRITE_SECURE_SETTINGS`. Apps can't request that permission at runtime, so you grant it once over ADB:

1. Install the app.
2. Enable **USB debugging** on the phone and connect it to your computer.
3. Run:

   ```sh
   adb shell pm grant com.neteinstein.privatednschanger android.permission.WRITE_SECURE_SETTINGS
   ```

If the permission is missing, the app shows this command with a copy button.

### Notes

- The grant **survives reboots and app updates**. You lose it only if you uninstall the app, or clear its data and reinstall.
- **Xiaomi / MIUI / HyperOS:** also turn on *USB debugging (Security settings)* in Developer options. Without it, `pm grant` fails with a `SecurityException`.
- **No PC?** On Android 11+ you can use *Wireless debugging* and run the command from a terminal app on the phone, or grant it with [Shizuku](https://shizuku.rikka.app/).

## How it works

The app writes the hidden `Settings.Global` keys:

| Key | Values |
| --- | --- |
| `private_dns_mode` | `off`, `opportunistic` (Automatic), `hostname` |
| `private_dns_specifier` | provider hostname, e.g. `dns.google` |

It writes the specifier before the mode, so the system never switches to `hostname` mode with an empty host. See `PrivateDnsManager.kt`.

## Quick Settings tile

Add the **Private DNS** tile from the Quick Settings editor. On Android 13+ you can also use the *Add quick settings tile* button in the app. Tapping the tile toggles between Off and the last hostname you used. Long-pressing it opens the app. If the permission hasn't been granted, the tile shows as unavailable and opens the app when tapped.

## Build

```sh
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest lintDebug
```

Requires JDK 17+ and Android SDK platform 37.
