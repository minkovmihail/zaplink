# ZapLink

A lightweight, zero-account, local-network file-sharing app for
Android. An Android phone hosts a local web interface; other
devices on the same network use a browser to upload and download
files. No cloud, no accounts, no internet required.

**Status: Milestone M1** — embedded Ktor CIO server on
`0.0.0.0:8080`. Tap **Start Sharing** in the app, then open
`http://<phone-ip>:8080` from another device on the same Wi-Fi
network; `GET /api/v1/info` returns JSON. Uploads, downloads,
security and discovery arrive in later milestones.

## Requirements

- JDK 17
- Android Studio Ladybug or later (or just the command line)
- Android SDK with API level 36 and build-tools 36.0.0
- A device or emulator running Android 8.0 (API 26) or later

## Build and run

```bash
./gradlew assembleDebug   # debug APK: app/build/outputs/apk/debug/
./gradlew testDebugUnitTest
./gradlew installDebug    # install on a connected device/emulator
./gradlew clean
```

## Project structure

Single Android application module (`:app`), package `com.zaplink`:

```
com.zaplink
├── core        # Shared models and utilities
├── ui          # Compose UI: theme, navigation, dashboard
├── server      # Embedded local HTTP server (M1)
├── transfer    # Streaming file transfers (later)
├── security    # Validation and authentication (later)
├── discovery   # Local-network discovery (later)
├── service     # Android services (later)
└── platform    # Storage / permission adapters (later)
```

## Permissions

Only `INTERNET` is declared, used by the local HTTP server to
bind a socket and accept connections. No other permissions are
requested yet.

## Technology

- Kotlin 2.3.21, Jetpack Compose (BOM 2026.06.01), Material 3
- Ktor 3.6.3 (server core + CIO), kotlinx-serialization 1.11.0
- Android Gradle Plugin 9.2.1, Gradle 9.9.4 (wrapper)
- minSdk 26, compileSdk/targetSdk 36
- Version catalog: `gradle/libs.versions.toml`

## License

TBD
