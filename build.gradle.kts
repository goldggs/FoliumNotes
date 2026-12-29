// Top-level build file. Plugin versions are declared in gradle/libs.versions.toml.
// Module build files apply convention plugins from build-logic.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.cyclonedx) apply false
    // OWASP Dependency-Check is applied in :app, where the release runtime classpath lives (spec 10 and 11).
    alias(libs.plugins.dependency.check) apply false
}
