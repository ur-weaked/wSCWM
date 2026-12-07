# Screenshot CWM

**beta 3.4 • weaked**
Screenshot Crop, Watermark.

A 100% offline Android utility (zero internet permission) that watches your Screenshots folder in the background, trims unwanted status/navigation bars on fullscreen and scrolling screenshots, optionally overlays a PNG watermark, copies the processed image URI to your clipboard, and plays an optional confirmation chime.

## Features
- **Zero Internet Permission:** All image processing stays strictly on-device.
- **Smart Fullscreen & Scrolling Trim:** Separate **Portrait** and **Landscape** 4-edge pixel trims (`Top / Bottom / Left / Right`). Captures smaller than your configured screen size bypass cropping automatically while still receiving watermarks and clipboard copy.
- **Live Alignment Preview:** Inspect trim regions and watermark placement on a real screenshot before starting the background monitor.
- **PNG Watermark Placement:** Supports Top Left, Top Right, **Center**, Bottom Left, Bottom Right, and Custom X/Y coordinates with automatic 30% max scaling.
- **Optional Copy Chime:** Toggle *"Play a sound after image is copied"* (`app/src/main/res/raw/beep.mp3`).
- **Safe Foreground Watcher:** Tracks live service state, drops duplicate/queued bursts down to the latest capture, and requires at least one trim value or watermark before starting.

## Setup on Android
1. Install the APK and grant **Storage / Photos** and **Notifications** permissions.
2. Expand **Screenshot Folder**, select a fullscreen screenshot for the live preview, and tap **Use this folder** on your Screenshots directory.
3. Confirm **Device Screen Size** (Auto or custom).
4. Configure **Portrait / Landscape** edge trims and tap **Save Trim** (or select a **Watermark (.PNG)**).
5. Tap **Start Background Monitor** at the bottom. Set **App Battery Usage** to **Unrestricted** in Android Settings so the monitor stays alive reliably.

## Signed Release Builds (GitHub Actions)
This repository uses Node 24 GitHub Actions (`checkout@v6`, `setup-java@v5`, `setup-gradle@v6`, `upload-artifact@v6`).

- Push to `main` / `master` builds `app-debug.apk`.
- To build a **signed `app-release.apk`** (allowing direct in-place upgrades without uninstalling) and attach it automatically on `v*` tags, add these four Repository Secrets in **Settings -> Secrets and variables -> Actions**:
  - `SIGNING_KEYSTORE_BASE64`: base64-encoded `.jks` / `.keystore` file
  - `KEYSTORE_PASSWORD`
  - `KEY_ALIAS`
  - `KEY_PASSWORD`

## License
MIT — see [LICENSE](LICENSE).
