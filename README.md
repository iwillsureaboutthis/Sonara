<div align="center">
  <img src="assets/sonara-banner.svg" alt="Sonara Banner" width="100%" />

  <br><br>

  <p>
    <a href="https://github.com/iwillsureaboutthis/Sonara/releases/latest"><img src="https://img.shields.io/badge/Release-v1.0.0-7C4DFF?style=for-the-badge&logo=github&logoColor=white&labelColor=0d1117" alt="Release v1.0.0" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-2F81F7?style=for-the-badge&labelColor=0d1117" alt="GPL-3.0 License" /></a>
    <a href="https://github.com/iwillsureaboutthis/Sonara/releases/latest"><img src="https://img.shields.io/badge/APK-19.1%20MB-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117" alt="APK Size" /></a>
    <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117" alt="Android 7.0+" />
    <a href="https://github.com/iwillsureaboutthis/Sonara/actions/workflows/build-release-apk.yml"><img src="https://img.shields.io/badge/CI-GitHub%20Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white&labelColor=0d1117" alt="GitHub Actions" /></a>
  </p>

  <p>
    <a href="#-features">✨ Features</a> &nbsp;•&nbsp;
    <a href="#-download">📲 Download</a> &nbsp;•&nbsp;
    <a href="#%EF%B8%8F-tech-stack">🛠️ Tech Stack</a> &nbsp;•&nbsp;
    <a href="#%EF%B8%8F-building-from-source">🏗️ Build</a> &nbsp;•&nbsp;
    <a href="#-license">📄 License</a>
  </p>
</div>

<img src="assets/sonara-divider.svg" alt="" width="100%" />

> [!NOTE]
> **Sonara** brings together **Material You** dynamic theming, native `libopus` audio decoding, offline playback, and real-time synced lyrics in a fast, ad-free Android music player.

> [!WARNING]
> <details>
>   <summary>The use of Sonara to access YouTube Music may violate YouTube's Terms of Service.</summary>
>   <p>You use Sonara at your own risk. You are solely responsible for any consequences. Sonara's contributors are not liable for damages, claims, or actions against your account.</p>
> </details>

<img src="assets/sonara-divider.svg" alt="" width="100%" />

## ✨ Features

- 🎵 **Seamless Streaming** — Stream songs, albums, artists, playlists, and podcasts with uninterrupted background playback and full queue control.
- 📥 **Offline Downloads** — Save tracks, albums, and playlists locally for offline listening anytime, anywhere.
- 📝 **Synced Lyrics** — Follow along with real-time time-synced lyrics, complete with romanization and translation support.
- 🤝 **Listen Together** — Create or join synchronized real-time listening rooms and enjoy music together with friends.
- 🔊 **Native Audio Engine** — Built-in `libopus` native decoder, integrated equalizer, skip silence, and playback speed/pitch controls.
- 🎨 **Material You & Icons** — Wallpaper-matched dynamic colors, smooth liquid background visuals, and custom Sonara app icon packs.
- 🚗 **Android Auto & Cast** — Full Android Auto support for in-car playback alongside local Cast and DLNA streaming.
- 🔒 **Ad-Free & Private** — Zero ads, zero tracking, and local-first library, playlists, and playback history management.

<img src="assets/sonara-divider.svg" alt="" width="100%" />

## 📲 Download

<div align="center">
  <p>Grab the latest signed Release APK directly from the Releases page:</p>
  <a href="https://github.com/iwillsureaboutthis/Sonara/releases/latest">
    <img src="https://img.shields.io/badge/Download%20Sonara-v1.0.0%20APK-7C4DFF?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117" alt="Download Sonara v1.0.0 APK" />
  </a>
</div>

<img src="assets/sonara-divider.svg" alt="" width="100%" />

## 🛠️ Tech Stack

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=0d1117" alt="Kotlin Multiplatform" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white&labelColor=0d1117" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/JDK-25-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white&labelColor=0d1117" alt="JDK 25" />
  <img src="https://img.shields.io/badge/Gradle-9.9.4-02303A?style=for-the-badge&logo=gradle&logoColor=white&labelColor=0d1117" alt="Gradle 9.9.4" />
  <img src="https://img.shields.io/badge/Native-libopus%20%2F%20NDK-00599C?style=for-the-badge&logo=cplusplus&logoColor=white&labelColor=0d1117" alt="libopus NDK" />
</p>

<img src="assets/sonara-divider.svg" alt="" width="100%" />

## 🏗️ Building from Source

<details>
  <summary><strong>Click to expand build instructions & CI workflow</strong></summary>

### Prerequisites
- **JDK 25** (`>= 25.0.5.1`)
- **Android SDK** (`compileSdk 37.2`, `minSdk 24`)
- **Git**

### Clone & Build
```bash
git clone https://github.com/iwillsureaboutthis/Sonara.git
cd Sonara
./gradlew :androidApp:assembleStandardRelease
```

Output path:
```text
androidApp/build/outputs/apk/standard/release/androidApp-standard-release.apk
```

### Automated CI
Every push to `main` (or manual dispatch) runs [Build Release APK](.github/workflows/build-release-apk.yml) on GitHub Actions to compile `:androidApp:assembleStandardRelease` and upload the signed APK artifact.

</details>

<img src="assets/sonara-divider.svg" alt="" width="100%" />

## 📄 License

This project is licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) for full details.
