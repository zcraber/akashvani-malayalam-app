# Changelog

All notable changes to **Akashvani Malayalam** are documented in this file.

## [1.0.1] - 2026-12-18

### Added
- Recently played stations now automatically move to the top of the station grid (most recently played first) and persist across app restarts.

### Changed
- Merged the Play and Stop controls into a single morphing **Play / Stop** button in the bottom player bar.
- Improved visibility of the dark mode Moon icon in the theme switch with a light color tint (`#F8FAFC`) against the dark thumb.
- Bumped app version to `1.0.1` (`versionCode` 2).

## [1.0.0] - 2026-12-18

### Added
- Native Android app built with Kotlin, Jetpack Compose, Material 3 (Material You), and AndroidX Media3 (ExoPlayer HLS).
- Dynamic Material You theming on Android 12+ with an Akashvani royal-blue tonal fallback on Android 8–11 and a Light/Dark mode switch in the top app bar.
- Google Podcasts-inspired adaptive station artwork grid and persistent docked bottom player bar.
- Support for 11 Akashvani Malayalam and Lakshadweep radio stations with bundled station logos and an adaptive launcher icon.
- Background playback via `MediaSessionService` with media notification and lockscreen controls.
- Persisted volume slider (`0–100%`), mute/unmute toggle, and last-selected station memory.
- Automatic daily stream URL updating via `WorkManager` (`StreamUpdateWorker`) and on-demand refresh via `StreamUrlUpdater` scraping `https://akashvani.gov.in/radio/live.php` with variant-safe station matching.
- Unit tests in `StreamUrlUpdaterTest`, MIT `LICENSE`, and GitHub Actions CI workflow (Node 24-compatible action versions) that builds `akashvani-malayalam-{version}.apk` and publishes GitHub Releases.

### Changed
- Simplified player transport controls to **Play + Stop** only for live radio playback so stopping tears down the live HLS buffer and replaying reconnects cleanly at the live edge.
- Upgraded build toolchain to Gradle 9.9.4 and Android Gradle Plugin 9.5.0, and enabled GitHub Release publishing on `main`/`master` pushes as well as tag pushes and manual runs.
