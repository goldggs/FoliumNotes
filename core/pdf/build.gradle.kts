plugins {
    id("foliumnotes.android")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
}

android {
    namespace = "io.github.ianthella.foliumnotes.core.pdf"
}

dependencies {
    implementation(libs.kotlinx.coroutines.android)
}
