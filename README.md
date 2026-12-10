# Dynamic Player

A minimal Android music player whose **synced lyrics float over other apps**.
While a song plays, the current line is drawn in a system overlay window and
fills in time with the music. The overlay can be toggled at any time and keeps
working after the app is swiped away, because playback runs in a foreground
media service.

## Features (v0.1)

- Local audio playback via the system file picker (SAF), powered by Media3/ExoPlayer
- Media session with notification and lock-screen controls
- Synced lyrics from [LRCLIB](https://lrclib.net) with on-device caching
- Manual `.lrc` import for the current track (works offline)
- Word-by-word karaoke sync from enhanced LRC (`<mm:ss.xx>` tags), in the
  overlay and the in-app lyric view
- Plain line display when a file only has line-level timestamps (no fake fill)
- Karaoke-style line fill in the floating overlay
- Quick Settings tile and in-app switch to toggle the overlay
- Overlay position, text size, opacity, and timing offset settings
- Line-level sync engine that is pure Kotlin and unit-tested in CI

## Build

Every push to `main` runs `.github/workflows/android.yml` and produces an
installable debug APK:

1. Open the repo's **Actions** tab.
2. Select the latest **Android CI** run.
3. Download the `dynamic-player-debug-<sha>` artifact.
4. Install the APK on a device (Android 8.0 / API 26 or newer).

The APK is signed with the runner's debug key, so it can be sideloaded directly.

## Using the overlay

1. Pick one or more audio files.
2. Start playback.
3. Tap **Grant overlay access** and allow "Display over other apps".
4. Turn on **Floating lyrics**.
5. Optionally add the **Lyrics overlay** Quick Settings tile for one-tap access.

The overlay appears only when a track is loaded **and** lyrics are available;
it never shows a placeholder when nothing is playing. Only the line currently
being sung is displayed, wrapped across multiple lines when needed.

If a track has no synced lyrics, open the app and import a matching `.lrc`
file while that track is playing; the overlay reloads immediately.

## Word-synced lyrics

Enhanced LRC puts a timestamp before every word:

```
[00:12.00]<00:12.00>Hello <00:12.50>big <00:13.00>world
```

Import such a file for the current track and both the overlay and the in-app
lyric view highlight each word as it is sung. Files without `<mm:ss.xx>` word
tags are displayed as plain lines (no estimated fill). LRCLIB serves
line-level lyrics, so word-by-word sync comes from imported `.lrc` files.

## Limitations

- Force-stopping the app (Settings > Force stop) kills playback and the overlay.
  Swiping it from recents does not.
- Lock-screen overlay behavior varies by OEM and is best-effort.
- Some OEM skins require disabling battery optimization for reliable background
  playback.
- Lyrics are line-synced by default. Word-level highlighting appears only when
  the `.lrc` file contains enhanced `<mm:ss.xx>` word tags; line-only files are
  shown as plain lines instead of an estimated fill.
- The overlay is intentionally non-interactive so it never steals touches.

## Architecture

```
app/
  playback/   MediaSessionService, ExoPlayer, overlay ticker
  lyrics/     LRC parser, LRCLIB client/cache, sync coordinator
  overlay/    WindowManager overlay, custom lyric view, settings
  tile/       Quick Settings tile
  ui/         Jetpack Compose player screen
```

The timing engine (`lyrics/LrcParser.kt`, `Lyrics.indexAt`) has no Android
dependencies and is covered by JVM unit tests.

## License

MIT. See [LICENSE](LICENSE).
