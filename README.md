<div align="center">
  <img src="assets/sonara-logo.svg" alt="Sonara" width="140" height="140" />
  <h1>Sonara</h1>
  <p><strong>A Material Design YouTube Music client for Android</strong></p>
</div>

---

## Features

- **YouTube Music Streaming** — Stream songs, albums, playlists, and podcasts with background playback
- **Offline Downloads** — Save tracks and playlists for offline listening
- **Synced Lyrics** — Time-synced lyrics support while playing
- **Listen Together** — Real-time synchronized listening sessions
- **Android Auto & Cast** — Car mode and local media casting support
- **Material You Design** — Dynamic theming, custom icon packs, and smooth animations
- **Audio & Playback Controls** — Built-in Opus decoding, equalizer, skip silence, and playback speed controls

## Building from Source

### Prerequisites

- **JDK 25** (`>= 25.0.5.1`)
- **Android SDK**

### 1. Clone submodules

```bash
git clone --depth 1 https://github.com/xiph/opus.git opusDecoder/src/main/jni/libopus
git clone --depth 1 https://github.com/MetrolistGroup/metroproto.git metroproto
```

### 2. Build Release APK

```bash
./gradlew :androidApp:assembleStandardRelease
```

The output APK is generated at:
`androidApp/build/outputs/apk/standard/release/`

## Automated Builds (GitHub Actions)

This repository includes a [GitHub Actions workflow](.github/workflows/build-release-apk.yml) that automatically builds the `standardRelease` APK and uploads it as a downloadable workflow artifact (`sonara-standard-release-apk`).

## License

See [LICENSE](LICENSE) for details.
