# CI/CD

The pipeline follows the project owner's standard Android pipeline (the same as
[Tempus-Remedium](https://github.com/neteinstein/Tempus-Remedium)): PR checks in parallel jobs, and
signed releases from `main` to GitHub Releases and the Play Console. Where this project deviates
from that standard, the last section says why.

## Workflows

| Workflow | File | Trigger |
| --- | --- | --- |
| PR Checks | `.github/workflows/pr.yml` | Pull requests into `main` or `develop` (opened, synchronised, reopened) |
| Release | `.github/workflows/release.yml` | Pushes to `main`; manual run |
| PR title | `.github/workflows/pr-title.yml` | Pull requests (opened, edited, updated) |
| Privacy policy | `.github/workflows/privacy-policy.yml` | Pushes to `main` that change `store-listing/privacy-policy/`; manual run |
| Dependabot | `.github/dependabot.yml` | Weekly `gradle` and `github-actions` update PRs |

All workflows use Temurin JDK 21, `actions/setup-java` with the Gradle cache, `gradle/actions/setup-gradle`,
and run Gradle with `--no-daemon --stacktrace`. PR Checks cancels superseded runs of the same PR.

### PR Checks (parallel jobs)

| Job | Command | Artifacts |
| --- | --- | --- |
| `ktlint` | `./gradlew ktlintCheck`, then `./gradlew :app:lintDebug` | `lint-reports` |
| `Compile` | `./gradlew assembleDebug` | `debug-apk` |
| `Minified Release` | `./gradlew assembleRelease` + `./scripts/verify-obfuscation.sh` | `r8-mapping-files` |
| `Unit Tests` | `./gradlew :app:testDebugUnitTest :app:verifyRoborazziDebug` | `unit-test-results`; results posted on the PR as "🧪 Unit Test Results" |
| `Code Coverage` | `./gradlew :app:testDebugUnitTest :app:koverXmlReportDebug :app:koverHtmlReportDebug :app:koverVerifyDebug` | `coverage-reports`; uploaded to Codecov |

- **ktlint** uses the official Kotlin style plus the Compose rules (`io.nlopez.compose.rules`);
  `./gradlew ktlintFormat` fixes most findings.
- **Minified Release** catches broken R8 keep rules before they reach `main` (`assembleDebug`
  never runs R8). The script checks that app classes were renamed, that the manifest components
  (application, activities, tile service, widget and other receivers) kept their names, and that the classes
  instantiated by name kept their no-arg constructors: the widget's Glance `ToggleDnsAction` and `UseHostAction`, and
  WorkManager's `WorkDatabase_Impl`.
- **Unit Tests** are Robolectric tests (settings writes, permission handling, the toggle, the view
  model, the tile service) and Roborazzi screenshots compared with the goldens in
  `app/src/test/screenshots/`. A visual change fails until they are re-recorded with
  `./gradlew :app:recordRoborazziDebug` and committed.
- **Code Coverage** threshold (Kover, line coverage of the app module without Hilt-generated code):
  see `kover { ... minBound(...) }` in `app/build.gradle.kts`. The Codecov upload never fails the
  job; set `CODECOV_TOKEN` once the repo is added on codecov.io.

### Release

On every push to `main`:

1. Fails fast unless the four signing secrets exist.
2. Runs `ktlintCheck`, Android Lint and the unit tests again on the exact commit being released (a
   squash or rebase merge lands a commit PR Checks never built).
3. Decodes the keystore and builds the signed `assembleRelease` APK and `bundleRelease` App Bundle,
   with `versionCode` = run number and `versionName` = `1.0.<run number>`.
4. Runs `scripts/verify-obfuscation.sh` again.
5. Creates the GitHub Release `v1.0.<run number>` with `PrivateDnsChanger_version1_0_<n>.apk`, the
   `.aab` and the R8 `-mapping.txt`, SHA-1s in the notes, plus generated notes.
6. If `ANDROID_PUBLISHER_CREDENTIALS` is set, uploads the bundle to the Play Console with
   `publishReleaseBundle` (Gradle Play Publisher) to the `internal` track, or `PLAY_TRACK`.
   Otherwise it logs a notice and skips.

### Privacy policy

Publishes `store-listing/privacy-policy/` on GitHub Pages: the site root links to the policy, and the
policy itself is at https://neteinstein.github.io/Android-Private-DNS-Changer/privacy-policy/. That URL goes
into the Play Console and the app's footer. One-time setup: *Settings → Pages → Build and
deployment → Source* = **GitHub Actions**. Until that is set, the deploy job fails.

### PR title

Rejects titles that are not Conventional Commits (`type(scope): subject`, with type one of feat,
fix, docs, style, refactor, perf, test, build, ci, chore or revert).

## Secrets and variables

| Name | Kind | Used by | Purpose |
| --- | --- | --- | --- |
| `KEYSTORE_BASE64` | secret | Release | Upload keystore (`.jks`/`.keystore`), base64-encoded: `base64 -w0 release.keystore` |
| `KEYSTORE_PASSWORD` | secret | Release | Keystore password |
| `KEY_ALIAS` | secret | Release | Key alias |
| `KEY_PASSWORD` | secret | Release | Key password |
| `ANDROID_PUBLISHER_CREDENTIALS` | secret, optional | Release | The JSON of a Play Console service account key with release permission for this app, pasted into the secret as is (not a file path). `scripts/play-credentials.py` also accepts it base64-encoded, quoted or with a BOM, validates it and writes it to a temporary file for the publish step |
| `PLAY_TRACK` | variable, optional | Release | Play track to publish to (default `internal`) |
| `CODECOV_TOKEN` | secret, optional | PR Checks | Codecov upload token |

Until the four signing secrets are set, **Release fails on every push to `main`** at its first
step. PR Checks need no secrets: the minified build falls back to debug signing.

`app/build.gradle.kts` reads `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`,
`APP_VERSION_CODE`, `APP_VERSION_NAME`, `PLAY_TRACK` and `PLAY_SERVICE_ACCOUNT_FILE` from the
environment the workflow sets, falling back to debug signing and `1` / `1.0.0` locally.

### Creating the upload keystore

```sh
keytool -genkeypair -v -keystore release.keystore -alias upload \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.keystore   # paste into KEYSTORE_BASE64
```

Keep `release.keystore` and its passwords somewhere safe outside the repository.

## Play Console

The Play Developer API can only update an app that already has one release, so the **first
upload is manual**: download the `.aab` from the GitHub Release and upload it under Play Console →
the app → Testing or Production → Create release. Every release after that is automated by
`publishReleaseBundle`. The listing text, graphics, privacy policy and App content answers are in
[`store-listing/`](store-listing/README.md); the privacy policy still has to be hosted at a public URL.

Note that `WRITE_SECURE_SETTINGS` is a signature|privileged|development permission: Play accepts
apps that declare it, but users still have to grant it with `adb` as described in the README.

**`MalformedJsonException ... line 1 column 1`** means the secret's value was not plain JSON (a
byte-order mark, quotes or base64 from the paste). The "Prepare Play publisher credentials" step
normalises those and fails with a description of the value's shape (never its content) when it
is not a service account key at all; re-create the secret from the downloaded key file if so.

