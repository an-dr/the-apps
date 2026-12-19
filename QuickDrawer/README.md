# QuickDrawer

A lightweight, Smart Launcher-style popup app drawer for Android—without replacing your launcher.

## Features
- **Translucent floating window** (`singleInstance`, `excludeFromRecents`)—tapping outside or launching an app closes it cleanly.
- **Three triggers**: Dock icon, Quick Settings Tile, or Digital Assistant (`ACTION_ASSIST` corner-swipe / long-press).
- **Smart auto-grouping**: Uses Android's `ApplicationInfo.category` (Social, Media, Games, Tools, Other) + instant search.
- **Fully configurable**: Create/delete custom groups (`+` button, long-press group to delete), long-press any app to move it between groups, flip the category rail left/right.
- **Fast reopen**: In-memory icon & app list cache.

## Get the APK (2 ways)

### Option A: Zero local setup (GitHub Actions)
1. Push this folder to a new GitHub repository (private or public).
2. Open the **Actions** tab → wait ~2 minutes for **Build QuickDrawer APK** to finish.
3. Download **QuickDrawer-debug-apk** from the workflow Artifacts, unzip, and install `app-debug.apk` on your phone.

### Option B: Build locally
- Open this folder in **Android Studio** and click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
- Or via CLI (with Android SDK + Gradle 8.11+ / JDK 17):
  ```bash
  gradle assembleDebug
  # Output: app/build/outputs/apk/debug/app-debug.apk
  ```
