# Happi

**Never miss a birthday.** A local-first Android app for tracking birthdays, with a
countdown-first list, a month calendar, custom tags, and a bilingual English/Portuguese
interface built around vibrant crimson, generous rounded geometry, and fluid motion.

[![CI](https://github.com/BanguDevClub/happi/actions/workflows/ci.yml/badge.svg)](https://github.com/BanguDevClub/happi/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-006483.svg)](LICENSE)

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

Point Gradle at your SDK with `local.properties` (not committed):

```properties
sdk.dir=/path/to/android-sdk
```

Alternatively, export `ANDROID_HOME`.

### Build environment variables

| Variable | Used by | Purpose | How to set it |
| --- | --- | --- | --- |
| `JAVA_HOME` | Gradle / AGP | Tells Gradle which JDK to use. A JDK 21 installation is required. | Install JDK 21 and export its installation directory, for example `export JAVA_HOME=/path/to/jdk-21`. Usually unnecessary when `java -version` already reports 21. |
| `ANDROID_HOME` | Gradle / AGP | Android SDK root used when `local.properties` is absent. | Export the directory that contains `platforms/`, `build-tools/`, and `platform-tools/`, for example `export ANDROID_HOME="$HOME/Android/Sdk"`. `ANDROID_SDK_ROOT` is the legacy equivalent accepted by the Android tools. |
| `ADB` | `scripts/reinstall.sh` | Overrides the adb executable used to uninstall, install, and launch the debug app. | Defaults to `adb` on `PATH`. Export an absolute path if needed, for example `export ADB="$ANDROID_HOME/platform-tools/adb"`. |

These are optional when the defaults resolve correctly. Release signing variables are
documented in [Signing](#signing) below; they are required only to produce an installable
release APK/AAB.

## Build and run

```bash
# Debug APK
./build.sh

# Release APK (requires signing env vars, see below)
./build.sh release

# Release App Bundle
./build.sh bundle

# Install on a connected device/emulator
./gradlew :app:installDebug

# Uninstall, reinstall and launch the debug build
./scripts/reinstall.sh
```

### Installing the APK on a phone

An APK must be signed before Android will install it. `./scripts/validate.sh` builds an
**unsigned** `app-release-unsigned.apk` for validation, and Android rejects it with a
message such as “package appears to be invalid”. The AAB is also not directly
installable — it is for Play/distribution tooling.

Use one of these instead:

- the debug APK (`app/build/outputs/apk/debug/app-debug.apk`, package id ends in `.debug`);
- a release APK signed through the `HAPPI_KEYSTORE_*` environment variables;
- a locally signed test build generated from the unsigned release artifact with
  `apksigner`.

The `dist/` folder is used for locally signed artifacts and is gitignored.

Outputs live under `app/build/outputs/`.

## Scripts

| Script | What it does |
| --- | --- |
| `./build.sh [debug\|release\|bundle] [--clean]` | Local compilation entry point |
| `./scripts/lint.sh` | Android Lint (`lintDebug`) |
| `./scripts/format.sh` | Applies ktlint formatting through Spotless |
| `./scripts/check.sh` | Formatting check, Lint, and unit tests |
| `./scripts/validate.sh` | Full gate: check + debug APK + release APK/AAB |
| `./scripts/clean.sh` | Removes Gradle build outputs |
| `./scripts/reinstall.sh` | Uninstalls, installs, and launches the debug app |

## Project structure

```
app/src/main/java/dev/bangu/happi/
├── data/            # Local models, repository, DataStore
├── domain/          # Pure birthday occurrence/filter/group logic
├── ui/
│   ├── components/  # Design-system composables
│   ├── screens/     # Upcoming, Calendar, Edit, Manage tags, Backup, Privacy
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
without signing credentials, `./build.sh release` produces
`app/build/outputs/apk/release/app-release-unsigned.apk`, which is useful for validation
but **cannot be installed**.

The build reads four environment variables locally. The GitHub release workflow uses the
same values, except the keystore file is sent as one base64-encoded repository secret
because Actions does not have access to your local filesystem.

### Local environment variables

| Variable | Read by | Purpose | How to generate or obtain it |
| --- | --- | --- | --- |
| `HAPPI_KEYSTORE_PATH` | Gradle (`app/build.gradle.kts`) | Absolute path to the `.jks` or `.keystore` file containing the release key. | This is the file created by `keytool -genkeypair -keystore ...`. Use an absolute path. It must not be committed. |
| `HAPPI_KEYSTORE_PASSWORD` | Gradle | Password that unlocks the keystore container. | Choose or randomly generate it before creating the keystore. Example: `openssl rand -base64 32`. Store it in a password manager. |
| `HAPPI_KEY_ALIAS` | Gradle | Name of the private-key entry inside the keystore. | You choose it when running `keytool -alias`. It is not secret, but every build must use the same alias. Inspect existing aliases with `keytool -list -keystore ...`. |
| `HAPPI_KEY_PASSWORD` | Gradle | Password that unlocks the private key with that alias. | Choose it when creating the key (`-keypass`). For the default PKCS12 keystore, it must be the same as `HAPPI_KEYSTORE_PASSWORD`; use a JKS keystore if you need different passwords. |

All four values must be non-empty to enable release signing. If any one is missing, Gradle
builds an unsigned APK. Debug builds never need them.

### 1. Create the keystore and passwords

Run these commands from the repository root, in a shell you trust. Change the company or
personal details in `-dname` as appropriate:

```bash
# Alias is a stable name; passwords are generated locally.
export HAPPI_KEY_ALIAS="happi-release"
export HAPPI_KEYSTORE_PASSWORD="$(openssl rand -base64 32)"
export HAPPI_KEY_PASSWORD="$HAPPI_KEYSTORE_PASSWORD"
export HAPPI_KEYSTORE_PATH="$PWD/happi-release.jks"

# JDK 21 keytool: PKCS12 keystore with a 4096-bit RSA release key.
keytool -genkeypair \
  -v \
  -keystore "$HAPPI_KEYSTORE_PATH" \
  -storetype PKCS12 \
  -storepass "$HAPPI_KEYSTORE_PASSWORD" \
  -alias "$HAPPI_KEY_ALIAS" \
  -keypass "$HAPPI_KEY_PASSWORD" \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -dname "CN=Happi, OU=Mobile, O=BanguDevClub, L=Rio de Janeiro, ST=RJ, C=BR"

chmod 600 "$HAPPI_KEYSTORE_PATH"
```

Important details:

- PKCS12 keystores require the key password to equal the store password; if they differ,
  `keytool` uses the store password for the key. The commands above set both to the same
  value deliberately.
- `-validity 10000` is roughly 27 years. Keep the key valid for as long as the app will be
  updated.
- Back up the keystore file **and** both passwords in a password manager. Losing the key or
  its password means you cannot publish an update to an installed app with that signature;
  users would have to uninstall and install again.
- `*.jks`, `*.keystore`, and `*.b64` are gitignored. Never commit the file or pass passwords
  through shell history in a shared machine.

Inspect the generated key and record its SHA-256 fingerprint:

```bash
keytool -list -v \
  -keystore "$HAPPI_KEYSTORE_PATH" \
  -alias "$HAPPI_KEY_ALIAS"
```

### 2. Sign a release locally

If you opened a new shell, re-export the four variables using the values from your password
manager. Then:

```bash
./build.sh release

# Verify which certificate signed the APK.
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

A successful build produces `app-release.apk` instead of `app-release-unsigned.apk`.
`./build.sh bundle` applies the same signing configuration to the AAB. If `apksigner` is on
`PATH`, you can call it directly instead of using the full build-tools path.

### 3. Configure GitHub Actions release secrets

The release workflow runs on tags matching `v*`. It cannot read
`HAPPI_KEYSTORE_PATH` on your machine, so it decodes the keystore from a base64 secret into
a temporary file on the runner and sets `HAPPI_KEYSTORE_PATH` itself.

| Repository secret | Corresponds to | Purpose | How to generate it |
| --- | --- | --- | --- |
| `HAPPI_KEYSTORE_BASE64` | The `.jks` file | Complete keystore encoded as base64, decoded by the workflow. | Run one of the base64 commands below and save the output as the secret. Never use `HAPPI_KEYSTORE_PATH` as a GitHub secret. |
| `HAPPI_KEYSTORE_PASSWORD` | `HAPPI_KEYSTORE_PASSWORD` | Opens the keystore. | Use the same value stored in your password manager. |
| `HAPPI_KEY_ALIAS` | `HAPPI_KEY_ALIAS` | Selects the release key entry. | Use the alias passed to `keytool` (for example `happi-release`). |
| `HAPPI_KEY_PASSWORD` | `HAPPI_KEY_PASSWORD` | Unlocks that key entry. | Use the same key password from creation; for PKCS12 this equals the store password. |

Generate the base64 text without line breaks:

```bash
# Linux (GNU coreutils)
base64 -w0 happi-release.jks > happi-release.jks.b64

# macOS
base64 -i happi-release.jks | tr -d '\n' > happi-release.jks.b64

# Windows PowerShell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("happi-release.jks")) |
  Set-Content -NoNewline happi-release.jks.b64
```

Add the secrets in **GitHub → Settings → Secrets and variables → Actions → New repository
secret**, or with the GitHub CLI (`gh` prompts for secret values, avoiding shell history):

```bash
gh secret set HAPPI_KEYSTORE_BASE64 < happi-release.jks.b64
gh secret set HAPPI_KEYSTORE_PASSWORD
gh secret set HAPPI_KEY_ALIAS --body "happi-release"
gh secret set HAPPI_KEY_PASSWORD

# The base64 file is only for uploading to GitHub; remove it afterwards.
rm happi-release.jks.b64
```

Then publish by pushing a tag:

```bash
git tag v0.0.1
git push origin v0.0.1
```

The release workflow builds and signs both the APK and AAB, uploads them as workflow
artifacts, and attaches them to the GitHub Release. Return to the release page and verify
the certificate with `apksigner verify --print-certs` if needed.

GitHub Actions supplies `RUNNER_TEMP`, `GITHUB_ENV`, `GITHUB_REF_NAME`, and
`GITHUB_TOKEN`; those are managed by the workflow and do not need to be created as
repository secrets. The workflow exposes `GITHUB_TOKEN` as `GH_TOKEN` only while creating
the release.

Notes for distribution: the debug-signed APK under `dist/` is for local testing only. For
Google Play, use your real upload key and the AAB; Play App Signing can hold the app-signing
key separately.

## Privacy

- No `INTERNET` permission.
- No analytics, advertising, or tracking components.
- Data is stored only in the app's private DataStore file.
- `android:allowBackup="false"` keeps birthdays out of cloud backups.
- The full policy is in [`PRIVACY.md`](PRIVACY.md) and is also available inside the app
  under **Backup and restore → Privacy policy**.

Google Play requires a privacy policy link to be available on a public, non-geofenced HTTPS
page and in the Play Console listing. Publish `PRIVACY.md` at such a URL before submitting;
the in-app policy text alone does not replace the Play Console URL. The detailed policy
review and remaining Play Console actions are in
[`PLAY_COMPLIANCE.md`](PLAY_COMPLIANCE.md).

## Fonts

Rubik, Plus Jakarta Sans, and Fira Code are bundled under the SIL Open Font License. Their
license texts are in [`licenses/fonts`](licenses/fonts) and are packaged inside the app
under `assets/licenses/`.

## License

MIT © [BanguDevClub](https://github.com/BanguDevClub)
