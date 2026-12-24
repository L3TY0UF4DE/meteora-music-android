# Meteora Music for Android

A native Kotlin / Jetpack Compose Jellyfin music client for Android. It is a
port of the iPhone app with the same dark visual language, the same Jellyfin
behaviour and the same screen set. It streams the original file from your
server, so the codec, bitrate, sample rate, bit depth and channels shown in
the app are what you're actually hearing.

This is the standalone Android repository in the Meteora Music suite. The
iPhone, Mac and Linux versions live in their own repositories.

## Features

- **Same screens as the iPhone app:** login (the session is encrypted with an
  Android Keystore AES-GCM key), Home with recently added albums and library
  shortcuts, Albums grid, album pages with Play / Shuffle and track rows with
  audio detail, Artists grid and artist pages, Songs with A–Z sections, a
  debounced Search tab, Settings with the same toggles and sign out, and a
  full-screen Now Playing page.
- **Music library switcher:** the Layers button next to Settings on Home lists the server's music libraries (Jellyfin views); the chosen library is remembered per account + server and scopes albums, artists, songs, recent albums and Search.
- **iPhone-matched layout:** rounded cards, a floating rounded tab bar, inset mini player, 20 pt section headers and the same labels/copy as the iOS app. Layout density scales automatically from the 390 pt iPhone-width reference toward smaller displays.
- **Now Playing:** artwork-tinted ambient background, large artwork, song /
  artist / album, scrubber with elapsed and negative remaining time, an Audio
  Quality card (codec · sample rate; bitrate · bit depth · channels),
  transport with a lyrics button, and Jellyfin lyrics. Synced lines highlight
  and auto-scroll; tapping a line seeks to it. Plain lyrics and the
  not-found / retry / error states are included with "Lyrics from Jellyfin"
  attribution.
- **Queue controls:** every album card and song row has a ⋮ menu with **Play Next** (an album queues its full track list in order), **Play After Current Album**, and **Add to Queue**.
- **Mini player** pinned above the tab bar on every tab, album, artist and
  search page, with artwork, title / artist, play-pause, next, progress line,
  and a whole-bar tap that opens the full player.
- **Playback:** ExoPlayer streaming the original file, a foreground service
  with an Android MediaSession (notification, lock screen and Bluetooth
  controls), auto-advance through the queue, and Jellyfin Sessions reporting
  (start, 8-second progress heartbeats, pause/resume/seek reports, stop).
- **Debug auto-login:** launch a Debug build with intent extras `server` /
  `user` / `pass` and the app signs in automatically.

## Requirements

- JDK 17+ (developed with Temurin 21)
- Gradle 8.9+ (8.14.9 used; the included `./gradlew` wrapper pins this)
- Android SDK platform 34, build-tools 34.0.0
- minSdk 26 (Android 8.0), targetSdk 34

The Android build uses AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.09,
Media3 ExoPlayer 1.4.1, OkHttp, Coil and kotlinx-serialization.

## Build and run

From this repo root:

```bash
export ANDROID_HOME=/path/to/Android/Sdk
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
`local.properties` is gitignored.

With an emulator or device connected, launch straight into the mock library:

```bash
adb shell am start -n com.thomaswiebe.jellytune/.MainActivity \
  --es server http://<host>:8096 --es user <user> --es pass <password>
```

From inside the emulator, the host machine is `10.0.2.2` (or use
`adb reverse tcp:8096 tcp:8096` and connect to `127.0.0.1:8096`).

## Testing without a server

A small mock Jellyfin server is included for testing:

```bash
python3 Tools/mock_server.py --port 8096
```

The mock server implements auth, items, search, artwork, ranged audio
streaming, lyrics, `/Items/{id}/Download` and the Sessions playback-reporting
endpoints.

## Project layout

```
app/src/main/java/com/thomaswiebe/jellytune/
  data/     Jellyfin client and models, lyrics parsing/cache
  core/     session and credential store, library, reporting, settings
  player/   ExoPlayer service and PlayerController
  ui/       theme, components, login, Home, tabs, album/artist pages,
            search, Now Playing, Settings
  MainActivity.kt
app/src/main/res/   launcher icons and strings
app/build.gradle.kts, settings.gradle.kts, gradle.properties
gradle/wrapper + gradlew
```
