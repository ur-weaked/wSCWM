<img src="fastlane/metadata/android/en-US/images/icon.png" width="84" alt="Screenshot CWM app icon" />

# Screenshot CWM

**4.4.0 • weaked**  
Screenshot Crop, Watermark.

[![License: MIT](https://img.shields.io/badge/License-MIT-348658.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B-348658.svg)](app/build.gradle.kts)
[![Offline](https://img.shields.io/badge/Internet-Offline%20Only-348658.svg)](app/src/main/AndroidManifest.xml)
[![Releases](https://img.shields.io/github/v/release/ur-weaked/wSCWM?color=348658)](https://github.com/ur-weaked/wSCWM/releases)

Open-source, 100% offline, and no unnecessary permissions. Everything stays on your phone. Automatically crops, adds a watermark or timestamp, and copies your screenshots to the clipboard.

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
- **Automatic detection and cropping:** Automatically detects new screenshots and trims status bars and navigation bars from fullscreen and long scrolling screenshots, adapting to portrait and landscape.
- **Image, text, and timestamp:** Add a PNG logo, custom text, or a timestamp to your screenshots. Image and text watermarks each keep their own placement for easy switching.
- **Ready to paste:** Copies finished screenshots straight to your clipboard.
- **Fast and out of your way:** Processes new screenshots quietly right away, even if you have thousands of photos saved.
- **Leaves the rest alone:** Smaller screenshots skip cropping, and captures with no active edits are copied untouched.
- **Quick Settings tile and popup:** Start, pause, or switch watermarks from the Quick Settings tile or a compact popup without opening the app.
- **Notification controls:** See when Auto-Edit is active and use customizable quick buttons right from the notification shade.
- **100% offline and private:** Open-source with no internet permission, no ads, no tracking, and no unnecessary permissions. Everything stays on your phone.

## How to Use
1. **Allow permissions**  
   Grant **Notifications** and **Storage** permissions so the app can detect new screenshots and save your edits.
2. **Select screenshot & folder**  
   Open **Screenshot Folder**, pick a fullscreen screenshot for the live preview, and connect your Screenshots folder.
3. **Set crop settings**  
   Open **Crop Trim**, enter how much to trim from each side for Portrait and Landscape, then tap **Save**.
4. **Add a watermark or timestamp**  
   Open **Watermark** to pick an **Image**, create a **Text** watermark, or turn on **Timestamp**, then tap **Save**. (Optional)

Tap **Start Auto-Edit** at the bottom when you're ready.

> **Tip:** Set **App Battery Usage** to **Unrestricted** in Android Settings so Auto-Edit stays active in the background.

## Advanced Options
Open **Advanced Options** for extra customization:
- **Custom Watermark Margin:** Adjust how far corner watermarks sit from the cropped edge (set to zero for flush alignment).
- **Play a sound after image is copied:** On by default to play a short chime after copying; stays quiet on Silent or Vibrate.
- **Notification & Quick Tile:** Choose what tapping the notification opens, pick up to 3 notification buttons, and add the Quick Settings tile on Android 13+.
- **Set Custom Screen Size:** Your phone's resolution is detected automatically. Expand this only if you want to set a custom size.

## Permissions & Privacy
| Permission | Why it is needed |
| --- | --- |
| **Photos & Media (Storage)** | Notices when a new screenshot finishes saving so it can be processed |
| **Notifications** | Keeps Auto-Edit active and gives you quick notification controls |
| **Screenshots Folder Access** | Saves the cropped and watermarked image back into the folder you choose |
| **Internet** | **Not used.** This app has no internet permission and never goes online |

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
MIT. See [LICENSE](LICENSE).
