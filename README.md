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

Download the latest APK from the
[Actions](https://github.com/OPTIMALGLADIUS/Dynamic-Player/actions/workflows/android.yml)
page (open the newest successful run and download the `dynamic-player-*.apk`
artifact), or from [Releases](https://github.com/OPTIMALGLADIUS/Dynamic-Player/releases)
for tagged versions.

1. Download the `.apk` and its `.sha256` file.
2. Open the APK on your phone.
3. If prompted, allow your browser or file manager to install unknown apps.
4. Android 8.0 (API 26) or newer is required.

Because the app is installed outside Google Play, Android asks you to allow
installs from an unknown source, and Play Protect may offer to scan the file.
This is Android's normal sideloading policy for every app distributed this way,
including correctly signed apps. It is not a sign that the APK is unsigned or
tampered with.

On Android 13 and newer, **Display over other apps** can also be blocked by
restricted settings for sideloaded apps. If the switch is greyed out:

1. Open Settings → Apps → Dynamic Player.
2. Tap the ⋮ menu → **Allow restricted settings**.
3. Return to the app and grant **Display over other apps** again.

Release APKs are signed with a stable key, so newer builds install over older
ones. Debug APKs from CI use an ephemeral debug key and are for testing only.

## Verify your download

Each CI build publishes a matching `.sha256` checksum and a signed build
provenance attestation. The checksum and the pinned signing certificate are
always checked; the attestation is retried if GitHub's transparency log is
temporarily unavailable. With the [GitHub CLI](https://cli.github.com) and the
Android SDK build-tools installed:

```bash
sha256sum -c dynamic-player-v0.1.0.apk.sha256
gh attestation verify dynamic-player-v0.1.0.apk --repo OPTIMALGLADIUS/Dynamic-Player
apksigner verify --print-certs dynamic-player-v0.1.0.apk
```

The release signing certificate SHA-256 fingerprint is:

```text
86d637b304431392fa6fa5736339b829b1627fad163cc62464e12242d813cf00
```

CI verifies this fingerprint on every signed build and fails if the APK was
signed with a different key, so it stays constant across releases.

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

The CI workflow runs unit tests and publishes a debug APK with its checksum on
every push. Tagged builds and manual runs also build the signed release APK,
verify its signature and certificate, generate a SHA-256 checksum, and attach a
GitHub build provenance attestation.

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
