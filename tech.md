# Technology Stack

## Core Technologies

### Language & Framework
- **Kotlin** 1.9.24
- **Jetpack Compose** 2024.09.02 (BOM)
- **Material 3** (Compose Material3 library)

### Build System
- **Gradle** 9.9.4
- **Android Gradle Plugin** 8.5.0
- **Gradle Kotlin DSL** (build.gradle.kts)
- **Version Catalog** (libs.versions.toml)

### Android Configuration
- **minSdk** 26 (Android 8.0)
- **compileSdk** 36 (Android 16)
- **targetSdk** 36 (Android 16)

### Server & Networking
- **Ktor Server** with CIO engine
- **Kotlin Coroutines** and **Flow**
- **Kotlinx Serialization** for JSON

### Dependency Injection
- Manual DI initially (no framework)

## Build Configuration

### Repositories
- Google
- MavenCentral
- Kotlin

### Plugins
- Android Application
- Kotlin Android
- Kotlin Parcelize
- Kapt

## Dependencies

### Core
- Kotlin stdlib
- Kotlin coroutines
- Kotlinx serialization

### Android
- Androidx activity-compose
- Androidx lifecycle-runtime-compose
- Compose material3
- Compose ui
- Compose ui-tooling-preview
- Compose ui-tooling (debug only)

### Server
- Ktor server-core
- Ktor server-cio
- Ktor server-host-common
- Ktor server-websockets
- Ktor serializer-kotlinx-json

### Testing
- Kotlin test-junit
- Androidx test-ext-junit
- Androidx test-espresso-core
- Compose ui-test-junit4
- Compose ui-test-manifest
