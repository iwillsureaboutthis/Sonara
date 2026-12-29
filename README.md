<div align="center">
  <img src="assets/sonara-logo.svg" alt="Sonara Logo" width="140" height="140" />
  <h1>Sonara</h1>
  <p><strong>A Material YouTube Music client for Android — fast, ad-free, and built with Jetpack Compose.</strong></p>

  <p>
    <a href="https://github.com/iwillsureaboutthis/Sonara/releases/latest"><img src="https://img.shields.io/badge/Download-v1.0.0%20APK-7C4DFF?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117" alt="Download Latest APK" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-2F81F7?style=for-the-badge&labelColor=0d1117" alt="GPL-3.0 License" /></a>
    <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117" alt="Android 7.0+" />
    <a href="https://github.com/iwillsureaboutthis/Sonara/actions/workflows/build-release-apk.yml"><img src="https://img.shields.io/badge/CI-GitHub%20Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white&labelColor=0d1117" alt="GitHub Actions" /></a>
  </p>

  <p>
    <a href="#-features">Features</a> •
    <a href="#-download">Download</a> •
    <a href="#%EF%B8%8F-tech-stack">Tech Stack</a> •
    <a href="#%EF%B8%8F-building-from-source">Build</a> •
    <a href="#-license">License</a>
  </p>
</div>

---

> [!NOTE]
> **Sonara** combines **Material You** dynamic theming, high-efficiency native audio decoding, offline playback, and real-time synced lyrics in a lightweight, privacy-first Android app.

---

## ✨ Features

<table>
  <tr>
    <td width="50%">
      <h3>🎵 Seamless Streaming</h3>
      <p>Stream songs, albums, artists, playlists, and podcasts with uninterrupted background playback and queue management.</p>
    </td>
    <td width="50%">
      <h3>📥 Offline Downloads</h3>
      <p>Save tracks, albums, and entire playlists locally so your music stays available anywhere without an internet connection.</p>
    </td>
  </tr>
  <tr>
    <td width="50%">
      <h3>📝 Synced Lyrics</h3>
      <p>Follow along with real-time time-synced lyrics, plus built-in romanization and translation support.</p>
    </td>
    <td width="50%">
      <h3>🤝 Listen Together</h3>
      <p>Host or join synchronized real-time listening rooms and enjoy music together with friends.</p>
    </td>
  </tr>
  <tr>
    <td width="50%">
      <h3>🔊 Native Audio Engine</h3>
      <p>Powered by <code>libopus</code> native decoding, an integrated equalizer, skip silence, and fine-grained playback speed controls.</p>
    </td>
    <td width="50%">
      <h3>🎨 Material You & Themes</h3>
      <p>Dynamic wallpaper-matched colors, smooth liquid background visuals, and customizable Sonara app icon packs.</p>
    </td>
  </tr>
  <tr>
    <td width="50%">
      <h3>🚗 Android Auto & Cast</h3>
      <p>Full Android Auto integration for in-car playback along with local Cast and DLNA device support.</p>
    </td>
    <td width="50%">
      <h3>🔒 Privacy-First</h3>
      <p>Zero ads, zero telemetry tracking, and local-first library, playlists, and playback history.</p>
    </td>
  </tr>
</table>

---

## 📲 Download

Grab the latest signed release APK directly from the **Releases** page:

<div align="center">
  <a href="https://github.com/iwillsureaboutthis/Sonara/releases/latest">
    <img src="https://img.shields.io/badge/Get%20Sonara%20v1.0.0-Download%20APK-7C4DFF?style=for-the-badge&logo=googleplay&logoColor=white&labelColor=0d1117" alt="Download Sonara APK" />
  </a>
</div>

> [!WARNING]
> <details>
>   <summary>Disclaimer regarding YouTube Music Terms of Service</summary>
>   <p>Using third-party clients to access YouTube Music may violate YouTube's Terms of Service. You use Sonara at your own risk and are solely responsible for any consequences.</p>
> </details>

---

## 🛠️ Tech Stack

<p>
  <img src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=0d1117" alt="Kotlin Multiplatform" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white&labelColor=0d1117" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/JDK-25-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white&labelColor=0d1117" alt="JDK 25" />
  <img src="https://img.shields.io/badge/Gradle-9.9.4-02303A?style=for-the-badge&logo=gradle&logoColor=white&labelColor=0d1117" alt="Gradle" />
  <img src="https://img.shields.io/badge/Native-libopus%20%2F%20NDK-00599C?style=for-the-badge&logo=cplusplus&logoColor=white&labelColor=0d1117" alt="Native C++ NDK" />
</p>

---

## 🏗️ Building from Source

<details>
  <summary><strong>Click to expand build instructions & CI details</strong></summary>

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

The signed APK is generated at:
```text
androidApp/build/outputs/apk/standard/release/androidApp-standard-release.apk
```

### Automated CI Builds
Every push to `main` (or manual trigger) runs the [Build Release APK](.github/workflows/build-release-apk.yml) workflow on GitHub Actions:
1. Sets up **Eclipse Temurin JDK 25** and **Android SDK**
2. Prepares native audio & protobuf dependencies
3. Compiles `:androidApp:assembleStandardRelease`
4. Uploads `sonara-standard-release-apk` as a downloadable build artifact

</details>

---

## 📄 License

This project is licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) for full details.
