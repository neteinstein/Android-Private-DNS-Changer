# Privacy policy: Private DNS Changer

_Last updated: 3 November 2026_

Private DNS Changer ("the app") is an open-source Android app that turns the system's Private DNS
setting on and off. This policy explains what the app does with data. In short: **it collects
nothing, and it cannot send anything off your device.**

## What the app stores

On your device only, in the app's private storage:

- the DNS provider hostname you chose for the widget and Quick Settings tile;
- any custom provider hostnames you added.

The app also reads and writes two Android system settings, `private_dns_mode` and
`private_dns_specifier`. These are the same settings that *Settings → Network → Private DNS* changes.

## What the app collects or shares

Nothing. The app has no internet permission, so it cannot transmit data. It contains no analytics,
crash reporting, advertising or sign-in SDKs. It does not use an advertising ID, and it does not
have accounts.

## Your DNS queries

When Private DNS is on, Android sends your device's DNS queries to the provider you chose
(for example Cloudflare, Google, Quad9, AdGuard, Mullvad or NextDNS). That traffic goes directly
from Android to the provider. It never passes through the app or its developer. Each provider's
own privacy policy applies to it.

## Permissions

- `WRITE_SECURE_SETTINGS`: needed to change Private DNS. You grant it yourself, once, with an `adb`
  command; the app cannot grant it to itself.
- `ACCESS_NETWORK_STATE`: lets the optional "revert to Automatic when DNS fails" feature (off by
  default) read whether Android considers your connection working. It does not give the app network
  access, and the app never sends or inspects your traffic.
- `POST_NOTIFICATIONS`: used only to tell you when that optional feature switched Private DNS to
  Automatic.
- `RECEIVE_BOOT_COMPLETED`: restarts that optional feature after a reboot.
- `WAKE_LOCK`, `FOREGROUND_SERVICE`: added by Android's WorkManager library, which the home screen
  widget framework (Jetpack Glance) and the optional feature use to schedule work. They do not give
  the app network access.

## Backups

Android may include the app's settings (your chosen hostnames) in your device's own backup to
your Google Account, under Google's terms. The developer never receives this backup.

## Children

The app is not directed at children and collects no data from anyone.

## Changes and contact

This policy is published at https://neteinstein.github.io/Private-DNS-Changer/privacy-policy/ and linked from the app.
If it changes, the new version will be published at the same address with a new date.
Questions: open an issue at https://github.com/neteinstein/Private-DNS-Changer/issues.
