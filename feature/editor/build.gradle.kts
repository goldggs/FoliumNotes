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
    namespace = "io.github.ianthella.foliumnotes.feature.editor"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ink"))
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.hilt.navigation.compose)
}
