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
    // OWASP Dependency-Check, run as `dependencyCheckAggregate` in CI (spec 10 and 11).
    alias(libs.plugins.dependency.check)
}

// Fails the build on any high or critical vulnerability (CVSS 7.0 or higher) in the release runtime classpath.
// NVD_API_KEY is optional. Without it the first NVD download is much slower.
dependencyCheck {
    failBuildOnCVSS = 7.0f
    formats = listOf("HTML", "JSON")
    scanConfigurations = listOf("releaseRuntimeClasspath")
    System.getenv("NVD_API_KEY")?.takeIf { it.isNotBlank() }?.let { nvd.apiKey = it }
}
