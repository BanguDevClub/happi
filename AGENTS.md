# AGENTS.md — Happi

Context and guardrails for coding agents working on Happi.

## Product

Happi is a celebratory, local-only Android birthday manager. Its visual language uses
vibrant crimson, warm white surfaces, generous rounded geometry, spring-driven press
feedback, countdowns, and bilingual copy. The app must stay fast, private, and simple.

The design tokens in `ui/theme/` are the source of truth for colors, typography, shapes,
and motion. Keep new screens consistent with the existing components.

## Non-negotiable constraints

- **Android + Kotlin only.** No cross-platform layer.
- **Offline only.** Do not add `INTERNET`, analytics, crashes reporters, remote config, or
  a backend. Data lives in DataStore and Android backup stays disabled.
- **Privacy policy required.** Keep the in-app Privacy policy screen and `PRIVACY.md`
  consistent, and link a public HTTPS policy URL in Play Console. Any data-handling change
  requires updating the policy and the Play Console Data safety form.
- **No third-party branding or affiliation.** Do not add competitor names, logos, copied
  assets, or claims of affiliation. Required dependency names and license texts stay.
- **`docs/` is local-only.** It is gitignored and must not be committed.
- **Bilingual parity.** Every new user-facing string needs an English entry in
  `app/src/main/res/values/strings.xml` and a Brazilian Portuguese entry in
  `app/src/main/res/values-pt/strings.xml`. Never hardcode UI copy. User tags are content,
  not translatable strings.
- **Modern Android.** Edge-to-edge, Material 3, per-app locales, adaptive + monochrome
  launcher icon, dynamic insets, and accessible touch targets (48dp).
- **Boring date math.** Birthdays recur yearly; February 29 is observed on February 28 in
  non-leap years. Today counts as `0` days. Keep this in `BirthdayMath` and test it.
- **Tag names are identity.** Birthdays reference tags by name. Renames and deletes must
  update birthdays in the same DataStore transaction. Enforce case-insensitive uniqueness.
- **No silent data loss.** Deleting a tag keeps its birthdays and removes only the tag;
  deleting a birthday requires confirmation.
- **Backups are portable text.** Export/import uses Android's Storage Access Framework,
  UTF-8 `.txt` files, ISO dates, and pipe-delimited fields with backslash escaping. Imports
  must merge atomically, skip case-insensitive name+date duplicates, never remove existing
  birthdays, and must not request storage permissions.
- **MIT license by BanguDevClub.**

## Architecture

```
data/
  Models.kt              Birthday + HappiData (@Serializable)
  BirthdayRepository.kt  Single DataStore JSON document, transactional mutations
  BirthdayTextFormat.kt  UTF-8 .txt export/import format, parser and duplicate keys
domain/
  BirthdayMath.kt        Next occurrence, countdown, filters, calendar month, grouping
ui/
  HappiViewModel.kt      App state, filters, calendar month, events, midnight refresh
  HappiApp.kt            NavHost, routes, bottom bar, snackbar host
  components/            Reusable design-system composables
  screens/               Upcoming, Calendar, EditBirthday, Tags, BackupScreen, PrivacyScreen, LicenseScreen
  theme/                 Color, Type, Shape, Motion, Theme
  Formatters.kt          Locale-aware date/countdown formatting
```

State is a single `HappiUiState` derived from repository data + filters + today's date.
The ViewModel is activity-scoped and survives configuration changes, including app locale
changes. Edit screens keep drafts in `rememberSaveable` state.

Privacy and Play readiness are maintained in `PRIVACY.md` and `PLAY_COMPLIANCE.md`; update
them whenever data handling, permissions, or dependencies change.

## Build environment

- JDK 21.
- Application ID and Kotlin namespace: `com.cassiofernando.happi`; debug suffix `.debug`.
- Android SDK Platform **37.2** and Build-Tools **36.0.0**.
- `compileSdk` uses AGP 9.5's minor API DSL (`release(37) { minorApiLevel = 2 }`) because
  current AndroidX Compose artifacts require 37.1+ compile SDK.
- Run `./scripts/configure.sh` once to create `.env` (mode 600, gitignored). It is the
  single local source of truth for `JAVA_HOME`, `ANDROID_HOME`, `ADB`, optional
  `ANDROID_SERIAL`, and release-signing values. Build/check scripts source `.env` through
  `scripts/env.sh`; Gradle reads its signing values directly and rejects environment-only
  signing. `local.properties` is derived from `.env` for SDK discovery.
- `scripts/configure.sh` generates a 4096-bit RSA/SHA-256 PKCS#12 keystore with random
  passwords, keeps files mode 600, and archives the previous keystore plus `.env` when
  rotating. Never commit `.env`, `keystores/`, or other signing material.
