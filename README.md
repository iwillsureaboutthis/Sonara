<div style="display: flex; gap: 1.5rem; align-items: center;">
  <img src="assets/sonara-logo.svg" alt="Sonara logo" width="160" height="160" />
  <div>
    <h1>Sonara</h1>
    <h3>A Material Design YouTube Music client for Android</h3>
    <p>
      <img src="https://img.shields.io/badge/Version-5.0.2-7C4DFF?style=for-the-badge&labelColor=0d1117" alt="Version 5.0.2" />
      <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-blue?style=for-the-badge&labelColor=0d1117" alt="GPL-3.0 License" /></a>
      <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117" alt="Android 7.0+" />
      <a href="https://github.com/iwillsureaboutthis/sonara-android-build/actions/workflows/build-release-apk.yml"><img src="https://img.shields.io/badge/Build-GitHub%20Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white&labelColor=0d1117" alt="GitHub Actions" /></a>
    </p>
    <p>
      <img src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=0d1117" alt="Kotlin Multiplatform" />
      <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white&labelColor=0d1117" alt="Jetpack Compose" />
      <img src="https://img.shields.io/badge/JDK-25-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white&labelColor=0d1117" alt="JDK 25" />
    </p>
  </div>
</div>

<br>

> [!NOTE]
> **Sonara** is built with Kotlin Multiplatform, Jetpack Compose, and Material You—delivering high-quality audio streaming, offline playback, synced lyrics, and custom theming in a clean modern interface.

> [!WARNING]
> <details>
>   <summary>Disclaimer regarding YouTube Music Terms of Service</summary>
>   <p>Using third-party clients to access YouTube Music may violate YouTube's Terms of Service. You use Sonara at your own risk and are solely responsible for any consequences.</p>
> </details>

---

## ✨ Features

| Category | Highlights |
| :--- | :--- |
| 🎵 **Music Streaming** | Stream songs, albums, artists, playlists, and podcasts from YouTube Music |
| 📥 **Offline Playback** | Download tracks, albums, and playlists for offline listening |
| 📝 **Synced Lyrics** | Real-time time-synced lyrics with romanization & translation support |
| 🤝 **Listen Together** | Synchronized real-time listening rooms with friends |
| 🔊 **Audio Engine** | Built-in `libopus` native decoder, equalizer, skip silence, and playback speed controls |
| 🎨 **Material You & Icons** | Dynamic color theming, liquid background effects, and custom Sonara icon packs |
| 🚗 **Android Auto & Cast** | Full Android Auto car integration and local Cast / DLNA playback |
| 🔒 **Privacy-Focused** | No ads, no tracking, and local-first library & history management |

---

## 🛠️ Building from Source

### Prerequisites

- **JDK 25** (`>= 25.0.5.1`)
- **Android SDK** (`compileSdk 37.2`, `minSdk 24`)
- **Git**

### 1. Clone the repository & submodules

```bash
git clone https://github.com/iwillsureaboutthis/sonara-android-build.git
cd sonara-android-build

git clone --depth 1 https://github.com/xiph/opus.git opusDecoder/src/main/jni/libopus
git clone --depth 1 https://github.com/MetrolistGroup/metroproto.git metroproto
```

### 2. Build the Release APK

```bash
./gradlew :androidApp:assembleStandardRelease
```

The compiled APK will be output to:
```text
androidApp/build/outputs/apk/standard/release/androidApp-standard-release.apk
```

---

## ⚙️ Automated CI Builds

Every push to `main` (or manual dispatch) runs the [Build Release APK](.github/workflows/build-release-apk.yml) workflow on GitHub Actions:
1. Sets up **Eclipse Temurin JDK 25** and **Android SDK**
2. Clones native `libopus` and `metroproto` dependencies
3. Compiles `:androidApp:assembleStandardRelease`
4. Uploads `sonara-standard-release-apk` as a downloadable build artifact

---

## 📄 License

This project is licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) for full details.
