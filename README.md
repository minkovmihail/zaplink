# ZapLink

ZapLink is a lightweight, zero-account, local-network file and
clipboard sharing application for Android. The phone hosts an
embedded HTTP server; other devices on the same network use a
browser to upload and download files. No cloud, no accounts, no
mandatory desktop application.

> **Status: Milestone M0** — project scaffold and dashboard UI only.
> No server, transfers, or discovery are implemented yet.

## Requirements

- JDK 17
- Android SDK with platform 36 (set `sdk.dir` in `local.properties`
  or export `ANDROID_HOME`)

## Build

```bash
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

## Run

```bash
./gradlew installDebug
```

Or open the project in Android Studio (Ladybug or newer) and press
Run. Min SDK 26 (Android 8.0), target/compile SDK 36.

## Project structure

```
app/src/main/java/com/zaplink/
├── ZapLinkApp.kt        # Application entry point
├── MainActivity.kt      # Single activity, hosts Compose UI
├── core/                # Shared utilities (future)
├── ui/
│   ├── theme/           # Material 3 theme
│   ├── navigation/      # Navigation (future)
│   └── dashboard/       # Dashboard screen
├── server/              # Embedded HTTP server (M1+)
├── transfer/            # File transfer logic (M1+)
├── security/            # Access tokens & auth (M2+)
├── discovery/           # Network discovery (M3+)
├── service/             # Foreground service (M1+)
└── platform/            # Platform integrations (future)
```

## Permissions

- `INTERNET` — required for the embedded local HTTP server
  (foundation lands in M1).

No other permissions are declared.
