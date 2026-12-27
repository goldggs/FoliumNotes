plugins {
    id("foliumnotes.android")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
    id("foliumnotes.compose")
}

android {
    namespace = "io.github.goldggs.foliumnotes.core.designsystem"
}

dependencies {
    implementation(project(":core:common"))
}
