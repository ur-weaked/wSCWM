# Changelog

## 4.4.0
**Improved**
- **Refreshed Theme & Consistency:** Updated light and dark surface layering, shared shapes, text styles, and unsaved status colors while keeping the signature green look. The Quick Settings popup continues to follow system wallpaper colors.
- **Smoother Animations & Transitions:** Added a smoothly rotating expand/collapse arrow, faster unified card and Save bar transitions over opaque card surfaces (eliminating resize lag), soft fades when switching **Portrait / Landscape** or **None / Image / Text**, animated border and button color transitions, and a subtle pop on circular checkmark toggles with larger touch targets.
- **Themed Snackbar Feedback:** Replaced plain system popups on the main screen with themed in-app snackbars positioned above the bottom **Start Auto-Edit** bar and the keyboard.
- **Tappable Watermark Previews:** Tap the **Image** preview slot to pick a PNG or tap the **Text** preview slot to open **Edit Text**.
- **Current Timestamp Example:** Replaced the hardcoded example date on the **Add Timestamp** subtitle with a snapshot of the current date and time while keeping `e.g.` and **Edit Text** format notation (`ddMMMyy HH:mm`) clear.
- **Updated Obtainium Icon:** Replaced the generic download icon in **App Info** with the official Obtainium logo.
- **Updated UI Libraries:** Upgraded **Compose BOM** to `2025.07.00` (Compose 1.8 / Material 3 1.3.2) while keeping the existing build toolchain.
- **Clearer Docs & Simpler Release Notes:** Updated README, store descriptions, in-app **About** and **Instructions**, and shortened store release notes for easier reading.

**Fixed**
- **Notification Visibility:** Moved the active notification to a default-importance channel (silent, no vibration, alert once) and removed the forced silent flag so it stays visible in the main shade instead of tucked under Silent on Android 13+.
- **Quick Settings Tile Reliability:** Hardened tile taps with safe error handling and lock-screen handling so the tile stays responsive and in sync.
- **Paused State Reliability:** Kept Auto-Edit paused instead of restarting itself if Android kills and restarts the service in the background.
- **Safer Saving & Lower Memory:** Saves finished screenshots through a temporary file before overwriting (protecting originals if saving fails) and avoids keeping an extra cropped copy in memory, cutting peak RAM on long scrolling screenshots.
- **Android 15 Background Timeout & Safeguards:** Handles Android 15's 6-hour foreground service timeout cleanly, guards external store links and service starts against rare crashes, and handles root storage folder lookups cleanly.

## 4.3.5
**Improved**
- **Easier-to-Read Text:** Increased main screen card summaries, row subtitles, filenames, helper notes, and row labels while keeping section headers balanced beneath the top bar.
- **Smarter Landscape Crop Trim:** Automatically swaps **Left** and **Right** trim values based on landscape rotation, with a clear **Left = camera side** note on the **Landscape** tab.
- **Better Editing & Undo:** Shows an italic **Saved:** reference line above the trim inputs when changes are unsaved, adds **Discard** beside **Save** across settings cards, and keeps **0** visible when typed in trim fields.
- **Cleaner Watermark Previews:** Removed redundant buttons from **None** and wrapped its fuller note to match **Image** and **Text** width; centered **Image** previews on a snug, subtle checkerboard with the filename flush-left below.
- **Inline Text Timestamp in Edit Text:** Moved **Append timestamp** directly into the **Edit Text** popup while keeping the notification and quick popup **Timestamp** toggle context-aware for whichever watermark mode is active.
- **Cleaner No-Edit Captures:** Skips overwriting screenshots when no crop, watermark, or Timestamp is active (copying the original directly) and updates the Quick Settings tile label to **Copy only**.

## 4.3.2
**Improved**
- **Cleaner Quick Watermark Popup:** Balanced the **Timestamp** label and switch size, removed the background pill behind **Close**, and updated the **Text** watermark preview to a larger size over a split light/dark background.
- **Side-by-Side Watermark Preview:** Matched the fixed preview slot width to the **None / Image / Text** selector row, aligned **Change PNG / Edit Text** and **Clear** flush left right beside it, and showed wrapped image filenames or a split light/dark preview for **Text** watermarks with details below.
- **Independent Image & Text Positions:** **Image** and **Text** watermarks now keep their own saved position and **Custom X/Y** coordinates so switching between them preserves each placement.
- **Clearer Selection Chips & Notification:** Added checkmarks to active selection chips (while keeping **Portrait / Landscape** clean as tabs), and hid the redundant watermark status line in the notification when **WM Toggle** is already shown.

## 4.3.1
**Fixed**
- **Notification Watermark Toggle:** Fixed **WM Toggle** not appearing when selected alone or getting stuck on **WM Popup** when upgrading from an earlier build.
- **Compact Popup Width:** Tightened the Quick Settings and notification popup so it stays compact instead of stretching across the screen.

