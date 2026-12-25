<img src="fastlane/metadata/android/en-US/images/icon.png" width="84" alt="Screenshot CWM app icon" />

# Screenshot CWM

**4.3.0 • weaked**  
Screenshot Crop, Watermark.

[![License: MIT](https://img.shields.io/badge/License-MIT-348658.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B-348658.svg)](app/build.gradle.kts)
[![Offline](https://img.shields.io/badge/Internet-Offline%20Only-348658.svg)](app/src/main/AndroidManifest.xml)
[![Releases](https://img.shields.io/github/v/release/ur-weaked/wSCWM?color=348658)](https://github.com/ur-weaked/wSCWM/releases)

Automatically trim status bars and navigation bars from your screenshots, add an optional image or text watermark (single or repeating) or timestamp, and copy the finished image straight to your clipboard—all 100% offline.

## Download
Get the latest signed app installer from [**GitHub Releases**](https://github.com/ur-weaked/wSCWM/releases), or install and track updates directly with **Obtainium**. See [**What's New (CHANGELOG.md)**](CHANGELOG.md) for version history.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522com.wscwm%2522%252C%2522url%2522%253A%2522https%253A%252F%252Fgithub.com%252Fur-weaked%252FwSCWM%2522%252C%2522author%2522%253A%2522ur-weaked%2522%252C%2522name%2522%253A%2522Screenshot%2520CWM%2522%257D">
  <img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54" />
</a>

## Screenshots

| Light Mode | *(No Live Preview)* | Dark Mode | *(With Live Preview)* |
| :---: | :---: | :---: | :---: |
| ![Light mode screenshot 1 without live preview](fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg) | ![Light mode screenshot 2 without live preview](fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg) | ![Dark mode screenshot 3 with live homescreen preview](fastlane/metadata/android/en-US/images/phoneScreenshots/3.jpg) | ![Dark mode screenshot 4 with live homescreen preview](fastlane/metadata/android/en-US/images/phoneScreenshots/4.jpg) |

## What It Does
- **Cleans up fullscreen & long scrolling screenshots:** Removes the top, bottom, left, or right edges you choose. Long scrolling screenshots work smoothly and process right after you finish saving.
- **Fast even with huge screenshot folders:** Looks up each new screenshot directly instead of scanning the entire folder, and ignores images saved in other folders right away.
- **Leaves smaller screenshots untouched:** Captures smaller than your screen skip cropping automatically while still adding your watermark or timestamp and copying to your clipboard.
- **Image & Text watermarks + Timestamp:** Switch easily between a PNG logo and a customizable text watermark (colors, shadow, outline, size, opacity, and single or repeating layouts). Turn on **Add Timestamp** to stamp the date and time on its own or directly beside your text watermark.
- **Quick Settings tile & blurred popup picker:** Add the **Screenshot CWM** tile to start or pause Auto-Edit with one tap. The tile shows **Paused** or your active state (**Crop only**, **Image**, **Image + TS**, **Text**, **Text + TS**, or **Timestamp**) with matching crop-bracket icons. Long-press the tile to open a sleek, blurred system-themed popup with a smooth sliding watermark selector and Timestamp switch.
- **Customizable notification controls:** The ongoing notification shows when Auto-Edit is ready, reveals your active watermark state when expanded, and lets you choose up to 3 quick buttons (**Pause / Start**, **Watermark**, **Timestamp**, and **Exit**). You can also pick whether the **Watermark** button cycles modes directly or opens the quick popup.
- **Ready to paste + confirmation sound:** Copies the finished screenshot straight to your clipboard and plays a short chime by default (respects Silent and Vibrate).
- **Themed app icon:** Supports Android monochrome themed launcher icons.
- **100% offline:** Zero internet access, zero ads, and zero tracking. Everything stays on your phone.

## How to Use
1. **Allow permissions**  
   Grant **Notifications** and **Storage** permissions so the app can run and watch for new screenshots.
2. **Select screenshot & folder**  
   Open **Screenshot Folder**, pick a fullscreen screenshot for the live preview, and connect your Screenshots folder.
3. **Set crop settings**  
   Open **Crop Trim**, choose how much to trim from each side for Portrait and Landscape screenshots, then tap **Save**.
4. **Add a watermark or timestamp**  
   Open **Watermark** to pick an **Image** or create a **Text** watermark, optionally turn on **Add Timestamp**, then tap **Save**.

Tap **Start Auto-Edit** at the bottom when you're ready.

> **Tip:** Set **App Battery Usage** to **Unrestricted** in Android Settings so Auto-Edit stays active in the background.

## Advanced Options
Open **Advanced Options** for extra customization:
- **Custom Watermark Margin:** Adjust how far corner watermarks sit from the cropped edge (set to zero for flush alignment).
- **Play a sound after image is copied:** On by default to play a short chime after copying; stays quiet when your phone is on Silent or Vibrate.
- **Notification & Quick Tile:** Choose whether tapping the notification opens the app or the quick watermark popup, pick up to 3 notification action pills (**Pause / Start**, **WM Toggle**, **WM Popup**, **Timestamp**, **Exit**), and add the Quick Settings tile with one tap on Android 13+.
- **Set Custom Screen Size:** Your phone's resolution is detected automatically so smaller captures skip cropping while fullscreen and long screenshots get trimmed. Expand this only if you want to set a custom size.

## Permissions & Privacy
| Permission | Why it is needed |
| --- | --- |
| **Photos & Media (Storage)** | Notices when a new screenshot finishes saving so it can be processed |
| **Notifications** | Keeps Auto-Edit active and gives you quick notification controls |
| **Screenshots Folder Access** | Saves the cropped and watermarked image back into the folder you choose |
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
