# Changelog

## 4.2.4
**Added & Improved**
- **Notification Watermark Toggle:** Added a 3rd action button (**None / Image / Text**) to the persistent Auto-Edit notification (shown whenever an Image or Text watermark is configured) that cycles configured modes and syncs live with the app.
- **Expanded Notification Status:** Collapsed notification reads `Ready for the next screenshot.` (`Auto-Edit stopped.` when paused); expanding it reveals `Watermark:` (`None`, `Image`, `Image + Timestamp`, `Text`, `Text + Timestamp`, `Timestamp only`, or `Crop only`).
- **Contextual Save Buttons:** Removed redundant inline `Saved: ...` notes across **Crop Trim**, **Watermark**, **Custom Watermark Margin**, and **Set Custom Screen Size**; each **Save** button and its amber **Unsaved** note now appear only when edits are pending.
- **Cleaner Advanced Options Summary:** Hides `Margin ... px` from the collapsed **Advanced Options** header when no watermark or timestamp is active (crop-only).
- **Effortless Crop Trim Inputs:** Empty trim boxes now show a faint `0` placeholder instead of a literal `0` and treat blank input as `0`, stripping leading zeros automatically.

**Fixed**
- Prevented saving **Image** or **Text** watermark modes before a PNG image or text watermark has been created (including via **Save & Start**).

## 4.2.0
**Added & Improved**
- **Text Watermark & Repeating Tile:** Renamed **Watermark (.PNG)** to **Watermark** with independent hot-swappable **None | Image | Text** modes and targeted **Clear** confirmations.
- **Pop-up Text Watermark Editor:** Rounded glass dialog with a pinned 50/50 White & Black split preview strip, single-line 12-character input, 7 preset colors, **Shadow** & **Outline** toggles, **Size** (`10–40`) & **Opacity** sliders, and **Single** or rotated **Repeating** layout with **Rotation** and **Spacing**.
- **Custom Watermark Margin:** Replaced **Remove Watermark Margin** under **Advanced Options** with an expandable pixel margin setting (default `24 px`, `0` for flush corner placement; standalone timestamps snap to `0 px` when margin `<= 10` and `24 px` when `> 10`).
- **Integrated Timestamp:** When **Text** watermark mode and **Add Timestamp** are both active, appends `• ddMMMyy HH:mm` directly onto the watermark text and hides Top/Bottom Center chips.
- **Unsaved Settings Guards:** Surfaced amber `Unsaved · ...` summaries on collapsed cards (and **Custom Watermark Margin** / **Set Custom Screen Size**), highlighted unsaved **Save** buttons, and added an **Unsaved Settings** (**Save & Start** / **Discard & Start** / **Cancel**) prompt on **Start Auto-Edit**.

## 4.1.2 (work in progress)
**Added & Improved**
- Added an **Add Timestamp** circular checkbox and **Top Center** / **Bottom Center** position chips inside **Watermark (.PNG)**, rendering `ddMMMyy HH:mm` in compact 10dp monospace white text with a subtle black shadow across Live Preview, Enlarged Preview, and exported screenshots.
- Updated the ongoing Auto-Edit notification with **Stop / Start** and **Exit** actions: tapping **Stop** pauses monitoring without dismissing the notification (switching to **Start**), while **Exit** stops Auto-Edit and closes the app cleanly.
- Added inline **"Unsaved ..."** status notes next to each **Save** button (**Crop Trim**, **Watermark**, and **Custom Screen Size**) so unapplied edits are immediately clear.
- Updated the App Info dialog with a **"Get updates"** section featuring **Get it on GitHub** and **Get it on Obtainium** badges.

## 4.1.0 (work in progress)
**Added & Changed**
- Added collapsible **Advanced Options** containing circular checkboxes for **Remove Watermark Margin** (flush corner presets) and **Play a sound after image is copied** (enabled by default), plus an expandable **Set Custom Screen Size** section.
- Renamed **Start Background Monitor** to **Start Auto-Edit** and added tap-to-open and a **Stop** button to the ongoing notification.
- Allowed picking the fullscreen preview screenshot and PNG watermark through Gallery / Photos apps as well as Files.
- Unified section action buttons to **Save** (including adding a **Save** button to Watermark) and streamlined the in-app instructions and README.
- Simplified and modularized the Android Kotlin codebase into focused modules (`Theme.kt`, `PreviewAndDialogs.kt`, `ImageProcessor.kt`), consolidating shared logic and stripping comments for the public release.

## 4.0.1 (work in progress)
**Changed**
- Styled the **Watermark Position** dropdown menu with translucent glass, rounded corners, an emerald accent border, and a highlighted active selection (replacing gray menu background in dark-mode).

**Added**
- A **"Clear Watermark?"** confirmation dialog before deleting your saved watermark PNG so it isn't cleared by accident.
- Tap the Live Preview image to view an expanded preview pop-up.

## beta 4.0 — *Work in Progress*
**Fixed**
- Fixed a MediaStore sorting bug where taking screenshots back-to-back stalled for ~25–30 seconds or processed an older screenshot instead of the newest one.
- Switched detection to finished-save timestamps so long scrolling screenshots (30–60+ seconds) still process right after saving.
- Prevented rapid-fire bursts or older captures from overwriting your clipboard with stale images.

**Added & Changed**
- Added **Center** watermark placement in settings and live preview.
- Updated the active monitor status bar icon to match the app logo.
- Simplified `README.md` for everyday users and added `CHANGELOG.md`, MIT `LICENSE`, and metadata.
- Connected GitHub Actions tag releases to automatically pull release notes from `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` and mark `beta`/`wip` tags as pre-releases.

## beta 3.3 (Build 3) — *Initial Public Release*
- Automatic background screenshot watcher with zero internet permission.
- Separate Portrait and Landscape 4-edge pixel trims with automatic crop bypass for partial screenshots smaller than your screen size.
- Optional transparent PNG watermark (corner or custom X/Y placement) with automatic scaling.
- Automatic clipboard copy with optional confirmation chime sound.

<details>
<summary>How release versioning works</summary>

1. Update `versionCode` (e.g. `5`) and `versionName` (e.g. `"beta 3.5"` or `"1.0"`) in `app/build.gradle.kts`.
2. Add matching release notes at `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` and summarize them in `CHANGELOG.md`.
3. Push a matching `v*` tag (for example `v3.5-beta`). GitHub Actions automatically builds the signed APK, uses the changelog file for the release notes, and marks `beta`/`wip` versions as Pre-releases.

</details>
