# Changelog

All notable changes to Happi are documented in this file.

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