- Versions live in `gradle/libs.versions.toml`; update them there only.

## Commands

```bash
./scripts/configure.sh  # first-run local setup; also supports signing-key rotation
./scripts/generate-store-assets.py  # Play icon + localized phone/tablet screenshots
./scripts/format.sh     # ktlint/Spotless autofix
./scripts/check.sh      # formatting check + Android Lint + JVM unit tests
./scripts/validate.sh   # full gate incl. debug and release builds
./scripts/lint.sh       # Android Lint only
./scripts/clean.sh
./scripts/reinstall.sh  # device with adb required
./build.sh debug|release|bundle
```

Run `./scripts/check.sh` after code changes. UI changes also need a device/emulator smoke
test; take a screenshot if the screen is visually important. Do not run the full suite
between small edits — batch edits, then validate once.

## Design system

- Colors: `ui/theme/Color.kt` mirrors the light/dark Material 3 palettes from the design
  system. Use `MaterialTheme.colorScheme` in UI code; avoid raw hex values except tag
  accents and hero decoration.
- Typography: Rubik for display/headlines, Plus Jakarta Sans for body/labels, Fira Code for
  countdown numerals (`MonoTextStyle`). Do not use system fonts for branded text. Bundled
  fonts are subsetted to the Latin coverage used by `en`/`pt` and only used weights; adding
  languages, weights, or glyph ranges requires regenerating the subsets and validating
  fallback. Only `en`/`pt` library resources are packaged via `androidResources.localeFilters`.
- Shapes: 6/12/16/24/28dp ramp; pills for chips and buttons; 16dp list cards; 24dp hero and
  bottom sheets.
- Motion: only transform/opacity; 120–280ms; `ExpressiveEasing`, `PressSpring`, and
  `Modifier.pressable` for tactile press feedback. Respect the system animation scale.
- Components: reuse `HappiHeader`, `HappiSubHeader`, `HappiPrimaryButton`, `BirthdayCard`,
  `TagFilterRail`, `MonthCalendarCard`, `HappiTagInputField`, and `HappiBottomBar` before
  creating a new pattern.
- Accessibility: content descriptions on icon-only actions, merged semantics on cards,
  visible selected state, touch areas at least 48dp.

## Coding rules

- Kotlin style is enforced by ktlint through Spotless (`.editorconfig`). Composable names
  are exempt from camelCase naming. Keep lines ≤120 characters.
- Prefer stateless composables that accept `uiState` and callbacks; previews live beside
  screens using `PreviewData`.
- Keep pure date/filter/grouping logic in `domain/` and unit test it. No Android
  dependencies in domain tests.
- DataStore writes go through `BirthdayRepository` and its transaction helpers. Never read
  and rewrite the JSON document outside a single `edit {}` transaction.
- Backup parsing/formatting lives in `data/BirthdayTextFormat.kt`; file access happens in
  `BackupScreen` through the SAF Uri. Keep the format stable and covered by
  `BirthdayTextFormatTest`.
- Follow accessibility and Compose lint guidance. No suppressed warnings without a comment.
- Do not add dead code, compatibility shims, or unused resources. Remove obsolete code in
  the same change.
- `allowBackup` must remain `false` and the manifest must not gain new permissions without
  explicit product approval.

## Verification checklist

1. `./scripts/format.sh`
2. `./scripts/validate.sh` (must be green)
3. For UI changes: install on an API 37 emulator/device and verify light, dark, Portuguese,
   and English.
4. For date logic: add/adjust a `BirthdayMathTest` covering today, leap day, rollover, and
   sorting.
5. For backup changes: run `BirthdayTextFormatTest`, then export, clear app data, and import
   the same file on an emulator/device to prove a full round trip.
6. For data changes: verify old DataStore JSON still decodes (unknown keys are ignored) and
   tag references remain consistent.
7. For privacy/permission changes: update `PRIVACY.md`, the in-app Privacy policy, and
   `PLAY_COMPLIANCE.md` together; verify the release APK still has no `INTERNET` or runtime
   permissions.

## Release

- CI: `.github/workflows/ci.yml` runs validation on pushes to `main` and pull requests.
  Without `.env`, validation builds an unsigned release for checks only.
- Release: tag `v*`, configure signing secrets, and `.github/workflows/release.yml` writes an
  ephemeral `.env` with `./scripts/configure.sh --ci`, builds, and publishes the signed
  APK/AAB.
- Rotate signing keys with `./scripts/configure.sh`, which archives the old key and `.env`
  under `keystores/archive/`. For Play, use Play Console upload-key rotation; direct-install
  updates signed with an old key require uninstall/reinstall.
- Never commit keystores, passwords, `.env`, `local.properties`, or generated build
  artifacts.
