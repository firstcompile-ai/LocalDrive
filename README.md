# LocalDrive

Offline-first Google Drive-style file manager, universal viewer, code editor, localhost web preview server, archive manager, and AES-256 encrypted vault built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

## Build (Debug APK via GitHub Actions)
Push this project to GitHub (`main` branch). The workflow `.github/workflows/build.yml` runs `gradle assembleDebug` using Gradle 8.10.2 and uploads `LocalDrive-debug.apk` as a downloadable artifact. No GitHub Release is published and no keystore secrets are required for debug testing.

## Key Features
- Dual storage: App-private Offline Vault + Full Device Storage browser
- Strict SVG VectorDrawable icons (zero Material Icons dependency, zero emojis)
- Custom adaptive app logo, SplashScreen, and 1st-time onboarding
- Room DB indexing, tags, starred items, trash restore, and recent activity
- Universal viewers: Image zoom, Media3 Video/Audio, PDF, SVG, Markdown, CSV/TSV, JSON pretty, Archive browser, Hex metadata
- Code viewer & writer with syntax highlighting, line numbers, find/replace, undo/redo, symbol bar, and 1-tap **Run on Localhost**
- Embedded offline HTTP server (`127.0.0.1`) with in-app WebView & JS console
- Local Wi-Fi / QR file transfer between PC and phone
- Archive extract & compress (`.zip`, `.tar`, `.gz`, `.tar.gz`/`.tgz`) with Zip-Slip protection
- PIN + Biometric app lock and AES-256-GCM encrypted private folder
- Duplicate file finder (size + SHA-256)
- Theme-aware Shimmer skeletons & custom SVG empty states
