// Root build file. Plugin versions are declared in gradle/libs.versions.toml
// and applied by the :app module only.
plugins {
    // AGP 9.0 provides Kotlin support built in; only the Compose
    // compiler plugin is applied separately (see app/build.gradle.kts).
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
