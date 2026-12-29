plugins {
    kotlin("jvm")
    alias(libs.plugins.kotlin.serialization)
    id("foliumnotes.testing")
    id("foliumnotes.quality")
}

kotlin {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
}
