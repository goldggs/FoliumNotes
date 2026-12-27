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
    namespace = "io.github.goldggs.foliumnotes.feature.library"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:navigation"))
}
