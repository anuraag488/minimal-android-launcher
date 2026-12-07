# Minimal Android Launcher v2 (Kotlin + Jetpack Compose)

A lightweight, wallpaper-aware Android home launcher with a dedicated App Drawer, Home & Drawer Folders, **Linked Folders** when dragged from the Drawer to Home, Android Home Screen **Widget** hosting, and a GitHub Actions workflow that builds the debug APK.

## Features

- **Separate Home Screen & App Drawer:** Swipe up from the bottom of the Home Screen (or tap the **All Apps** dock pill) to open the searchable App Drawer.
- **Folders in Both Drawer & Home:** Create folders in either location with 2x2 mini-icon previews, renaming, and searchable multi-select app management.
- **Linked Folders (Drawer -> Home):** Long-press and drag any folder from the App Drawer onto the Home Screen. Both icons reference the exact same underlying folder entity (`folderId`), so renaming or adding/removing apps in either place immediately updates both. Linked folders show a blue link badge and can be unlinked from one surface without deleting the other.
- **Android Widget Support:** Full `AppWidgetHost` + `AppWidgetManager` integration with a searchable widget picker, `ACTION_APPWIDGET_BIND` permission handling, optional widget configuration activity support, and Home **Edit** mode to resize (`+`/`-` height), reorder, or remove widgets.
- **Local Persistence:** Folders, links, Home shortcuts, and hosted widget IDs/sizes are saved automatically in `launcher_state.json`.

## Build on GitHub Actions

1. Extract this archive and push all files (including `.github/workflows/build-debug-apk.yml`) to a GitHub repository.
2. Push to `main` or `master`, or trigger **Build Debug APK** manually from the **Actions** tab.
3. Download `app-debug.apk` from the **minimal-launcher-debug-apk** workflow artifact.

## Build Locally

1. Open the folder in **Android Studio** (supporting AGP 9.5) or run with Gradle 9.6.0 and JDK 17:
   ```bash
   gradle assembleDebug
   ```
2. Install `app/build/outputs/apk/debug/app-debug.apk` and set **Minimal Launcher** as your default Home app.
