plugins {
    `kotlin-dsl`
}

// Plugin classpath for convention plugins. Versions come from build-logic/gradle/libs.versions.toml.
dependencies {
    implementation("com.android.tools.build:gradle:9.5.3")
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.3.20")
    implementation("org.jetbrains.kotlin.plugin.compose:org.jetbrains.kotlin.plugin.compose.gradle.plugin:2.3.20")
    implementation("com.google.dagger:hilt-android-gradle-plugin:2.61")
    implementation("com.google.devtools.ksp:com.google.devtools.ksp.gradle.plugin:2.3.16")
    implementation("io.gitlab.arturbosch.detekt:detekt-gradle-plugin:1.23.8")
    implementation("org.jlleitschuh.gradle.ktlint:org.jlleitschuh.gradle.ktlint.gradle.plugin:12.1.2")
}