**Troubleshooting a `403 PERMISSION_DENIED` from `publishReleaseBundle`:** the failing call is the
first `POST .../applications/org.neteinstein.privatednschanger/edits`, so the cause is the service
account's standing, not this repo. Check, in order: (1) the service account (`client_email` in the
JSON) is invited under Play Console → Users and permissions with access to this app and release
permission; (2) a first release was uploaded manually; (3) the Google Play Android Developer API is
enabled on the key's Google Cloud project; (4) new permissions can take a few hours to propagate,
so re-run later.

## Obfuscation and shrinking

`release` is minified, obfuscated and resource-shrunk (`isMinifyEnabled`, `isShrinkResources`,
`android.enableR8.fullMode=true`). `app/proguard-rules.pro` keeps almost nothing: only add a
`-keep` for something reached **by name at runtime**, with a comment saying what resolves it.
Manifest components are kept by AGP; Hilt, Glance, DataStore, WorkManager and coroutines ship their
own rules. Traces keep line numbers (`-keepattributes SourceFile,LineNumberTable`) and are decoded
with the release's `mapping.txt` (`retrace mapping.txt trace.txt`).

## Running the checks locally

The same Gradle commands work locally. In sandboxed agent containers, first run
`scripts/setup-android-sdk.sh --maven-mirror`: it installs the Android SDK and a Gradle init script
that routes Maven Central through Google's mirror, because Maven Central intermittently answers
404/429 there.

## Deviations from the standard pipeline

| Standard | Here | Why |
| --- | --- | --- |
| JDK 17 | JDK 21 | Robolectric's SDK 36 jars need Java 21. |
| `github` and `playstore` flavors | One release variant | There is no in-app self-update to strip for the Play build, so both flavors would be identical. Hence `testDebugUnitTest`, `publishReleaseBundle`, one APK. |
| AGP coverage | Kover | Same tool as Tempus-Remedium; one report. |
| `verify-obfuscation.sh` checks Room's `_Impl` | Also checks the manifest components and the Glance action callback | Those are what this app resolves by name. |
| ktlint job runs ktlint only | Also runs Android Lint | Cheap, and catches manifest and widget/tile declaration issues. |
| No PR title check | `pr-title.yml` | Enforces Conventional Commits. |
| Unit tests | Plus Roborazzi screenshot verification | Guards the main screen's look in light and dark theme. |
