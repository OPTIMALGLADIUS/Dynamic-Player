# Dynamic Player

**Version 0.1.0** · Android 8.0+ (API 26) · Kotlin + Jetpack Compose

Dynamic Player is a lightweight Android music player with synced lyrics that
float over other apps. While a track plays, the line currently being sung is
drawn in a system overlay, and playback keeps running in a foreground media
service even after the app is swiped away.

## Features

- Local audio playback through the system file picker (SAF), powered by Media3
- Media session with notification and lock-screen controls
- Synced lyrics from [LRCLIB](https://lrclib.net), cached on device
- Manual `.lrc` import for the current track, fully offline
- Word-by-word karaoke highlight from enhanced LRC files, in both the overlay
  and the in-app lyric view
- Floating overlay that stays on top of other apps while music plays
- Overlay toggle in the app and a **Lyrics overlay** Quick Settings tile
- Adjustable text size, background opacity, screen position, and timing offset

## Install

Installable APKs are published on the
[Releases](https://github.com/OPTIMALGLADIUS/Dynamic-Player/releases) page.

1. Download the latest `dynamic-player-*.apk`.
2. Open the file on your phone.
3. If prompted, allow your browser or file manager to install unknown apps.
4. Android 8.0 (API 26) or newer is required.

Release APKs are signed with a consistent release key, so future releases can
be installed over earlier ones. If Android shows a Play Protect warning for a
sideloaded app, choose **Install anyway**. Debug APKs from CI are signed with a
temporary debug key and are intended for testing only.

## Using the app

1. Tap **Pick music** and choose one or more audio files.
2. Start playback.
3. Allow **Display over other apps** when asked.
4. Turn on **Floating lyrics**.

The overlay appears only while a track is loaded and lyrics are available.
Only the line currently being sung is shown, wrapped across multiple lines when
the text size is larger.

If a track has no lyrics, open the app and import a matching `.lrc` file while
that track is playing; the overlay updates immediately.

## Word-synced lyrics

Enhanced LRC puts a timestamp before every word:

```
[00:12.00]<00:12.00>Hello <00:12.50>big <00:13.00>world
```

When such a file is imported, each word is highlighted as it is sung.
Files with only line-level timestamps are shown as plain lines, without an
estimated word fill. LRCLIB serves line-synced lyrics, so word-by-word sync
comes from imported files.

## Build from source

Requirements: JDK 17, Android SDK Platform 36, and Build Tools 36.0.0.

```bash
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

Release builds are signed in CI from the repository's signing secrets. For a
local signed release, provide a keystore through `keystore.properties`
(gitignored) or the `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` environment variables, then:

```bash
./gradlew :app:assembleRelease
```

The CI workflow runs unit tests and builds a debug APK on every push. Pushing a
`v*` tag builds the signed release APK, verifies its signature, and attaches it
directly to a GitHub release.

## Project layout

```
app/
  playback/   MediaSessionService, ExoPlayer, overlay ticker
  lyrics/     LRC parser, LRCLIB client and cache, sync coordinator
  overlay/    WindowManager overlay, karaoke view, settings
  tile/       Quick Settings tile
  ui/         Jetpack Compose player screen
```

The LRC parser and timing logic are plain Kotlin with no Android dependencies
and are covered by JVM unit tests.

## Limitations

- Force-stopping the app from system settings stops playback and the overlay.
  Swiping it from recents does not.
- Lock-screen and overlay behavior can vary between device manufacturers.
- Some vendors require disabling battery optimization for reliable background
  playback.
- The overlay is non-interactive by design, so it never steals touches.

## License

MIT. See [LICENSE](LICENSE).
