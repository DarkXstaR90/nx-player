# NX Player

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-2.2.20-7F52FF?logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)
![Min SDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0B0D12)
![Target SDK](https://img.shields.io/badge/Target%20SDK-36-0B0D12)
![Offline](https://img.shields.io/badge/Network-100%25%20Offline-22D3EE)
![License](https://img.shields.io/badge/License-MIT-7C5CFF)

A fast, offline-first native Android video player built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **AndroidX Media3**. Designed for smooth local movie, series, and lecture playback with a cinematic dark-first UI, full gesture controls, auto orientation, Bengali/Hindi subtitle support, and zero tracking.

> **Status:** **`v1.0.0`** — All 7 build phases complete! Download the APK from the [Releases](https://github.com/DarkXstaR90/nx-player/releases) page.

---

## Completed Roadmap

- [x] **Phase 1 — Foundation:** Project setup, Dark/AMOLED/Light themes, adaptive icon, fast fade splash screen, scoped media permissions (Android 14+ partial access, 13+, ≤12), 4-tab navigation shell.
- [x] **Phase 2 — Library:** MediaStore scanner + `ContentObserver`, Coil `VideoFrameDecoder` thumbnails, Room database, DataStore preferences, Continue Watching row, grid/list toggle, natural sort, instant search, multi-select actions (share, delete, rename, add to playlist), folder view & drill-down.
- [x] **Phase 3 — Core Player:** Media3 ExoPlayer, pre-first-frame orientation detection (no visible flip), `Auto` / `Always landscape` / `Follow device` modes, immersive mode with cutout support, resume + "Start over", natural-order autoplay next, audio focus & headphone disconnect handling, `"Open with"` intent filter, clear codec-error UI.
- [x] **Phase 4 — Gestures & Controls:** Single tap toggle, double-tap left/right stackable seek, double-tap center play/pause, left vertical brightness swipe, right vertical volume swipe, horizontal seek preview, pinch zoom & pan, long-press 2× speed, edge-gesture ignore zone, screen lock, aspect modes (`Fit`, `Fill`, `Crop`, `16:9`, `4:3`), speed `0.25x`–`3x`.
- [x] **Phase 5 — Tracks & Subtitles:** Adaptive side panel (landscape) / bottom sheet (portrait), SAF external subtitle picker (SRT, VTT, ASS/SSA), Bengali & Hindi Unicode rendering, selectable charset/encoding, size/color/background/position/delay controls.
- [x] **Phase 6 — Extras:** Picture-in-Picture with play/pause & ±10s remote actions, optional `MediaSessionService` background audio, Playlists CRUD + reorder + play all + shuffle, sleep timer, A-B repeat, loop, complete Settings screen.
- [x] **Phase 7 — Polish & Release:** Unit tests (`NaturalSortComparator`, `OrientationResolver`, `SubtitleParser`, `FormatUtils`), TalkBack labels, R8 rules, GitHub Actions CI/CD release pipeline for `v1.0.0`.

---

## Tech Stack

| Area | Choice |
|---|---|
| Language | Kotlin `2.2.20` |
| UI | Jetpack Compose (`2025.10.00` BOM), Material 3 |
| Player | AndroidX Media3 `1.8.0` (ExoPlayer, Session, UI) |
| Architecture | MVVM, unidirectional data flow, repository pattern |
| Async | Coroutines & Flow |
| Database | Room `2.8.1` (KSP) |
| Settings | DataStore Preferences `1.1.7` |
| Thumbnails | Coil `3.3.0` (`coil-video`) |
| DI | Hilt `2.57.2` |
| SDK | `minSdk 24`, `compileSdk 36`, `targetSdk 36` |

## Privacy & Codec Licensing Note

- **Zero network access:** `INTERNET` and `MANAGE_EXTERNAL_STORAGE` permissions are intentionally omitted.
- **FFmpeg decoder note:** AndroidX Media3 hardware and built-in decoders are enabled out of the box. For AC3/EAC3/DTS software decoding, build Media3's optional `media3-decoder-ffmpeg` native extension configured as **LGPLv2.1+** (avoiding GPL components) so it remains license-compatible with distribution.

## Build from Source

```bash
git clone https://github.com/DarkXstaR90/nx-player.git
cd nx-player
./gradlew testDebugUnitTest assembleDebug
```

## License

MIT License — see [LICENSE](LICENSE) for details.
