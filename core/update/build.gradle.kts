plugins {
    id("foliumnotes.android")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
    id("foliumnotes.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.ianthella.foliumnotes.core.update"
}

dependencies {
    implementation(project(":core:common"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
}