## 4.3.0
**Improved**
- **Much Faster Large-Folder Processing:** New screenshots are now looked up directly instead of scanning your entire Screenshots folder, and images saved in other folders are ignored right away, eliminating long waits on phones with hundreds or thousands of screenshots.
- **Refreshed Quick Watermark Popup:** Added soft background blur and slight translucency on supported devices (falling back smoothly to dimming), a subtle left-aligned logo and **Watermark** title, a smooth sliding selector for **None**, **Image**, and **Text**, a fixed-size preview slot that opens **Watermark** when tapped, and a sliding **Timestamp** switch.
- **Cleaner Quick Settings Tile:** Shows **Paused** when inactive or your active state (**Crop only**, **Image**, **Image + TS**, **Text**, **Text + TS**, or **Timestamp**) when active, without repeating the app name.
- **Notification & Quick Tile Settings:** Choose whether tapping the notification opens the app or the quick popup, pick up to 3 wrapping pill buttons (**Pause / Start**, **WM Toggle**, **WM Popup**, **Timestamp**, **Exit**), and add the Quick Settings tile on Android 13+ with live **Added** status tracking.
- **Cleaner App Startup:** Opens with **Screenshot Folder** and **Crop Trim** expanded on first setup, starts all sections collapsed once set up for an instant overview, and opens straight to **Watermark** when jumping from the popup's setup hint.
- **Clearer Pause Wording:** Updated **Stop / Stopped** notification labels to **Pause / Paused**.

**Fixed**
- **Scrolling Screenshots:** Finished scrolling screenshots are now automatically re-edited and copied to your clipboard instead of being overwritten with the unedited long image.

## 4.2.8
**Added & Improved**
- **Quick Settings Tile:** Add **Screenshot CWM** to your Quick Settings shade to start or pause Auto-Edit with one tap. The tile highlights while active, updates its icon to reflect your current watermark (with a small dot when Timestamp is enabled), and shows your active mode beneath the title.
- **Quick Watermark Popup:** Long-press the Quick Settings tile to open a compact, system-themed picker to switch between **None**, **Image**, **Text**, and **Timestamp** right away, plus a quick shortcut to open the app if an image or text watermark hasn't been set up yet.
- **Customizable Notification Controls:** Under **Advanced Options**, choose up to 3 buttons to show on the Auto-Edit notification (**Stop / Start**, **Watermark**, **Timestamp**, and **Exit**), and choose whether the **Watermark** button cycles modes directly (default) or opens the quick popup.
- **Themed Launcher Icon:** Added support for Android monochrome themed icons.

## 4.2.4
**Added & Improved**
- **Notification Watermark Toggle:** Added a quick button on the Auto-Edit notification to cycle through your configured watermark modes and keep the app in sync.
- **Clearer Notification Status:** The collapsed notification reads *Ready for the next screenshot.* (or *Auto-Edit stopped.* when paused). Expanding it shows your active watermark and Timestamp setup.
- **Cleaner Editing Experience:** Save buttons and unsaved indicators now appear only when edits are pending, redundant saved labels were removed, and **Advanced Options** hides margin details when no watermark or Timestamp is active.
- **Easier Crop Trim Input:** Empty trim fields now show a subtle placeholder zero instead of forcing you to delete a leading zero before typing.

**Fixed**
- Prevented saving **Image** or **Text** watermark mode before an image or text watermark has been set up.

## 4.2.0
**Added & Improved**
- **Text Watermarks & Repeating Layouts:** Switch freely between **None**, **Image**, and **Text** watermarks without losing your saved setup for either mode.
- **Text Watermark Editor:** Create custom text watermarks with a live light/dark preview, color choices, shadow and outline toggles, size and opacity sliders, and single or angled repeating patterns.
- **Integrated Timestamp:** Turning on **Add Timestamp** with a text watermark adds the date and time right alongside your text.
- **Custom Watermark Margin:** Control how far corner watermarks sit from the cropped edge right from **Advanced Options**.
- **Unsaved Change Reminders:** Unsaved edits are highlighted on collapsed sections, and starting Auto-Edit with pending changes prompts you to save or discard them first.

## 4.1.2
**Added & Improved**
- Added an optional **Timestamp** overlay that can be placed at the top or bottom center of your screenshots.
- Updated the Auto-Edit notification with **Stop / Start** (pauses without dismissing) and **Exit** controls.
- Added clear unsaved notes beside each **Save** button.
- Added a **Get updates** section with GitHub and Obtainium links in App Info.

## 4.1.0
**Added & Changed**
- Added **Advanced Options** with watermark margin control, copy confirmation sound (on by default), and custom screen size settings.
- Renamed monitoring to **Start Auto-Edit** and added tap-to-open and **Stop** actions to the notification.
- Added Gallery / Photos picker support when selecting your preview screenshot and watermark image.
- Simplified instructions and unified section buttons under **Save**.

## 4.0.1
**Changed**
- Refreshed the **Watermark Position** menu so the active selection stands out more clearly.

**Added**
- Added a confirmation prompt before clearing your saved watermark so it isn't deleted by accident.
- Tap the live preview to view an enlarged preview.

## beta 4.0
**Fixed**
- Fixed delays and missed captures when taking screenshots back-to-back.
- Improved detection for long scrolling screenshots so they process right after saving.
- Prevented older captures from overwriting newer ones on your clipboard.

**Added & Changed**
- Added **Center** placement for watermarks.
- Updated the notification icon to match the app logo.
- Added a simpler README, changelog, and release notes for easier browsing.

## beta 3.3 (*Initial Public Release*)
- Automatic offline screenshot watcher with zero internet permission.
- Separate Portrait and Landscape cropping that automatically skips smaller partial captures.
- Optional PNG watermark placement with automatic scaling.
- Automatic clipboard copy with an optional confirmation chime.
