# Minimal Android Launcher (Kotlin + Jetpack Compose)

A lightweight, wallpaper-aware Android home launcher built with Kotlin, Jetpack Compose, and Android Gradle Plugin 9, complete with a GitHub Actions workflow that compiles and uploads the debug APK.

## Features

- **Home Launcher Integration:** Declares `CATEGORY_HOME` and `CATEGORY_DEFAULT` so Android recognizes it as a default home app.
- **System Wallpaper Background:** Displays your active wallpaper behind a translucent scrim for legibility.
- **Live Clock & Date Header:** Auto-updates on minute boundaries.
- **Instant App Search:** Filter installed apps as you type; pressing Back clears the search bar.
- **Long-Press App Actions:** Open Android App Info or launch the system Uninstall dialog.
- **Live Package Sync:** Automatically refreshes the app list when apps are installed, updated, or removed.

## Build on GitHub Actions

1. Extract this archive and push all files (including `.github/workflows/build-debug-apk.yml`) to a GitHub repository.
2. Push to `main` or `master`, or trigger **Build Debug APK** manually from the **Actions** tab.
3. Download the compiled `app-debug.apk` from the **minimal-launcher-debug-apk** artifact on the completed workflow run.

## Build Locally

1. Open the folder in **Android Studio** (Rabbit / 2026.2+ recommended for AGP 9.5), or run with Gradle 9.6.0 and JDK 17:
   ```bash
   gradle assembleDebug
   ```
2. Install the output APK located at `app/build/outputs/apk/debug/app-debug.apk`.
3. To generate local `gradlew` wrapper scripts if desired, run:
   ```bash
   gradle wrapper --gradle-version 9.6.0
   ```
