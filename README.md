# SwipeBin

A minimal, ad-free, Tinder-style photo and video cleaner and organizer for Android. Runs 100% locally on your device—no accounts, no tracking, no subscriptions. Includes folder filtering, a toggleable Sort mode for organizing media into folders, undo support, and sends deleted items to your phone's Recycle Bin instead of permanently deleting them immediately.

## Download & Install (Android)

1. Go to [Releases](https://github.com/wildblueapps/SwipeBin/releases/latest) and download **`SwipeBin.apk`**.
2. Open the downloaded file on your phone (allow **Install unknown apps** if prompted).
3. Launch **SwipeBin** and grant photo/video access.

*(Builds are consistently signed via GitHub Actions, so future releases install as in-place updates over your existing app.)*

## How It Works

### Clean Mode (Keep / Trash)
* **Swipe Right / Checkmark:** Keep
* **Swipe Left / X:** Queue for Trash (shows total space saved live)
* **Undo:** Bring back your last swiped item
* **Send to Trash:** Moves the queued batch to your phone's 30-day Recycle Bin in one go (nothing is permanently deleted immediately)

### Sort Mode (Drag-to-Folder)
* **Toggle Sort Mode:** Switch between cleaning (Keep/Trash) and organizing media into folders
* **Drag-to-Folder Dock:** Drag the current photo or video onto customizable folder pills to shrink and move it straight into that folder
* **Saved Layouts:** Custom folder pill layouts persist between sessions via `SharedPreferences`

### Filters & Ordering
* **Media Filters:** Filter by All / Photos / Videos, or drill down into specific folders
* **Sort Order:** Toggle Newest / Oldest using **Capture Date** so the order aligns with standard gallery apps

## Features & Updates

* **In-App Updates:** Checks GitHub Releases for new versions and supports seamless in-place updates without reinstalling.
* **Memory Optimizations:** Improved image caching and video player memory handling to prevent out-of-memory crashes when swiping through large libraries.
* **Consistent APK Signing:** Automated builds via GitHub Actions use a persistent signing key so updates keep your app state and settings intact.
