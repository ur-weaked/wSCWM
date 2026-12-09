<center><img src="fastlane/metadata/android/en-US/images/icon.png" width="84" alt="Screenshot CWM app icon" /></center>

# Screenshot CWM

**4.0.1 • weaked**  
Screenshot Crop, Watermark.

[![License: MIT](https://img.shields.io/badge/License-MIT-348658.svg)](LICENSE)
[![Status](https://img.shields.io/badge/Status-Beta%20(WIP)-d97706.svg)](CHANGELOG.md)
[![Android](https://img.shields.io/badge/Android-8.0%2B-348658.svg)](app/build.gradle.kts)
[![Offline](https://img.shields.io/badge/Internet-Offline%20Only-348658.svg)](app/src/main/AndroidManifest.xml)
[![Releases](https://img.shields.io/github/v/release/ur-weaked/wSCWM?include_prereleases&color=348658)](https://github.com/ur-weaked/wSCWM/releases)

Automatically trim status bars and navigation bars from your screenshots, add an optional watermark, and copy the finished image to your clipboard—all 100% offline.

> **Beta / Work in Progress:** This app is still in beta. Core features work offline day-to-day, and updates are released when fixes or improvements are needed.

## Download
Get the latest signed app installer from [**GitHub Releases**](https://github.com/ur-weaked/wSCWM/releases), or install and track updates directly with **Obtainium**. See [**What's New (CHANGELOG.md)**](CHANGELOG.md) for version history.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522com.wscwm%2522%252C%2522url%2522%253A%2522https%253A%252F%252Fgithub.com%252Fur-weaked%252FwSCWM%2522%252C%2522author%2522%253A%2522ur-weaked%2522%252C%2522name%2522%253A%2522Screenshot%2520CWM%2522%257D">
  <img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54" />
</a>

## Screenshots

### Light Mode *(No Live Preview Set)*
<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg" width="250" alt="Light mode screenshot 1 without live preview" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg" width="250" alt="Light mode screenshot 2 without live preview" />
</p>

### Dark Mode *(With Homescreen Live Preview)*
<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.jpg" width="250" alt="Dark mode screenshot 3 with live homescreen preview" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.jpg" width="250" alt="Dark mode screenshot 4 with live homescreen preview" />
</p>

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
