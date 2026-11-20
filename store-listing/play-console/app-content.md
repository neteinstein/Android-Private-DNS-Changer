# Play Console answers

What to enter in the Play Console forms that aren't part of the store listing text. You answer these
once per app, not per language.

The answers describe the app as built on 1 November 2026. Check them again whenever the merged
manifest gains a permission or a dependency starts sending data. In particular, the "no data
collected" answer depends on the app having **no `INTERNET` permission**.

Permissions in the merged release manifest at the time of writing (`processReleaseMainManifest`):

- **From the app:** `WRITE_SECURE_SETTINGS`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` and
  `POST_NOTIFICATIONS` (for the optional "revert to Automatic when DNS fails" feature, the network
  rules by type, the connection status and the pause countdown; none gives network access).
- **No location permission.** Network rules match the network *type* only (Wi-Fi, mobile data,
  VPN). Matching a Wi-Fi network by name was left out on purpose: Android only reveals the name to
  apps with (background) location access, which would need Play's background-location declaration.
- **From the Shizuku library (`dev.rikka.shizuku:api`):** `moe.shizuku.manager.permission.API_V23`.
  A permission defined by the Shizuku app, not Android; it is granted at install without a prompt
  and only lets the app talk to Shizuku, which asks the user again before allowing anything. It gives
  no network, location or personal-data access, so the data safety answers below are unaffected.
  The library also adds an exported `ShizukuProvider` protected by `INTERACT_ACROSS_USERS_FULL`
  (its standard setup), which only lets Shizuku hand the app its binder.
- **From WorkManager, used by Glance for the widget and the optional feature:** `WAKE_LOCK`,
  `FOREGROUND_SERVICE`.
- **AndroidX internal:** `…DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.

There is no `INTERNET`, no `AD_ID` and no `FOREGROUND_SERVICE_*` type permission.

## Create app

| Field | Answer |
| --- | --- |
| App name | `Private DNS Changer` (the listing title adds "& Widget", see `listings/en-US/title.txt`) |
| Default language | English (United States) – en-US |
| App or game | App |
| Free or paid | Free |
| Declarations | Accept the Developer Program Policies and US export laws (account owner) |

## Store settings

| Field | Answer |
| --- | --- |
| Category | **Tools** |
| Tags | Up to 5 from Play's list. The closest are: privacy, network tools, utilities, widgets |
| Contact email | **To fill in**: a public address you're happy to show on the listing (required) |
| Website | `https://github.com/neteinstein/Android-Private-DNS-Changer` (`contact-website.txt`) |
| Phone | Leave empty |
| External marketing | Leave on (default) |

## App content (Policy → App content)

### Privacy policy

URL: **https://neteinstein.github.io/Android-Private-DNS-Changer/privacy-policy/**

`.github/workflows/privacy-policy.yml` publishes `privacy-policy/index.html` there on GitHub Pages
whenever it changes on `main`. That needs one setting first: *Settings → Pages → Build and
deployment → Source = GitHub Actions*. Check that the URL opens before you enter it; Play rejects a
policy URL that doesn't load. The app also links to it from the footer of its main screen.

### App access

The app has no login. However, **its core function needs a one-time grant that a reviewer has to
make with `adb`**. Without the grant, the app only shows the setup card. Choose **"All or some
functionality is restricted"** and add one set of instructions:

