# Screenshot CWM

**beta 3.4 • weaked**
Screenshot Crop, Watermark.

A 100% offline Android utility (zero internet permission) that watches your Screenshots folder in the background, trims unwanted status/navigation bars on fullscreen and scrolling screenshots, optionally overlays a PNG watermark, copies the processed image to your clipboard, and plays an optional confirmation chime.

## Features
- **Zero Internet Permission:** All image processing stays strictly on-device.
- **Smart Fullscreen & Scrolling Trim:** Separate **Portrait** and **Landscape** 4-edge pixel trims (`Top / Bottom / Left / Right`). Captures smaller than your configured screen size bypass cropping automatically while still receiving watermarks and clipboard copy.
- **Live Alignment Preview:** Inspect trim regions and watermark placement on a real screenshot before starting the background monitor.
- **PNG Watermark Placement:** Supports Top Left, Top Right, **Center**, Bottom Left, Bottom Right, and Custom X/Y coordinates with automatic 30% max scaling.
- **Optional Copy Chime:** Toggle *"Play a sound after image is copied"* 
- **Safe Foreground Watcher:** Tracks live service state, drops duplicate/queued bursts down to the latest capture, and requires at least one trim value or watermark before starting.

## Instructions for use

1. Grant Storage and Notifications permissions.
2. Screenshot Folder: Select a fullscreen screenshot for the live preview, then choose your Screenshots folder.
3. Confirm your device screen size (Auto or Manual). Screenshots smaller than the set screen size won’t be cropped. Fullscreen and long screenshots will be cropped.
4. Set how many pixels to trim from each side for portrait and landscape screenshots, then tap **Save Trim**.
5. Optional: Select a PNG watermark and choose its position from the dropdown.
6. Tap Start Background Monitor.

**Tip:** To help the background monitor stay active, set the app’s battery usage to **Unrestricted** in Android Settings.


## License
MIT — see [LICENSE](LICENSE).
