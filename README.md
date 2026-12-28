# Samsung Music — One UI 8/9 (Jetpack Compose)

A standalone Android music player built with **Jetpack Compose**, styled using exact **One UI 8/9 design tokens** extracted from `sesl-androidx` and `oneui-design`, and powered by **InnerTubeX (`9470423464`)** + **AndroidX Media3 ExoPlayer** (supporting Direct, HLS, and SABR audio streams with background `MediaSession` controls).

## Highlights

- **Authentic One UI 8/9 Compose Design System** (`ui/theme/OneUiTokens.kt`)
  - Extracted dark and light SESL surface tokens (`#010102` canvas, `#17171A` grouped cards, `#2D2D30` mood chips & pill play buttons, `#387AFF` One UI primary blue)
  - Exact `26.dp` grouped card radius (`sesl_rounded_corner_radius`), `26.dp` dialog/mini-player corners, and `34.dp` floating nav capsule
  - Signature Samsung One UI recoil physics (`100ms` press-down / `350ms` cubic bezier release from `sesl_recoil_*.xml` and `SeslAnimationUtils.java`)
- **Home Screen**
  - Bold `"Samsung Music"` header with quick search
  - 5-slide animated **Hero Wave Banner** (`"Your 2026 in Music"`, multi-strand luminous sinusoidal Bezier ribbons, `1/5` counter badge)
  - Mood filter chips (`Energise`, `For you`, `Relax`, `Sleep` + live YouTube Music chips)
  - `"Listen again"` horizontal carousel with full-width pill Play buttons
  - `"Mixed for you"` vertical rows with compact pill Play buttons
- **Floating Glassmorphic Mini-Player & Capsule Navigation**
  - Translucent dark glass surfaces with top-lit gradient border strokes
  - Glowing blue-to-indigo progress bar along the bottom edge of the mini-player
  - Animated sliding active pill capsule for **Home**, **Discover**, and **Menu**
- **Full YouTube Music Streaming via InnerTubeX**
  - `Direct`, `HLS`, and custom `SabrDataSource` streaming into Media3 `ExoPlayer`
  - Background `PlaybackService` (`MediaSessionService`) for lockscreen and notification controls
  - Live search with `SearchFilter` chips (`All`, `Songs`, `Albums`, `Playlists`, `Artists`)
  - Discover charts + moods & genres grid
  - Album / Playlist / Artist detail pages
  - Full-screen **Now Playing** sheet with synced lyrics (`syncedLyrics`), plain lyrics fallback, and interactive Up Next queue
  - Persistent DataStore preferences for Liked Songs, Recently Played, Audio Quality, and Theme (`Dark` / `Light` / `System`)

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug
```

Debug APK output:
`app/build/outputs/apk/debug/app-debug.apk`
