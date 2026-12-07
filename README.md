# Happi

**Never miss a birthday.** A local-first Android app for tracking birthdays, with a
countdown-first list, a month calendar, custom tags, and a bilingual English/Portuguese
interface built around vibrant crimson, generous rounded geometry, and fluid motion.

[![CI](https://github.com/BanguDevClub/happi/actions/workflows/ci.yml/badge.svg)](https://github.com/BanguDevClub/happi/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-006483.svg)](LICENSE) · [Changelog](CHANGELOG.md) · [Play release notes](PLAY_RELEASE_NOTES.md)

## Features

- **Upcoming birthdays** sorted by the next occurrence, with a spotlight card for the
  closest celebration and short countdowns on every card.
- **Month calendar** with birthday dots, today highlighting, day selection, and an agenda
  for the selected period.
- **Custom tags** for filtering, grouping, and creating themed lists. Tags support create,
  rename, and delete without losing birthdays.
- **Birthday management** with a live card preview, a localized date picker, validation,
  delete confirmation, and inline tag creation.
- **Text backup and restore**: export every birthday and tag to a readable `.txt` file,
  then import it through Android's system file picker. Imports are merged, duplicate
  birthdays are skipped, and no storage permission is required.
- **English and Portuguese (pt-BR)** with per-app language support on Android 13+, while
  older versions use AppCompat's locale persistence.
- **100% local** — DataStore persistence, no network permission, no analytics, and Android
  backup disabled.

## Tech stack

| Layer | Choice |
| --- | --- |
| Language | Kotlin 2.5 |
| UI | Jetpack Compose, Material 3 |
| Navigation | Navigation Compose |
| Persistence | DataStore Preferences + kotlinx.serialization |
| Build | Gradle 9.9.3, AGP 9.5, version catalog |
| Quality | Android Lint, ktlint via Spotless, JUnit 4 |

Minimum Android version: **8.0 (API 26)**. Target SDK: **API 37**. Compile
SDK: **API 37.2**. The project uses AGP's minor-SDK DSL:

```kotlin
compileSdk {
    version = release(37) {
        minorApiLevel = 2
    }
}
```

## Requirements

- JDK 21
- Application ID: `com.cassiofernando.happi` (debug builds use `.debug`)
- Android SDK Platform **37.2**
- Android SDK Build-Tools **36.0.0**
- Android Studio with AGP 9.5 support (optional for command-line builds)

## Local configuration

Run the interactive setup once:

```bash
./scripts/configure.sh
```

It detects JDK 21, the Android SDK, and adb; writes `.env` with mode `600`; and generates
a PKCS#12 signing keystore when needed. `.env` is the single source of truth for local
configuration: the provided scripts load it, Gradle reads its signing values, and
`local.properties` is regenerated from its `ANDROID_HOME` value for IDE/Gradle SDK discovery.
Do not edit generated files by hand.

The setup script uses a cryptographically secure random source for passwords (48 random
bytes, base64-encoded) and creates a 4096-bit RSA key with `SHA256withRSA`, PKCS#12, and a
27-year validity. It never puts passwords on the `keytool` command line: temporary
password files are mode `600` and removed on exit. The keystore directory is gitignored and
restricted to the current user.

| `.env` variable | Used by | Purpose |
| --- | --- | --- |
| `JAVA_HOME` | scripts / Gradle wrapper | JDK 21 installation. Sourced by every project script before Gradle starts. |
| `ANDROID_HOME` | Gradle / AGP | Android SDK root containing `platforms/`, `build-tools/`, and `platform-tools/`. The script also derives `local.properties`. |
| `ADB` | `scripts/reinstall.sh` | Absolute path to the adb executable. |
| `ANDROID_SERIAL` | adb | Optional device serial when more than one device is connected. Leave absent for automatic selection. |
| `HAPPI_KEYSTORE_PATH` | Gradle | Absolute path to the release keystore. |
| `HAPPI_KEYSTORE_PASSWORD` | Gradle | Password that unlocks the keystore. |
| `HAPPI_KEY_ALIAS` | Gradle | Private-key entry alias inside the keystore. |
| `HAPPI_KEY_PASSWORD` | Gradle | Private-key password. For PKCS#12 this equals the store password. |

All values are single-quoted in `.env`; rerunning the script updates paths while preserving
the existing signing credentials unless you explicitly choose rotation. The script archives
the previous keystore and `.env` under `keystores/archive/` before rotation.

`.env` is plaintext by design so scripts and Gradle can read it unattended. It is protected
by mode `600`, is gitignored, and should live on an encrypted disk; keep backups in a
password manager or encrypted vault. CI never commits it: the release workflow creates an
ephemeral `.env` from GitHub secrets and deletes it after the build.

`HAPPI_KEYSTORE_BASE64` is not stored in `.env`: it is only a GitHub Actions repository
secret used to reconstruct the keystore on a clean runner. See [Signing](#signing).

`local.properties` and `.env` are gitignored. The generated `keystores/` directory is also
gitignored. Back up `.env` and the keystore in a secure password manager or encrypted vault;
without both, installed apps cannot receive updates signed with that key.

## Build and run

```bash
# Configure JDK, SDK, adb, and release signing once.
./scripts/configure.sh

# Debug APK
./build.sh

# Signed release APK (requires a valid .env)
./build.sh release

# Signed release App Bundle
./build.sh bundle

# Install on a connected device/emulator
./scripts/reinstall.sh
```

### Installing the APK on a phone

An APK must be signed before Android will install it. Without a valid `.env`, the release
build is unsigned (`app-release-unsigned.apk`) and Android rejects it with a message such as
“package appears to be invalid”. The AAB is also not directly installable — it is for
Play/distribution tooling.

Use one of these instead:

- the debug APK (`app/build/outputs/apk/debug/app-debug.apk`, package id ends in `.debug`);
- a release APK signed through the configuration generated by `./scripts/configure.sh`;
- a locally signed test build generated from the unsigned release artifact with
  `apksigner`.

The `dist/` folder is used for locally signed artifacts and is gitignored.

Outputs live under `app/build/outputs/`.

## Scripts

| Script | What it does |
| --- | --- |
| `./scripts/configure.sh` | Interactive local setup: `.env`, JDK/SDK/adb paths, 4096-bit RSA signing key, and optional key rotation |
| `./scripts/generate-store-assets.py` | Generates the Play Store icon and localized phone/tablet screenshots |
| `./build.sh [debug\|release\|bundle] [--clean]` | Local compilation entry point |
| `./scripts/lint.sh` | Android Lint (`lintDebug`) |
| `./scripts/format.sh` | Applies ktlint formatting through Spotless |
| `./scripts/check.sh` | Formatting check, Lint, and unit tests |
| `./scripts/validate.sh` | Full gate: check + debug APK + release APK/AAB |
| `./scripts/clean.sh` | Removes Gradle build outputs |
| `./scripts/reinstall.sh` | Uninstalls, installs, and launches the debug app |

## Store assets

Generate the Play Store icon and screenshots from the app's design tokens, copy, and
seeded demo data:

```bash
./scripts/generate-store-assets.py
```

The generator is local and deterministic: it embeds the project's font files, builds the
layouts as HTML/CSS, and renders them with headless Chrome. It does not use the network or
real user data.

Requirements: Python 3.10+, Pillow, and Google Chrome or Chromium in `PATH` (or pass
`--chrome`/set `CHROME_PATH`).

Outputs:

| Asset | Dimensions | Files |
| --- | --- | --- |
| Play Store icon | 512 × 512 RGBA PNG | `store-assets/icon/happi-icon-512.png` plus SVG source |
| Feature graphic | 1024 × 500 RGB PNG | `store-assets/feature-graphic/{en-US,pt-BR}-1024x500.png` |
| Phone screenshots | 1080 × 1920 | `store-assets/phone/{en-US,pt-BR}/01…04-*.png` |
| Tablet screenshots | 1600 × 2560 | `store-assets/tablet/{en-US,pt-BR}/01…04-*.png` |

Each locale has four screens: **Upcoming**, **Calendar**, **New birthday**, and
**Backup and restore**. The feature graphic is the 1024 × 500 PNG used when choosing to
feature the app on Play. Use `--locale en-US` or `--locale pt-BR` to generate a single
locale, and `--skip-icon`/`--skip-feature-graphic`/`--skip-screenshots` to limit work. The
generated `store-assets/manifest.json` records paths, dimensions, and SHA-256 hashes.

The icon is the store listing icon; the adaptive launcher icon remains the vector resource
in `app/src/main/res/mipmap-anydpi/`. The screenshots are marketing compositions and use
the app's own palette, typography, navigation, strings, and seeded birthdays. Update the
`UI`/`BIRTHDAYS` constants at the top of the script if the demo content or copy changes.

## Project structure

```
app/src/main/java/com/cassiofernando/happi/
├── data/            # Local models, repository, DataStore
├── domain/          # Pure birthday occurrence/filter/group logic
├── ui/
│   ├── components/  # Design-system composables
│   ├── screens/     # Upcoming, Calendar, Edit, Tags, Backup, Privacy, License
│   ├── theme/       # Brand colors, typography, shapes, motion
│   ├── HappiApp.kt  # Navigation, bottom bar, snackbars
│   └── HappiViewModel.kt
├── HappiApplication.kt
└── MainActivity.kt
```

The repository stores one versioned JSON document inside DataStore and every write is a
single transaction, so tag renames/deletions update birthday references atomically.

The local `docs/` folder contains design references only; it is intentionally gitignored
and is not part of the distributed repository.

## Backup and restore

Open the transfer icon in the main header to export or import a UTF-8 text file through
Android's Storage Access Framework. No storage permission is requested and nothing leaves
the device unless the user explicitly saves or shares the file.

The file contains one birthday per line:

```text
Marina Silva | 1995-12-07 | Family | VIP
Rafael Costa | 1992-12-04
```

- Fields are separated by ` | `; the date is always ISO `YYYY-MM-DD`; tags are optional.
- Pipes and backslashes inside names or tags are escaped with a backslash on export.
- Blank lines and extra surrounding spaces are tolerated. Invalid and future dates produce
  an “invalid lines” count and are not imported.
- Imports merge into the current data. A birthday with the same case-insensitive name and
  date is skipped, and existing birthdays are never removed. New tags are created
  automatically, while tags that are not attached to any birthday are not exported.
- Files larger than 1,000,000 characters are rejected to keep imports bounded.

## Localization

Every user-facing string lives in `values/strings.xml` (English) and
`values-pt/strings.xml` (Portuguese). The language chip switches the app locale through
`AppCompatDelegate`; `res/xml/locales_config.xml` exposes the same choice in Android's
per-app language settings. Dates use language-specific conventions (`Dec 7` / `7 de dez`,
`12/07/1995` / `07/12/1995`). Tags are user content and are never translated.

## Signing

Release builds are minified and resource-shrunk. Android only installs signed APKs:
without a valid signing configuration, `./build.sh release` produces
`app/build/outputs/apk/release/app-release-unsigned.apk`, which is useful for validation
but **cannot be installed**.

Local signing configuration lives only in `.env`, generated by `./scripts/configure.sh`.
Gradle reads the `HAPPI_KEYSTORE_*` and `HAPPI_KEY_*` values from that file at configuration
time; no manual environment exports are used. The setup writes the keystore to
`keystores/happi-release.jks` by default (gitignored, mode `600`) and puts `.env` at the
repository root (also gitignored, mode `600`).

### Local signing

```bash
./scripts/configure.sh   # once; rerun to update paths or rotate the key
./build.sh release
```

The interactive setup:

1. Detects and validates JDK 21, the Android SDK, and adb.
2. Writes/updates `.env` atomically with mode `600`.
3. Reuses an existing keystore and credentials when they validate.
4. Optionally rotates the signing key, first archiving the old keystore and `.env` under
   `keystores/archive/`.
5. Generates a 4096-bit RSA key using `SHA256withRSA`, PKCS#12, a 27-year validity, and
   cryptographically random passwords. Passwords are passed to `keytool` through temporary
   mode-`600` files, never on the command line.

Rotating a signing key changes the APK certificate. Existing direct-install users must
uninstall the app before installing a build signed with the new key. If Play App Signing is
enabled, rotate the upload key in Play Console; do not publish a replacement key blindly.
The script prints the certificate SHA-256 fingerprint and never prints passwords.

Verify a locally built release:

```bash
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

A valid build produces `app-release.apk`; `./build.sh bundle` applies the same configuration
to the AAB. The `dist/` folder contains locally signed test artifacts and is gitignored.

Back up **both** `.env` and the keystore in a secure location. Losing either prevents
updates to apps signed with that key. Never commit keystores, `.env`, `.b64` files, or
passwords.

### GitHub Actions release secrets

The release workflow runs on tags matching `v*`. It cannot read local files, so it decodes
the keystore from a base64 repository secret, then runs:

```bash
./scripts/configure.sh --ci
```

That mode writes an ephemeral `.env` from the workflow environment, which Gradle reads as
usual. The temporary `.env` and decoded keystore are removed after the build.

| Repository secret | Corresponds to | Purpose |
| --- | --- | --- |
| `HAPPI_KEYSTORE_BASE64` | The `.jks`/`.keystore` file | Complete keystore encoded as base64. Never set `HAPPI_KEYSTORE_PATH` as a secret; the workflow supplies it. |
| `HAPPI_KEYSTORE_PASSWORD` | `HAPPI_KEYSTORE_PASSWORD` in `.env` | Opens the keystore. |
| `HAPPI_KEY_ALIAS` | `HAPPI_KEY_ALIAS` in `.env` | Selects the release key entry (for example `happi-release`). |
| `HAPPI_KEY_PASSWORD` | `HAPPI_KEY_PASSWORD` in `.env` | Unlocks that key entry; for PKCS#12 this equals the store password. |

Generate the base64 text without line breaks, using the path configured in `.env`:

```bash
# Linux (GNU coreutils)
base64 -w0 keystores/happi-release.jks > keystores/happi-release.jks.b64

# macOS
base64 -i keystores/happi-release.jks | tr -d '\n' > keystores/happi-release.jks.b64

# Windows PowerShell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("keystores/happi-release.jks")) |
  Set-Content -NoNewline keystores/happi-release.jks.b64
```

Add the secrets in **GitHub → Settings → Secrets and variables → Actions → New repository
secret**, or with the GitHub CLI (it prompts for secret values, avoiding shell history):

```bash
gh secret set HAPPI_KEYSTORE_BASE64 < keystores/happi-release.jks.b64
gh secret set HAPPI_KEYSTORE_PASSWORD
gh secret set HAPPI_KEY_ALIAS --body "happi-release"
gh secret set HAPPI_KEY_PASSWORD

# The base64 file is only for uploading to GitHub; remove it afterwards.
rm keystores/happi-release.jks.b64
```

After rotating the key locally, update all four repository secrets. Then publish by pushing
a tag:

```bash
git tag v0.0.4
git push origin v0.0.4
```

The workflow builds and signs both the APK and AAB, uploads them as workflow artifacts, and
attaches them to the GitHub Release. Verify the published certificate with
`apksigner verify --print-certs`.

GitHub Actions supplies `RUNNER_TEMP`, `GITHUB_REF_NAME`, and `GITHUB_TOKEN`; those are
managed by the workflow. For Google Play, use the AAB and Play App Signing with a production
upload key. Debug or locally signed APKs are not distribution artifacts.

## Privacy

- No `INTERNET` permission.
- No analytics, advertising, or tracking components.
- Data is stored only in the app's private DataStore file.
- `android:allowBackup="false"` keeps birthdays out of cloud backups.
- The full policy is in [`PRIVACY.md`](PRIVACY.md) and is also available inside the app
  under **Backup and restore → Privacy policy**.
- The MIT license, bundled font notices, and open-source credits are in the in-app
  **Licenses and credits** screen.

Google Play requires a privacy policy link to be available on a public, non-geofenced HTTPS
page and in the Play Console listing. Publish `PRIVACY.md` at such a URL before submitting;
the in-app policy text alone does not replace the Play Console URL. The detailed policy
review and remaining Play Console actions are in
[`PLAY_COMPLIANCE.md`](PLAY_COMPLIANCE.md).

## Fonts

Rubik, Plus Jakarta Sans, and Fira Code are bundled under the SIL Open Font License. Their
license texts are in [`licenses/fonts`](licenses/fonts) and are packaged inside the app
under `assets/licenses/`. The app's MIT license is packaged as
`assets/licenses/Happi-MIT.txt` and displayed in the in-app **Licenses and credits** screen.

The bundled font binaries are subsetted to the Latin coverage needed by English and
Brazilian Portuguese, and only the weights used by the design system are kept. Other
scripts fall back to Android's system fonts. Only `en` and `pt` library resources are
packaged; update the locale filters and regenerate the font subsets when adding languages.

## License

MIT © [BanguDevClub](https://github.com/BanguDevClub)
