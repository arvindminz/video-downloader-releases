<div align="center">

# 📱 Video Downloader
### Native Android Media Downloader, Chrome-Class In-App Browser & ExoPlayer Suite

[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/arvindminz/video-downloader-releases/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Engine](https://img.shields.io/badge/Engine-yt--dlp%20%2B%20FFmpeg-FF0000?style=for-the-badge&logo=ffmpeg&logoColor=white)](https://github.com/yt-dlp/yt-dlp)
[![Latest Release](https://img.shields.io/github/v/release/arvindminz/video-downloader-releases?style=for-the-badge&label=Latest%20APK&color=10B981)](https://github.com/arvindminz/video-downloader-releases/releases)
[![License](https://img.shields.io/badge/License-MIT-0F172A?style=for-the-badge)](LICENSE)

<br />

**A fast, modern, native Android application built with Jetpack Compose Material 3 for multi-quality video & audio downloading (up to 4K UHD), real-time playlist extraction, Chrome-style in-app browsing, and gesture-driven Media3 ExoPlayer playback.**

<p>
  <a href="#-download-latest-version"><strong>⬇ Download Latest APK</strong></a> •
  <a href="#-previous-versions--release-archive"><strong>📦 Previous Versions</strong></a> •
  <a href="#-key-features"><strong>✨ Features</strong></a> •
  <a href="#-installation-guide"><strong>📲 Install Guide</strong></a> •
  <a href="#%EF%B8%8F-architecture--tech-stack"><strong>🛠️ Architecture</strong></a> •
  <a href="#%EF%B8%8F-build-from-source"><strong>🏗️ Build from Source</strong></a> •
  <a href="#-faq--troubleshooting"><strong>❓ FAQ</strong></a>
</p>

</div>

---

## 📥 Download Latest Version

> **Recommended for all users.** Always includes the newest extractor fixes, UI refinements, performance improvements, and security updates.

### 🚀 Latest Stable Release — `v1.1.3`

| Detail | Specification |
| :--- | :--- |
| **Version** | `v1.1.3` *(Latest Stable)* |
| **Release Date** | `2026-11-30` |
| **Minimum Android** | Android 8.0 (Oreo / API 26) or higher |
| **Architecture** | Universal APK (`arm64-v8a` / `armeabi-v7a`) |
| **Primary Download** | [![Download v1.1.3 APK](https://img.shields.io/badge/Download_APK-v1.1.3_(Latest)-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.1.3.apk) |
| **Direct Mirror / Releases** | [Latest `app-release.apk`](https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/app-release.apk) • [View Release Tag](https://github.com/arvindminz/video-downloader-releases/releases/tag/Downloader) • [All GitHub Releases](https://github.com/arvindminz/video-downloader-releases/releases) |

#### ✨ Highlights in `v1.1.3`
- **Chrome-Class Built-In Browser**: Multi-tab & Incognito manager, Bookmarks, searchable History, Find in Page, Cookies & Privacy settings, full-width YouTube playback, movable Download button, smart video-presence guard, and instant **Minimize-to-Floating-Pill** resume after clicking Download.
- **Upgraded ExoPlayer & Popup PiP**: Compact Now Playing card with icon controls, **All / Videos / Audio** filter (automatically hiding `.apk` files), 70% screen height for portrait videos with scroll-to-shrink/expand, swipe gestures (fullscreen & YouTube-style Picture-in-Picture popup over other apps), and center-locked fullscreen zoom.
- **Smart Downloaded Files Manager**: Sticky top Multi-Select bar (`Select all`, `Delete`, and `⋮` bulk menu for Share, Convert to MP3, and Play) that stays visible while scrolling, plus automatic local video-frame thumbnails for Instagram & Facebook downloads.
- **8-Color Dynamic Theme Engine**: Instant live app-wide accent color switching + System / Light / Dark modes from Settings.
- **High-Density Download Options**: Redesigned compact format sheet displaying 5–7+ resolutions at once with inline subtitles (`CC`) toggle.

---

## 📦 Previous Versions & Release Archive

Need an older release for compatibility or testing? Choose any previous build below or browse the complete [GitHub Releases Archive](https://github.com/arvindminz/video-downloader-releases/releases).

| Version | Status | Release Date | Key Changes & Notes | Download Options |
| :--- | :--- | :--- | :--- | :--- |
| 🚀 **`v1.1.3`** | **Latest** | `2026-11-30` | Chrome-class browser with minimize pill, PiP popup player, portrait 70% scroll player, sticky multi-select + 3-dot bulk menu, IG/FB frame thumbnails, 8-color themes. | [⬇ Download `v1.1.3`](https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.1.3.apk) \| [Release Page](https://github.com/arvindminz/video-downloader-releases/releases/tag/Downloader) |
| 📦 **`v1.1.2`** | Previous | `2026-11-26` | Compact 5+ download options layout, YouTube SPA live video link extraction fix, 1x–5x parallel download slots, Move-to-Top queue priority. | [⬇ Download `v1.1.2`](https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.1.2.apk) \| [Release Page](https://github.com/arvindminz/video-downloader-releases/releases/tag/Downloader) |
| 📦 **`v1.1.1`** | Previous | `2026-11-22` | Material 3 bottom navigation redesign, dynamic theme foundation, clipboard smart URL banner, improved FFmpeg audio conversion reliability. | [⬇ Download `v1.1.1`](https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.1.1.apk) \| [Release Page](https://github.com/arvindminz/video-downloader-releases/releases/tag/Downloader) |
| 📦 **`v1.1.0`** | Previous | `2026-11-19` | Added 4K UHD playlist support, real-time line-by-line playlist streaming, fast right-edge draggable scrollbar, and in-app OTA update installer. | [⬇ Download `v1.1.0`](https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.1.0.apk) \| [Legacy APK](https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/app-release.apk) |
| 🗄️ **`v1.0.0`** | Initial | `2026-11-18` | Initial stable release featuring `yt-dlp` extraction, FFmpeg video+audio merging, ExoPlayer playback, and Cloudflare telemetry backend. | [⬇ Download `v1.0.0`](https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.0.0.apk) \| [All Releases](https://github.com/arvindminz/video-downloader-releases/releases) |

<details>
<summary><strong>📋 View Detailed Version Changelogs & Rollback Notes</strong></summary>

<br />

- **`v1.1.3` (2026-11-30)**
  - Added full Chrome-like in-app browser controls: Tabs, Incognito mode, Bookmarks, History, Downloads shortcut, Find in Page, Cookies/JS/Popup/Text-Zoom settings.
  - Added movable floating Download button in browser + automatic video detection check before navigating to download options.
  - Added Browser Minimize button & auto-minimize on download with a draggable floating Resume pill.
  - Fixed small YouTube mobile viewport rendering inside WebView and added HTML5 fullscreen video support.
  - Added Media3 ExoPlayer playlist media filters (`All`, `Videos`, `Audio`), excluded `.apk` items, compacted Now Playing controls, added 70% portrait scroll-shrink/expand, vertical swipe fullscreen & Android PiP popup mode, and center-locked fullscreen zoom.
  - Added local video-frame thumbnail extraction fallback for Instagram & Facebook videos.
  - Pinned the Multi-Select toolbar (`Select all`, `Delete`, `⋮` bulk actions) above the list in `My Files`.
- **`v1.1.2` (2026-11-26)**
  - Redesigned Download Options density so 5–7+ formats fit without scrolling.
  - Fixed YouTube SPA URL resolution when tapping Download inside the built-in browser.
  - Added 1x–5x concurrent download slot selector and Move-to-Top prioritization in Queue.
- **`v1.1.1` (2026-11-22)**
  - Introduced Material 3 redesigned bottom navigation bar and 8-color accent theme architecture.
  - Added Smart Clipboard link detection in Search overlay.
- **`v1.1.0` (2026-11-19)**
  - Added 4K UHD & playlist streaming extraction, draggable right-edge scrollbar, and OTA update installer.
- **`v1.0.0` (2026-11-18)**
  - Initial public Android build with `yt-dlp`, FFmpeg muxing, ExoPlayer, and Cloudflare Workers backend.

> **⚠️ Downgrading to a Previous Version:** Android prevents installing an older APK directly over a newer version code. To switch to a previous version, uninstall the currently installed app first (your downloaded videos and audio in `Downloads/VideoDownloader` remain safe on device storage), then install the older APK.

</details>

---

## 📲 Installation Guide

1. **Download the APK**: Tap the **Latest APK (`v1.1.3`)** button above (or pick a build from [Previous Versions](#-previous-versions--release-archive)).
2. **Allow Unknown Apps**: When prompted by Android, tap **Settings** → enable **Allow from this source** for your browser or file manager.
3. **Install & Launch**: Tap **Install** and open **Video Downloader**.
4. **Grant Recommended Permissions**: Allow **Notifications** (so background download progress stays visible) and **Media Access** (so your saved videos/audio sync cleanly in `My Files`).

> **In-App Updates:** Once installed, the app automatically checks for newer releases on launch and from **Me → Check for Updates**, downloading and launching the Android installer directly from inside the app.

---

## ✨ Key Features

### 1. 🎥 High-Speed Multi-Quality Video & Audio Extraction
- **Full Resolution Spectrum**: Extract DASH & HLS streams across **2160p (4K UHD)**, **1440p (2K)**, **1080p Full HD**, **720p HD**, **480p**, **360p**, **240p**, and **144p**.
- **Dedicated Audio Extraction**: Save standalone **MP3** or **M4A** audio tracks or convert already-downloaded videos to MP3 in one tap.
- **FFmpeg Stream Merging**: Automatically muxes high-bitrate VP9/AV1 video streams with AAC audio (`bestaudio[ext=m4a]`) into universally playable `.mp4` files.
- **Compact High-Density Picker**: View **5+ download options immediately** with a slim Quick Download recommended bar and an inline **Include Captions / Subtitles (`.srt` / `.vtt`)** toggle.
- **Instant Share-Sheet Popup**: Share any link from YouTube, Instagram, Facebook, TikTok, or X directly to **Video Downloader** to open a lightweight bottom-sheet quality selector without leaving your current app.

### 2. ⚡ Real-Time Streaming Playlist Downloader
- **Live Line-by-Line Extraction**: Playlist items appear on screen progressively as they are discovered—no waiting for 100+ video playlists to finish loading.
- **Selective Batch Enqueue**: Pick individual entries or use **Select All** to queue entire playlists into parallel background downloads with optional subtitles.

### 3. 🌐 Chrome-Class Built-In Browser
- **Multi-Tab & Incognito Browsing**: Open unlimited tabs, launch private Incognito tabs (which do not save history), and switch cleanly from the `[N]` tab switcher sheet.
- **Full Browser Toolkit**: Persistent **Bookmarks**, searchable **Browsing History**, **Downloads** quick jump, **Find in Page** with next/previous match cycling, **Desktop / Mobile** toggle, and **Cookies & Privacy Settings** (toggle cookies, 3rd-party cookies, JavaScript, popup blocker, text zoom `85%–130%`, and 1-tap clear cookies/cache).
- **Full-Width Video Playback & HTML5 Fullscreen**: Properly renders mobile YouTube and social players at full width with native fullscreen rotation support.
- **Smart Video-Presence Guard**: Verifies a playable video exists on the page before launching the downloader—preventing empty homepage URLs from being sent to the search bar.
- **Movable Download Pill & Instant Minimize**: Drag the floating Download button anywhere on screen. Tapping **Download** automatically minimizes the browser into a draggable floating **Resume pill** (keeping all tabs & scroll positions alive) so you can return to browsing immediately after starting your download.

### 4. 🎬 Gesture-Driven ExoPlayer Video & Audio Player
- **Media Type Filters (Zero APKs)**: Filter your player playlist by **All**, **Videos**, or **Audio**—with `.apk` installer files strictly excluded from playback lists.
- **Compact Now Playing Controls**: Streamlined transport bar with crisp icon buttons (`Prev`, `Next`), `Audio mode`, `Share`, and `Save`.
- **Adaptive Portrait Video Sizing**: Vertical videos (Reels / Shorts) expand to ~70% of screen height for immersive viewing, smoothly shrinking to 16:9 when scrolling down through the playlist and expanding back when scrolling up.
- **Intuitive Swipe Gestures & PiP Popup**:
  - **Swipe Up** → Enter Fullscreen Landscape.
  - **Swipe Down (Fullscreen)** → Return to Portrait.
  - **Swipe Down (Portrait)** → Launch **YouTube-Style Picture-in-Picture Popup** over other apps.
- **Center-Locked Fullscreen Zoom**: Pinch-to-zoom remains anchored to the center of the display without drifting off-screen.
- **Queue Management**: Drag-and-drop playlist reordering, speed selector, resolution switching, and background headphone audio mode.

### 5. 📂 Dual Queue & Completed Downloads Manager (`My Files`)
- **Queue Tab**:
  - Configurable **1x–5x Parallel Download Slots**.
  - Multi-threaded **Chunked Progress Bar** visualizing live parallel segments (4, 8, or 16 chunks) with real-time download speed and Pause / Resume / Move-to-Top controls.
- **Downloads Tab**:
  - **Sticky Multi-Select Action Bar**: Pinned permanently above the list while scrolling, offering **Select All**, **Delete**, and a **3-Dot (`⋮`) Bulk Menu** (**Share files**, **Convert to MP3**, **Play in Player**).
  - **Smart Local Frame Thumbnails**: Automatically extracts real local frames from downloaded Instagram and Facebook videos whenever remote CDN thumbnail URLs expire.
  - **Fast Right-Edge Draggable Scrollbar** & smooth horizontal swipe between Queue and Downloads.

### 6. 🎨 Dynamic 8-Color Theme Engine
- Choose **System**, **Light**, or **Dark** appearance combined with **8 curated accent palettes** (`Emerald`, `Cobalt`, `Violet`, `Rose`, `Amber`, `Teal`, `Crimson`, `Slate`) in **Me → Settings**, instantly re-skinning every screen, navigation bar, badge, and player control.

### 7. ☁️ Cloud OTA Updates, Broadcasts & Live Telemetry
- **Cloudflare Workers + D1 Backend**: Deployed at `https://video-downloader-telemetry.arvindminz158.workers.dev`.
- **Web Admin Portal (`/admin`)**: Publish new APK versions, send foreground/background announcements, and reply directly to user feedback from any device.
- **Live Analytics Dashboard (`/stats`)**: Tracks unique installs, top Android models, and regional distribution.

---

## 🛠️ Architecture & Tech Stack

### Core Stack

| Layer | Technology | Purpose |
| :--- | :--- | :--- |
| **Language** | Kotlin (Coroutines + StateFlow) | Asynchronous UI state, IO, and lifecycle-safe flows |
| **UI System** | Jetpack Compose + Material 3 | 100% declarative UI with dynamic 8-color theming |
| **Extraction Engine** | `youtubedl-android` (`0.19.0`) + `yt-dlp` | Multi-platform video, audio, subtitle & playlist parsing |
| **Media Muxing** | Bundled native `FFmpeg` | DASH/HLS merging & MP3 audio transcoding |
| **Playback** | AndroidX Media3 ExoPlayer (`1.3.1`) | Hardware-accelerated local & streaming video/audio player + PiP |
| **Background Jobs** | WorkManager + Foreground Services | Resilient parallel downloads & periodic update/broadcast checks |
| **Image & Thumbnails** | Coil (`2.7.0`) + `MediaMetadataRetriever` | Fast async caching with local video-frame fallback |
| **Cloud Backend** | Cloudflare Workers + D1 SQLite | OTA release feeds, telemetry stats, broadcasts & feedback replies |

### Project Module Map

```text
app/src/main/java/com/example/videodownloader/
├── MainActivity.kt              # Root Compose host, PiP lifecycle, persistent minimized browser pill
├── HomeScreen.kt                # Search bar, quick platform shortcuts, trending feed & format display
├── SharePopupActivity.kt        # Compact high-density Share-sheet & Download Options picker (5+ rows)
├── BrowserScreen.kt             # Chrome-class multi-tab WebView, Bookmarks, History, Cookies & video guard
├── VideoPlayerScreen.kt         # Media3 ExoPlayer, PiP popup, portrait 70% scroll resize & gesture controls
├── MyFilesScreen.kt             # Unified Queue/Downloads host with pinned sticky Multi-Select toolbar
├── QueueScreen.kt               # Parallel download slots, chunked progress cards & LocalThumbnailHelper
├── DownloadsScreen.kt           # Completed file cards, bulk sharing, MP3 conversion & file opening
├── SearchOverlayScreen.kt       # Clipboard link detector, quick-open sites & search history
├── MeScreen.kt                  # Profile hub, storage stats, quick settings & update trigger
├── AboutDialogs.kt              # Appearance & 8-Color Theme Picker, Feedback, Privacy & About pages
├── SettingsRepository.kt        # Reactive StateFlows for ThemeMode, AppAccentTheme & player preferences
├── DownloadRepository.kt        # Thread-safe download state, storage sync & parallel queue scheduling
├── DownloadWorker.kt            # WorkManager foreground worker executing yt-dlp & FFmpeg jobs
└── AppUpdateInstaller.kt        # Semantic version comparison & FileProvider APK installer
```

---

## 🏗️ Build from Source

### Prerequisites
- **Android Studio**: Ladybug / 2026.1.1 or newer
- **JDK**: Java 17 or higher
- **Android SDK**: Compile / Target SDK 35 (`minSdk 26`)

### Steps

1. **Clone the Repository**
   ```bash
   git clone https://github.com/arvindminz/video-downloader-releases.git
   cd video-downloader-releases
   ```

2. **Verify Picture-in-Picture Manifest Configuration**
   Ensure your `<activity android:name=".MainActivity">` block in `app/src/main/AndroidManifest.xml` declares:
   ```xml
   <activity
       android:name=".MainActivity"
       android:supportsPictureInPicture="true"
       android:configChanges="screenSize|smallestScreenSize|screenLayout|orientation" />
   ```

3. **Build Debug or Release APK**
   ```bash
   # Debug build
   ./gradlew assembleDebug

   # Release build
   ./gradlew assembleRelease
   ```

4. **Run Unit Tests**
   ```bash
   ./gradlew testDebugUnitTest
   ```

---

## 🔐 Permissions Explained

| Permission | Why It's Needed |
| :--- | :--- |
| `INTERNET` & `ACCESS_NETWORK_STATE` | Fetch media streams, browse sites, and check for app updates. |
| `POST_NOTIFICATIONS` *(Android 13+)* | Show live download progress, completion alerts, and foreground service status. |
| `READ_MEDIA_VIDEO` / `READ_MEDIA_AUDIO` | Sync and display your downloaded media files inside `My Files` and the built-in player. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | Keep active downloads and FFmpeg merges running reliably while the app is in the background. |
| `REQUEST_INSTALL_PACKAGES` | Allow installing downloaded official APK updates directly from inside the app. |

---

## ❓ FAQ & Troubleshooting

<details>
<summary><strong>Android says "App not installed" when installing a previous version.</strong></summary>

Android blocks downgrading an APK over a higher version number. Uninstall the newer version first, then install the desired older APK. Files already saved inside `Downloads/VideoDownloader` will not be deleted.
</details>

<details>
<summary><strong>How do I use the YouTube-style Popup (Picture-in-Picture) player?</strong></summary>

While playing a video in portrait mode inside the built-in player, either **swipe downward** on the video surface or tap the **PiP Popup** icon in the top player overlay. Make sure Picture-in-Picture is enabled for the app in Android Settings → Apps → Video Downloader → Picture-in-picture.
</details>

<details>
<summary><strong>Why did tapping Download in the browser say no video was found?</strong></summary>

The browser automatically inspects the active page to confirm a playable video (YouTube watch/Shorts, Instagram Reels/Posts, Facebook video, TikTok, or HTML5 `<video>`) is present before redirecting you—preventing broken homepage URLs from being sent to the downloader. Open or start playing the video first, then tap Download.
</details>

<details>
<summary><strong>Where are downloaded videos and audio saved?</strong></summary>

All completed downloads are stored in your device's public storage under `Downloads/VideoDownloader` and indexed into the Android MediaStore so they appear in both **My Files** and your device gallery.
</details>

---

## 🤝 Contributing & Legal Notice

- **Issues & Feature Requests**: Open an issue on [GitHub Issues](https://github.com/arvindminz/video-downloader-releases/issues) or submit feedback directly inside the app via **Me → Send Feedback**.
- **Disclaimer**: This application is intended strictly for personal, non-commercial use with content you own or have permission to download. Users are solely responsible for complying with the Terms of Service of third-party platforms and applicable copyright laws.

## 📜 License & Acknowledgments

- **License**: Distributed under the **MIT License**.
- **Core Engines**: Powered by [yt-dlp](https://github.com/yt-dlp/yt-dlp), [youtubedl-android](https://github.com/deniscerri/youtubedl-android), [FFmpeg](https://ffmpeg.org/), and [AndroidX Media3](https://developer.android.com/media/media3).
- **Icons**: Material Symbols & custom Compose Canvas vector glyphs.
