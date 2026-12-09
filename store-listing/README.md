# Play Store listing

Everything the Play Console asks for to publish Private DNS Changer, in **en-US** (the default
language), plus translated text for **pt-PT** and **pt-BR**: the app itself is in English and
European Portuguese, and Android shows the Portuguese UI to Brazilian users too. The folder
follows the layout of Gradle Play Publisher's `src/main/play` directory, so it can be wired into
the build later (see the end of this file). For now you upload it by hand.

```
store-listing/
├── default-language.txt          en-US
├── contact-website.txt           https://github.com/neteinstein/Private-DNS-Changer
├── listings/en-US/
│   ├── title.txt                 App name on the listing (≤ 30)
│   ├── short-description.txt     (≤ 80)
│   ├── full-description.txt      (≤ 4000); keywords first (Private DNS, DNS over TLS, widget,
│   │                             Quick Settings, no VPN/root), then the adb setup, ends with
│   │                             the non-affiliation note for the DNS provider names
│   └── graphics/
│       ├── icon/1.png            512 × 512, 32-bit PNG
│       ├── feature-graphic/1.png 1024 × 500, PNG without alpha
│       └── phone-screenshots/    4 × 1080 × 1920 (9:16), PNG without alpha
├── listings/pt-PT/, pt-BR/       Translated title and descriptions only; Play shows the en-US
│                                 graphics and release notes for these languages
├── release-notes/en-US/default.txt   "What's new" for the first release (≤ 500)
├── privacy-policy/
│   ├── index.html                The policy, published at /privacy-policy/ on GitHub Pages
│   ├── landing.html              Site root on GitHub Pages: links to the policy and the source
│   └── en-US.md                  Same text as index.html, in Markdown
├── play-console/app-content.md   Answers for App content: app access (adb instructions for the
│                                 reviewer), data safety, content rating, target audience…
└── scripts/                      Graphics pipeline and the limits checker
```

## Publishing checklist

In the order the Play Console asks. Items marked **you** need the account owner; everything else
is in this folder.

1. **Repository setup (you, once):**
   - Turn on GitHub Pages: *Settings → Pages → Source = GitHub Actions*. Then run the *Privacy
     policy* workflow (Actions tab → Run workflow), or merge any change to
     `store-listing/privacy-policy/`. The policy is then at https://neteinstein.github.io/Private-DNS-Changer/privacy-policy/
   - Add the four signing secrets for the Release workflow (`CI_CD.md` → Secrets and variables).
2. **Create app:** the name, default language, app or game and free or paid answers are in
   `play-console/app-content.md` → Create app.
3. **Store settings:**
   - Category **Tools**.
   - Website: `contact-website.txt`.
   - **Contact email (you):** Play requires a public one. Also save it as `contact-email.txt` here.
4. **Main store listing:** the title, descriptions, icon, feature graphic and screenshots, using the
   table below.
5. **App content:** answer every form from `play-console/app-content.md`:
   - **Privacy policy:** the URL above.
   - **App access:** paste the reviewer instructions. Without them, a reviewer only sees the setup
     card and may reject the app as broken.
   - **Ads:** no.
   - **Content rating questionnaire.**
   - **Target audience:** 18+.
   - **Data safety:** no data collected.
   - **Government, financial and health apps:** no.
   - **Advertising ID:** no.
6. **First release (you):** download the `.aab` from the latest GitHub Release and upload it by hand
   to *Testing → Internal testing*, with the release notes from `release-notes/en-US/default.txt`.
   After that, the Release workflow uploads every new version (`CI_CD.md` → Play Console).
7. **Production access:** personal developer accounts created after 13 November 2023 must first run
   a closed test with at least 12 testers for 14 days. Then apply for production in the console.

Not needed for this app:

- **Account deletion URL:** the app has no accounts.
- **Special permission declarations:** Play has none for `WRITE_SECURE_SETTINGS`. The App access
  note explains it.
- **Foreground service declaration:** the app has no typed foreground services.

## Where each file goes in the Play Console

| Play Console | File |
| --- | --- |
| Grow users → Store presence → Main store listing → App name | `listings/en-US/title.txt` |
| … → Short description | `listings/en-US/short-description.txt` |
| … → Full description | `listings/en-US/full-description.txt` |
| … → Manage translations → Add your own translation text → Portuguese (Portugal) / Portuguese (Brazil) | `listings/pt-PT/*.txt`, `listings/pt-BR/*.txt` |
| … → App icon | `listings/en-US/graphics/icon/1.png` |
| … → Feature graphic | `listings/en-US/graphics/feature-graphic/1.png` |
| … → Phone screenshots | `listings/en-US/graphics/phone-screenshots/1.png` … `4.png`, in order |
| Release → Release notes | `release-notes/en-US/default.txt` (between `<en-US>` tags) |
| Policy → App content, Store settings | `play-console/app-content.md` |

Not provided, all optional: tablet screenshots, a promo video, Chromebook, Wear OS, TV or XR assets.
The app has no tablet layout, so tablet screenshots would only show the phone layout stretched.

## The screenshots

Each screenshot is the real app rendered by Robolectric, framed on a brand gradient with a caption.
The order in `CAPTIONS` (in `scripts/compose_graphics.py`) is the order on the listing.

| # | Shows | Caption |
| --- | --- | --- |
| 1 | Main screen, on, Quad9 selected | Private DNS on or off, *in one tap.* |
| 2 | Home screen with the real widget renders, on and off, wide and 1×1 | Right on your *home screen.* |
| 3 | Main screen, off, dark theme, Cloudflare selected | Pick the provider *it turns on.* |
| 4 | Setup card with the adb command | One-time setup *with one adb command.* |

Robolectric can't run a launcher, so screenshot 2 draws the wallpaper and clock around the real
Glance widget, which is rendered to RemoteViews and inflated the way a launcher would.

## Regenerating

After a visual change to the app or a new caption:

```bash
STORE_LISTING=1 ./gradlew :app:testDebugUnitTest --tests "*StoreListingCaptures*" --rerun
python3 store-listing/scripts/compose_graphics.py
python3 store-listing/scripts/check_listing.py
```

1. `StoreListingCaptures` (`app/src/test/.../store/`) writes the raw screens, the widget renders and
   the icon to `store-listing/source/` (git-ignored). It only runs with `STORE_LISTING=1`, so CI skips it.
   `--rerun` stops Gradle from reusing a cached result.
2. `compose_graphics.py` frames the screens, draws the home screen and the feature graphic, and
   writes everything under `listings/en-US/graphics/`.
3. `check_listing.py` checks text lengths, image sizes, alpha and screenshot counts against the
   Play limits.

The scripts need Pillow (`pip install pillow`). They use the Inter font if it's installed, and
DejaVu Sans otherwise.

## Keeping it true

- If a feature, a provider, a user-visible string or a permission changes, update the full
  description (en-US, pt-PT and pt-BR), the privacy policy (`en-US.md` and `index.html`, with a new date) and
  `play-console/app-content.md`.
- The "no data collected" answer and the privacy policy depend on the app having no `INTERNET`
  permission. Adding one means redoing the Data safety form and the policy before that release.

## Wiring into Gradle Play Publisher (later)

Gradle Play Publisher reads this layout from `app/src/main/play/`. Moving or symlinking `listings/`,
`release-notes/`, `default-language.txt` and `contact-*.txt` there would let
`./gradlew publishListing` upload the text and graphics. It would also make `publishReleaseBundle`
(run by `release.yml`) attach `release-notes/` to every release, so the notes would then need
updating for each release. If you do this, keep `source/`, `scripts/`, `privacy-policy/` and
`play-console/` out of that directory.
