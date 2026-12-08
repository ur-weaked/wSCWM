# Screenshot CWM

**beta 3.4 • weaked**  
Screenshot Crop, Watermark.

[![License: MIT](https://img.shields.io/badge/License-MIT-348658.svg)](LICENSE)
[![Status](https://img.shields.io/badge/Status-Beta%20(WIP)-d97706.svg)](CHANGELOG.md)
[![Android](https://img.shields.io/badge/Android-8.0%2B-348658.svg)](app/build.gradle.kts)
[![Offline](https://img.shields.io/badge/Internet-Offline%20Only-348658.svg)](app/src/main/AndroidManifest.xml)
[![Releases](https://img.shields.io/github/v/release/ur-weaked/wSCWM?include_prereleases&color=348658)](https://github.com/ur-weaked/wSCWM/releases)

Automatically trim status bars and navigation bars from your screenshots, add an optional watermark, and copy the finished image to your clipboard—all 100% offline.

> **Beta / Work in Progress:** This app is still in beta. Core features work offline day-to-day, and updates are released when fixes or improvements are needed.

## Download
Get the latest signed app installer from [**GitHub Releases**](https://github.com/ur-weaked/wSCWM/releases). Download the `.apk` file and tap it on your Android phone to install. See [**What's New (CHANGELOG.md)**](CHANGELOG.md) for version history.

## What It Does
- **Cleans up fullscreen & long scrolling screenshots:** Removes the top, bottom, left, or right edges you choose. Long scrolling screenshots work smoothly too—just scroll as long as you need, and it processes right after you finish saving.
- **Instant back-to-back captures:** Each new screenshot is processed right away as soon as it finishes saving (if multiple finish in the same instant, only the newest one is processed).
- **Leaves smaller screenshots untouched:** If you take a partial/small screenshot (smaller than your screen size), cropping is skipped automatically while still adding your watermark and copying it.
- **Optional PNG watermark:** Place any transparent PNG logo in a corner, in the center, or at your own custom X/Y position.
- **Ready to paste + optional chime:** Copies the finished screenshot straight to your clipboard and can play a short chime when ready.
- **100% offline:** Zero internet access, zero ads, and zero tracking. Everything stays on your phone.

## How to Use
1. Open the app and grant **Storage** and **Notifications** permissions when asked.
2. Open **Screenshot Folder**, pick a fullscreen screenshot for the live preview, and allow access to your Screenshots folder.
3. Check **Device Screen Size** (auto-detected, or type your own). Screenshots smaller than this skip cropping; fullscreen and long screenshots get cropped.
4. Enter how many pixels to trim from each side for portrait and landscape screenshots, then tap **Save Trim**.
5. *(Optional)* Open **Watermark** to pick a PNG image and choose where to place it.
6. Tap **Start Background Monitor** at the bottom.

**Tip:** For best reliability in the background, set this app’s battery usage to **Unrestricted** in your phone's Android Settings.

## Permissions & Privacy
| Permission | Why it is needed |
| --- | --- |
| **Photos & Media (Storage)** | Notices when a new screenshot finishes saving so it can be processed |
| **Notifications** | Keeps the background monitor active and shows when it is running |
| **Screenshots Folder Access** | Saves the cropped/watermarked image back into the folder you choose |
| **Internet** | **Not used** — this app has no internet permission and never goes online |

<details>
<summary>For Developers &amp; F-Droid</summary>

- **Toolchain:** JDK 17, Gradle `8.10.2` ([gradle-wrapper.properties](gradle/wrapper/gradle-wrapper.properties)), Android Gradle Plugin `8.7.3`, Jetpack Compose (`compileSdk = 35`, `minSdk = 26`).
- **FOSS Clean:** Zero proprietary SDKs or Google Play Services dependencies; `dependenciesInfo` is disabled in [app/build.gradle.kts](app/build.gradle.kts) for F-Droid compatibility.
- **Store Metadata:** Fastlane listing files live under [fastlane/metadata/android/en-US](fastlane/metadata/android/en-US).

```bash
gradle assembleRelease
```

</details>

## License
MIT — see [LICENSE](LICENSE).
