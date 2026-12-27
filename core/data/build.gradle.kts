plugins {
    id("foliumnotes.android")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
    id("foliumnotes.hilt")
}

android {
    namespace = "io.github.goldggs.foliumnotes.core.data"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:storage"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
}
