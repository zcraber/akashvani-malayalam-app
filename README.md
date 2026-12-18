# Akashvani Malayalam (Android)

> [!WARNING]
> This is a fully vibe-coded app built for personal use using Gemini 4 Hydrogen. Anyone choosing to build, install, or use it does so entirely at their own risk.

Lightweight, minimal Material You Android radio app inspired by Google Podcasts, built with Kotlin, Jetpack Compose, Material 3, and AndroidX Media3 (ExoPlayer).

## Features

- **Material You (Material 3) with Dark Mode Switch**: Uses Android 12+ dynamic colors with an Akashvani royal-blue tonal fallback on Android 8–11, plus a Sun/Moon Material 3 switch in the top app bar.
- **Google Podcasts-Inspired Layout**: Clean rounded-square station artwork grid (`assets/` logos bundled as drawables) with active equalizer indicators and a docked bottom player bar.
- **Playback & Volume Controls**:
  - Single **Play / Stop** morphing button (`MediaSessionService` background playback + notification/lockscreen controls) that starts at the live edge or stops and releases the live HLS buffer.
  - **Mute / Unmute** toggle and **Volume** slider (`0–100%`) with persisted settings.
- **Automatic Stream URL Updates**:
  - `StreamUrlUpdater` scrapes `https://akashvani.gov.in/radio/live.php` (`var channels` JS map + `<li data-channel>` HTML elements using Jsoup) and updates the 11 curated stations with variant-safe matching.
  - `StreamUpdateWorker` runs automatically every 24 hours via `WorkManager` when connected, and the top bar refresh icon triggers an immediate on-demand sync.

## Stations Included

- Akashvani Devikulam
- Akashvani Kannur
- FM Rainbow Kochi
- Akashvani Kochi
- Akashvani Calicut
- Akashvani Kozhikode Real FM
- Akashvani Manjeri
- Akashvani Thrissur
- Akashvani Kerala
- VB MALAYALAM
- Akashvani Kavaratti

## Build & Run

1. Open this folder in **Android Studio** (JDK 17, Android SDK 35).
2. Let Gradle sync (`gradle-wrapper.properties` targets Gradle 9.9.4).
3. Run on an Android 8.0+ (API 26+) device or emulator, or run unit tests with `./gradlew testDebugUnitTest` (or `gradle testDebugUnitTest`).

## Releases & Changelog

- Pushing to `main`/`master`, pushing a `v*` tag (e.g. `v1.0.0`), or manually triggering the **Android CI & Release** GitHub Actions workflow builds `akashvani-malayalam-{version}.apk` and publishes it to GitHub Releases.
- See [CHANGELOG.md](CHANGELOG.md) for release notes.

## License

This project is licensed under the MIT License — see [LICENSE](LICENSE) for details.
