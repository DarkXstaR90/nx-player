# NX Player

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-2.2.20-7F52FF?logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)
![Min SDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0B0D12)
![Target SDK](https://img.shields.io/badge/Target%20SDK-36-0B0D12)
![Offline](https://img.shields.io/badge/Network-100%25%20Offline-22D3EE)
![License](https://img.shields.io/badge/License-MIT-7C5CFF)

A fast, offline-first native Android video player built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **AndroidX Media3**. Designed for smooth local movie, series, and lecture playback with a cinematic dark-first UI and zero tracking.

> **Status:** `v0.1.0-alpha.1` — **Phase 1: Foundation** complete. Installable debug APK available on the [Releases](https://github.com/DarkXstaR90/nx-player/releases) page.

---

## Highlights (Phase 1)

- **Privacy-first by design:** No `INTERNET` permission, no `MANAGE_EXTERNAL_STORAGE`, no ads, no analytics.
- **Scoped media permissions:** Supports Android 14+ partial access (`READ_MEDIA_VISUAL_USER_SELECTED` with **Manage access** banner), Android 13+ (`READ_MEDIA_VIDEO`), and Android 12 and below (`READ_EXTERNAL_STORAGE`), with friendly rationale and denied-recovery screens.
- **Cinematic theme system:** Dark (`#0B0D12` / `#151922` / `#7C5CFF` / `#22D3EE`), **AMOLED Black**, and **Light** themes persisted via DataStore.
- **Original branding & fast launch:** Adaptive launcher icon and 200 ms fade-out splash screen with no artificial delay.
- **Navigation shell:** 4-tab Material 3 bottom bar (**Videos**, **Folders**, **Playlists**, **Settings**) with edge-to-edge layout.

---

## Roadmap

- [x] **Phase 1 — Foundation:** Project setup, theme system, adaptive icon, splash screen, permissions flow, navigation shell.
- [ ] **Phase 2 — Library:** MediaStore scanner + `ContentObserver`, Coil video thumbnails, grid/list toggle, sort, instant search, multi-select actions, folder view.
- [ ] **Phase 3 — Core Player:** Media3 ExoPlayer, auto orientation before first frame, immersive mode, resume playback.
- [ ] **Phase 4 — Gestures & Controls:** Brightness/volume/seek swipes, double-tap seek, pinch zoom/pan, long-press 2× speed, screen lock, aspect ratios, speed control.
- [ ] **Phase 5 — Tracks & Subtitles:** Audio/subtitle tracks, external SAF subtitles (SRT/VTT/ASS) with Bengali & Hindi rendering and encoding selection, FFmpeg audio decoder.
- [ ] **Phase 6 — Extras:** Picture-in-Picture, background audio session, playlists, sleep timer, A-B repeat, full settings.
- [ ] **Phase 7 — Polish & Release:** Animations, TalkBack accessibility, performance tuning, signed release AAB with R8.

---

## Tech Stack

| Area | Choice |
|---|---|
| Language | Kotlin `2.2.20` |
| UI | Jetpack Compose (`2025.10.00` BOM), Material 3 |
| Player | AndroidX Media3 `1.8.0` (ExoPlayer, Session, UI) |
| Architecture | MVVM, unidirectional data flow |
| Async | Coroutines & Flow |
| Database | Room `2.8.1` (KSP) |
| Settings | DataStore Preferences `1.1.7` |
| Thumbnails | Coil `3.3.0` (`coil-video`) |
| DI | Hilt `2.57.2` |
| SDK | `minSdk 24`, `compileSdk 36`, `targetSdk 36` |

---

## Build from Source

Prerequisites: **JDK 17+**, **Android SDK** (API 36), and Gradle wrapper (included).

```bash
git clone https://github.com/DarkXstaR90/nx-player.git
cd nx-player
./gradlew assembleDebug
```

The APK will be generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

---

## Install Pre-built APK

1. Download `NX-Player-v0.1.0-alpha.1-debug.apk` from the latest [GitHub Release](https://github.com/DarkXstaR90/nx-player/releases).
2. Verify integrity (optional):
   ```bash
   sha256sum -c SHA256SUMS.txt
   ```
3. On your Android device, allow installing unknown apps for your browser/file manager and tap the APK to install.

---

## License

MIT License — see [LICENSE](LICENSE) for details.
