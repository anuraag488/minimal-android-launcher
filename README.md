# Minimal Android Launcher v3 (Kotlin + Jetpack Compose)

A clean, gesture-driven Android home launcher with multi-page Home Screens, drag-to-folder merging, live-linked Drawer/Home folders, App Shortcuts, inline Widget resizing, and a GitHub Actions debug APK workflow.

## Features

- **Clean Multi-Page Home Screen (No Top Toolbar):** Swipe left/right across multiple Home pages with page indicator dots. Long-press empty wallpaper space to add widgets, create folders, add/remove pages, change wallpaper, or open Launcher Settings.
- **Optional Clock & Date:** Toggle **Show clock & date** in Launcher Settings, or long-press the clock directly to hide it.
- **Drag Apps Together to Form Folders:**
  - On the Home Screen, drag any app onto another app to create a Home folder, or onto an existing folder to add it.
  - In the App Drawer, drag any app onto another app to create a Drawer folder, onto an existing Drawer folder to add it, or up to the top Home strip to pin/merge onto a Home page.
  - Drag items to the left/right edges on Home to flip between pages (or automatically create a new page on the right edge).
- **Linked Folders (Drawer <-> Home):** Long-press and drag any Drawer folder onto Home to link it. Both locations reference the exact same folder ID so edits sync instantaneously.
- **Hide Apps Already Inside Drawer Folders:** Enabled by default (and toggleable in Launcher Settings). Hidden apps remain fully searchable in the App Drawer search bar.
- **App Shortcuts & Quick Actions on Long-Press:** Long-pressing an app icon opens a contextual menu displaying Android dynamic/static/pinned App Shortcuts (via `LauncherApps`, when set as default Home app) alongside quick actions (**To Home / Remove**, **Folder**, **Info**, **Uninstall**).
- **Direct Widget Resizing & Management:** Long-press any hosted widget directly to open its inline resize frame with a draggable bottom resize bar, `+`/`-` height controls, reorder arrows, move-to-page, and remove. Drag Home icons up to the top **Remove** / **Uninstall** drop bar to remove items effortlessly.

## Build on GitHub Actions

1. Extract this archive and push all files (including `.github/workflows/build-debug-apk.yml`) to a GitHub repository.
2. Push to `main` or `master`, or trigger **Build Debug APK** manually from the **Actions** tab.
3. Download `app-debug.apk` from the **minimal-launcher-debug-apk** artifact.
