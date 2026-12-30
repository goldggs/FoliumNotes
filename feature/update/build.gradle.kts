plugins {
    id("foliumnotes.android")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
    id("foliumnotes.compose")
    id("foliumnotes.hilt")
}

android {
    buildFeatures {
        compose = true
    }
    namespace = "io.github.ianthella.foliumnotes.feature.update"
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:update"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
}
