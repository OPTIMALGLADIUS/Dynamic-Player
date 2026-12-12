# Dynamic Player

**Version 0.7.0** · Android 8.0+ (API 26) · Kotlin + Jetpack Compose

Dynamic Player is a lightweight Android music player with synced lyrics that
float over other apps. Play local files or stream independent music online,
and keep the line currently being sung in a system overlay while the app is
swiped away.

The app now uses an Echo Music–inspired interface: a warm, blush-toned home and
search experience, a floating tab bar, a docked mini player, and an immersive
artwork-driven full player with Song, Lyrics, and Queue tabs. Settings is
organised into clear categories — Appearance, Lyrics, Floating lyrics,
Playback, Library & queue, and About — with light, dark, and follow-system
themes, optional Material You colours, and a richer animated lyric view.

## Features

- Local audio playback through the system file picker (SAF), powered by Media3
- Online search and streaming from YouTube Music through its public InnerTube
  API — no account, API key, or YouTube app required
- Echo Music–style browsing with Home, Search, and Settings tabs, a floating
  navigation pill, and a mini player that opens the full player
- Light, dark, and follow-system themes with six accent palettes, optional
  Material You / wallpaper colours, pure black, and an artwork-backdrop toggle
- Categorised Settings with dedicated Appearance, Lyrics, Floating lyrics,
  Playback, Library & queue, and About pages
- Immersive full player with Song, Lyrics, and Queue tabs; swipe between tabs,
  see the cover art, skip by a configurable interval, and tap any lyric or queue
  row to jump to it
- Animated in-app lyrics with word-by-word karaoke fill, active-line scaling and
  glow, smooth auto-scroll, and adjustable text size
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
sha256sum -c dynamic-player-v0.7.0.apk.sha256
apksigner verify --print-certs dynamic-player-v0.7.0.apk
```

The release signing certificate SHA-256 fingerprint is:

```text
86d637b304431392fa6fa5736339b829b1627fad163cc62464e12242d813cf00
```

CI verifies this fingerprint on every signed build and fails if the APK was
signed with a different key, so it stays constant across releases.

## Using the app

1. On **Home**, tap a hero card or a **Quick picks** tile to stream from
   YouTube Music. Tap a mood chip to search that topic.
2. Open the **Search** tab to search the catalog or browse a genre.
3. Open the **Settings** tab. **Appearance** holds light/dark/system mode,
   Material You, pure black, palettes, and player toggles. **Library & queue**
   is where you choose local audio or import an `.lrc` for the current track.
4. Start playback and tap the mini player to open the immersive player. Use the
   **Song**, **Lyrics**, and **Queue** tabs, or swipe sideways, to switch views.
5. Open **Settings → Floating lyrics**, allow **Display over other apps** when
   asked, then turn on the overlay. The same page holds size, background,
   position, and timing controls.

The overlay appears only while a track is loaded and lyrics are available.
Only the line currently being sung is shown, wrapped across multiple lines when
the text size is larger.

If a track has no lyrics, open the app and import a matching `.lrc` file while
that track is playing; the overlay updates immediately. You can also tap
**Import .lrc** directly from the player or the Lyrics tab.

## Online music

**Home** and **Search** stream the YouTube Music catalog through InnerTube, the
endpoint used by the YouTube Music web client. Trending tracks load on Home;
search for a song or artist, or tap a browse category to explore a genre.
Tapping a track queues the visible results and starts playback, so
next/previous, the media notification, lock-screen controls, and the Queue tab
work as usual. Stream quality — High, Balanced, or Data saver — is selected in
**Settings → Playback**.

This is an **unofficial client**. It needs no Google account, and it only reads
public catalog data and resolves public stream URLs. Stream links are resolved
when a track starts, because YouTube's CDN URLs are short-lived.

Online tracks behave like local tracks for lyrics: the app looks up synced
lyrics on LRCLIB by title, artist, and duration, and you can import an `.lrc`
file when nothing is found. Streaming needs a network connection. Downloaded
or offline playback of online tracks is not supported.

YouTube Music is a trademark of Google LLC. Dynamic Player is not affiliated
with or endorsed by Google or YouTube. The private InnerTube API can change at
any time, which may temporarily break online playback until the client is
updated.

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
  online/     YouTube Music InnerTube client, stream resolution, search state
  playback/   MediaSessionService, ExoPlayer, overlay ticker
  lyrics/     LRC parser, LRCLIB client and cache, sync coordinator
  overlay/    WindowManager overlay, karaoke view, settings
  tile/       Quick Settings tile
  ui/         Echo-inspired Compose screens, floating nav, mini and full player
```

The LRC parser and timing logic are plain Kotlin with no Android dependencies
and are covered by JVM unit tests. YouTube Music/InnerTube response parsing and
stream selection are also unit-tested without Android.

## Limitations

- Force-stopping the app from system settings stops playback and the overlay.
  Swiping it from recents does not.
- Lock-screen and overlay behavior can vary between device manufacturers.
- Some vendors require disabling battery optimization for reliable background
  playback.
- The overlay is non-interactive by design, so it never steals touches.
- Online playback needs a network connection. It uses YouTube Music's private
  InnerTube API, so it is unofficial and can break when YouTube changes its
  client. Availability follows the public YouTube Music catalog.
- Online lyrics depend on LRCLIB having a match; importing an `.lrc` file is
  always available as a fallback.

## License

Dynamic Player is free software licensed under the **GNU General Public License
v3.0** (GPL-3.0). See [LICENSE](LICENSE) and [NOTICE](NOTICE).

The project was previously MIT-licensed. It moved to GPL-3.0 because the online
playback approach and parts of the InnerTube client were implemented with
reference to [Echo Music](https://github.com/EchoMusicApp/Echo-Music), which is
GPL-3.0. YouTube Music is a trademark of Google LLC; this project is not
affiliated with or endorsed by Google or YouTube.
