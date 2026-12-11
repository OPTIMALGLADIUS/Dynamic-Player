# Dynamic Player

**Version 0.3.0** · Android 8.0+ (API 26) · Kotlin + Jetpack Compose

Dynamic Player is a lightweight Android music player with synced lyrics that
float over other apps. Play local files or stream independent music online,
and keep the line currently being sung in a system overlay while the app is
swiped away.

## Features

- Local audio playback through the system file picker (SAF), powered by Media3
- Online search and streaming through the public [Audius](https://audius.co)
  catalog — no account or API key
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

Each CI build publishes a matching `.sha256` checksum. The APK is verified with
`apksigner`, and its signer certificate is checked against the pinned
fingerprint before the artifact is published. With the Android SDK build-tools
installed:

```bash
sha256sum -c dynamic-player-v0.3.0.apk.sha256
apksigner verify --print-certs dynamic-player-v0.3.0.apk
```

The release signing certificate SHA-256 fingerprint is:

```text
86d637b304431392fa6fa5736339b829b1627fad163cc62464e12242d813cf00
```

CI verifies this fingerprint on every signed build and fails if the APK was
signed with a different key, so it stays constant across releases.

## Using the app

1. Tap **Pick music** and choose one or more audio files, or tap a track in
   **Online music** to start streaming from Audius.
2. Start playback.
3. Allow **Display over other apps** when asked.
4. Turn on **Floating lyrics**.

The overlay appears only while a track is loaded and lyrics are available.
Only the line currently being sung is shown, wrapped across multiple lines when
the text size is larger.

If a track has no lyrics, open the app and import a matching `.lrc` file while
that track is playing; the overlay updates immediately.

## Online music

The **Online music** card searches the public Audius catalog, which hosts
independent artists and is free to stream without an account. Trending tracks
load first; enter a song or artist and press search to browse results. Tapping a
result queues the visible results and starts playback, so next/previous and the
media notification work as usual.

Online tracks behave like local tracks for lyrics: the app looks up synced
lyrics on LRCLIB by title, artist, and duration, and you can import an `.lrc`
file when nothing is found. Streaming needs a network connection, and the
online catalog is Audius — not YouTube Music, Spotify, or Apple Music.

Audio and artwork in this section are provided by [Audius](https://audius.co).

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
verify its signature and certificate, and publish a SHA-256 checksum next to it.
Tagged builds attach the APK and checksum directly to the GitHub release.

## Project layout

```
app/
  online/     Audius search, streaming metadata, online search state
  playback/   MediaSessionService, ExoPlayer, overlay ticker
  lyrics/     LRC parser, LRCLIB client and cache, sync coordinator
  overlay/    WindowManager overlay, karaoke view, settings
  tile/       Quick Settings tile
  ui/         Jetpack Compose player screen
```

The LRC parser and timing logic are plain Kotlin with no Android dependencies
and are covered by JVM unit tests. Audius response parsing is also unit-tested
without Android.

## Limitations

- Force-stopping the app from system settings stops playback and the overlay.
  Swiping it from recents does not.
- Lock-screen and overlay behavior can vary between device manufacturers.
- Some vendors require disabling battery optimization for reliable background
  playback.
- The overlay is non-interactive by design, so it never steals touches.
- Online playback needs a network connection. Audius tracks are independent
  releases, so a song you know from a major streaming service may not be there.
- Online lyrics depend on LRCLIB having a match; importing an `.lrc` file is
  always available as a fallback.

## License

MIT. See [LICENSE](LICENSE).
