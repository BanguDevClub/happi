# Changelog

All notable changes to Happi are documented in this file.

## 0.0.4 — 2026-12-07

### Size and build optimization

- Removed unused bundled font weights (Rubik 400/500 and Fira Code 500).
- Subset the remaining bundled fonts to the Latin glyph coverage used by English and
  Brazilian Portuguese. Missing glyphs fall back to the system font.
- Restricted packaged library resources to the `en` and `pt` locales, removing unused
  AndroidX translations from `resources.arsc`.
- Excluded Kotlin coroutines debug probes from release packaging.
- Kept R8 code shrinking, resource shrinking, optimized resource shrinking, full mode,
  and configuration-cache builds enabled.

### Results

| Artifact | 0.0.3 | 0.0.4 | Reduction |
| --- | ---: | ---: | ---: |
| Signed release APK | 3,199,200 B | 2,351,893 B | 847,307 B (26.5%) |
| Release AAB | 6,190,053 B | 5,560,121 B | 629,932 B (10.2%) |

### Version

- Version name: `0.0.4`
- Version code: `4`
- Package: `com.cassiofernando.happi`

## 0.0.3 — 2026-12-06

### Fixed

- Deleting a birthday no longer leaves the app on a blank screen. The edit screen now
  navigates back exactly once, after the deletion is reflected in app state, instead of
  popping the navigation back stack twice.

### Performance and battery

- UI state now uses `SharingStarted.WhileSubscribed(5_000)`, so DataStore collection and
  UI-state derivation stop shortly after the last lifecycle-aware collector goes away.
- Midnight countdown refreshes now run only while the app is at least `STARTED`. The
  background timer was removed, and the date is refreshed again whenever the app returns
  to the foreground.
- Removed the redundant activity resume refresh; date rollover is now owned by the
  foreground lifecycle.
- No new permissions, network access, analytics, ads, or background services were added.

### Version

- Version name: `0.0.3`
- Version code: `3`
- Package: `com.cassiofernando.happi`
