<div style="display: flex; gap: 1rem;">
  <img src="assets/sonara-logo.svg" alt="Sonara app icon" width="200" height="200" />
  <div>
      <h1>Sonara</h1>
      <h3>A Material Design YouTube Music client for Android</h3>
      <div style="display: flex; gap: 1rem;">
        <a href="https://github.com/iwillsureaboutthis/Sonara/releases"><img src="https://img.shields.io/github/v/release/iwillsureaboutthis/Sonara?style=for-the-badge&labelColor=0d1117" alt="Latest release" /></a>
        <a href="https://github.com/iwillsureaboutthis/Sonara/blob/main/LICENSE"><img src="https://img.shields.io/github/license/iwillsureaboutthis/Sonara?style=for-the-badge&labelColor=0d1117" alt="License" /></a>
        <a href="https://github.com/iwillsureaboutthis/Sonara/releases"><img src="https://img.shields.io/github/downloads/iwillsureaboutthis/Sonara/total?style=for-the-badge&labelColor=0d1117" alt="Downloads" /></a>
      </div>
  </div>
</div>

<br>

<div style="display: flex; gap: 0.5rem; align-items: center;">
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117" alt="Android 7.0+" height="32" />
  <img src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=0d1117" alt="Kotlin Multiplatform" height="32" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white&labelColor=0d1117" alt="Jetpack Compose" height="32" />
  <a href="https://github.com/iwillsureaboutthis/Sonara/actions/workflows/build-release-apk.yml"><img src="https://img.shields.io/badge/Build-GitHub%20Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white&labelColor=0d1117" alt="CI powered by GitHub Actions" height="32" /></a>
</div>

<br>

> [!WARNING]
> <details>
>   <summary>The use of Sonara to access YouTube Music may violate YouTube's Terms of Service.</summary>
>   <p>You use Sonara at your own risk. You are solely responsible for any consequences. Sonara's contributors are not liable for damages, claims or actions against your account. There is no guarantee regarding your account's safety.</p>
> </details>
>
> YouTube Music is region-restricted. If the service is unavailable in your region, you may need a VPN or proxy in a supported region to use the app.

---

## ✨ Features

- **Play & Stream:** Play any song or video from YouTube Music with background playback and full queue support.
- **Offline Caching & Downloads:** Download songs, albums, and playlists for offline listening.
- **Synced Lyrics:** Real-time time-synced lyrics with romanization and translation support.
- **Listen Together:** Synchronized real-time listening sessions with friends.
- **Material You Design:** Dynamic theming, custom Sonara app icons, and smooth animations.
- **Audio & Playback:** Native `libopus` decoding, equalizer, skip silence, and playback speed/pitch controls.
- **Android Auto & Cast:** Full Android Auto support and local Cast / DLNA playback.
- **Ad-Free & Privacy-Focused:** No ads, no tracking, and local-first library management.

---

## 📲 Download

<a href="https://github.com/iwillsureaboutthis/Sonara/releases/latest">
  <img src="https://img.shields.io/badge/Download%20Latest%20APK-v1.0.0-7C4DFF?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117" alt="Download Latest APK" />
</a>

---

## 🛠️ Building from Source

<details>
  <summary><strong>Build instructions & CI</strong></summary>

### Prerequisites
- **JDK 25** (`>= 25.0.5.1`)
- **Android SDK** (`compileSdk 37.2`, `minSdk 24`)

### Build Release APK
```bash
git clone https://github.com/iwillsureaboutthis/Sonara.git
cd Sonara
./gradlew :androidApp:assembleStandardRelease
```

Output path:
```text
androidApp/build/outputs/apk/standard/release/androidApp-standard-release.apk
```

</details>

---

## 📄 License

Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) for details.
