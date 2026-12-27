plugins {
    id("foliumnotes.android")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
    id("foliumnotes.compose")
}

android {
    buildFeatures {
        compose = true
    }
    namespace = "io.github.goldggs.foliumnotes.core.designsystem"
}

dependencies {
    implementation(project(":core:common"))
}
