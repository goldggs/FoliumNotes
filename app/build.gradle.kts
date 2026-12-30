import org.cyclonedx.gradle.BaseCyclonedxTask

plugins {
    id("foliumnotes.android.application")
    id("foliumnotes.compose")
    id("foliumnotes.hilt")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
    alias(libs.plugins.cyclonedx)
    alias(libs.plugins.dependency.check)
}

// Fails the build on any high or critical vulnerability (CVSS 7.0 or higher) in the release runtime classpath.
// NVD_API_KEY is optional. Without it the first NVD download is much slower.
dependencyCheck {
    failBuildOnCVSS = 7.0f
    formats = listOf("HTML", "JSON")
    scanConfigurations = listOf("releaseRuntimeClasspath")
    // Reviewed false positives and the blocked Kotlin upgrade, each with a reason and an expiry date (D139, D140).
    suppressionFiles.set(listOf(rootProject.file("config/dependency-check/suppressions.xml").absolutePath))
    val nvdKey = System.getenv("NVD_API_KEY")?.takeIf { it.isNotBlank() }
    nvdKey?.let { nvd.apiKey = it }
    // Without a key, NVD answers HTTP 429 when requests come too fast, so they are spaced out (D137).
    nvd.setDelay(if (nvdKey != null) 1000 else 6500)
}

// SHA-256 of the release signing certificate, passed as -PreleaseCertSha256 by release.yml (spec 11).
// Empty means no certificate is embedded, and the startup check then reports NotChecked.
val releaseCertSha256: String = providers.gradleProperty("releaseCertSha256").orElse("").get().trim()
require(releaseCertSha256.matches(Regex("[0-9A-Fa-f:]*"))) {
    "releaseCertSha256 may contain only hex digits and colons"
}

android {
    namespace = "io.github.ianthella.foliumnotes"
    buildFeatures {
        compose = true
        buildConfig = true
    }
    defaultConfig {
        buildConfigField("String", "RELEASE_CERT_SHA256", "\"$releaseCertSha256\"")
    }
}

// Software bill of materials for the release (spec 11). release.yml attaches the file to the GitHub Release.
// The plugin's task type depends on the module, so the shared base type is used. Only the output location is set here.
tasks.named<BaseCyclonedxTask>("cyclonedxBom") {
    jsonOutput.set(layout.buildDirectory.file("sbom/FoliumNotes.sbom.json"))
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:navigation"))
    implementation(project(":core:update"))
    implementation(project(":feature:library"))
    implementation(project(":feature:editor"))
    implementation(project(":feature:feedback"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:update"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    androidTestImplementation(project(":core:common"))
    androidTestImplementation(project(":core:model"))
    androidTestImplementation(project(":core:data"))
    androidTestImplementation(project(":core:pdf"))
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.androidx.espresso.intents)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