- **Name:** `Grant WRITE_SECURE_SETTINGS (one-time, via adb)`
- **Username / password:** leave empty (no account)
- **Any other information:**

  > Private DNS Changer switches Android's Private DNS setting (Settings → Network → Private DNS).
  > Android only allows this to apps holding WRITE_SECURE_SETTINGS, which cannot be granted on the
  > device itself. After installing, connect the device with USB debugging enabled and run once:
  >
  > adb shell pm grant org.neteinstein.privatednschanger android.permission.WRITE_SECURE_SETTINGS
  >
  > Then open the app: the setup card disappears. Tap the big switch, or a provider such as Quad9,
  > to turn Private DNS on, and tap again to turn it off. Check Settings → Network → Private DNS to
  > see the change. The home screen widget ("Private DNS") and the Quick Settings tile ("Private
  > DNS", add it from the Quick Settings editor) do the same. Without the grant, the app shows the
  > command above and changes nothing.

It also helps to attach a short screen recording of the grant and a toggle. Play accepts a link in
the instructions.

### Ads

**No, my app does not contain ads.**

### Content rating (IARC questionnaire)

| Question | Answer |
| --- | --- |
| Email for the rating certificate | Same contact email as above |
| Category | **All other app types** (utility, productivity, communication or other) |
| Violence, fear, sexuality, crude humour, gambling | No |
| Language (profanity) | No |
| Controlled substances | No |
| Users can interact or exchange content | No |
| Shares the user's current physical location with other users | No |
| Allows users to purchase digital goods | No |
| Unrestricted internet access (web browser, search engine) | No. The app changes a system DNS setting; it doesn't browse or fetch content. |
| Miscellaneous | No |

Expected result: PEGI 3, ESRB Everyone, USK 0, ClassInd L, and equivalents.

### Target audience and content

| Question | Answer |
| --- | --- |
| Target age groups | **18 and over** (or 13+; the app's only requirement is technical: running `adb`) |
| Could the app unintentionally appeal to children? | No |
| Store presence | Not in the Families / Teacher Approved programmes |

### News apps

**No**, it is not a news app.

### COVID-19 contact tracing and status apps

**My app is not a publicly available COVID-19 contact tracing or status app.**

### Data safety

| Question | Answer |
| --- | --- |
| Does your app collect or share any of the required user data types? | **No** |

The form ends there, and the listing then shows "No data collected" and "No data shared with third
parties". Why this is accurate (keep it for the reviewer and for future changes):

- **No transmission:** Google defines "collect" as transmitting data off the device. The app has no
  `INTERNET` permission, so it cannot transmit anything. The chosen hostnames stay in the app's
  private storage.
- **DNS traffic:** DNS queries sent to the chosen provider are made by Android's own resolver, as with
  any Private DNS setting, not by the app.
- **Backups:** Android Auto Backup (`android:allowBackup="true"`) is a system backup to the user's own
  Google Account under Google's terms. The developer never receives it. The privacy policy mentions it.
- **No SDKs:** there is nothing for analytics, crash reporting, ads or sign-in.

If a future version adds `INTERNET` (crash reporting, sync, a provider list download, anything),
redo this form and the privacy policy before that release.

### Government apps

**No.**

### Financial features

**My app doesn't provide any financial features.**

### Health apps

**No**, the app has no health features.

### Advertising ID

**No**, the app does not use an advertising ID.

### Sensitive permissions and APIs

- **`WRITE_SECURE_SETTINGS`:**
  - Play has no declaration form for this permission. The system grants it only to signature,
    privileged or development holders, so Play installs never receive it automatically. The user
    grants it with `adb`, which is what the App access instructions and the listing explain.
  - If a reviewer asks why it's declared, answer: *The app's only function is to switch the system
    Private DNS setting (Settings.Global private_dns_mode / private_dns_specifier) at the user's
    request, from the app, a home screen widget or a Quick Settings tile. Android requires
    WRITE_SECURE_SETTINGS for that. The user grants it once with adb; the app never tries to obtain
    it any other way, and it writes no other secure setting.*
- **Foreground services:** the app declares none of its own. WorkManager's `SystemForegroundService`
  is declared without a type, and there is no `FOREGROUND_SERVICE_*` permission, so no foreground
  service declaration is needed.
- **Not used:** accessibility services, VPN, `QUERY_ALL_PACKAGES`, all-files access, SMS or call log.

## Release

- **First upload is manual** (see `CI_CD.md` → Play Console). Download the `.aab` from the GitHub
  Release and upload it to the internal testing track. Later releases go through
  `publishReleaseBundle`.
- **Release name:** the version name, e.g. `1.0.42`.
- **Release notes:** `release-notes/en-US/default.txt`.
- **Countries:** all, or any subset. The listing exists in en-US only.
- **New personal developer accounts:** they must run a closed test with at least 12 testers for
  14 days before applying for production access.
