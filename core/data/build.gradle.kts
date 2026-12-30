plugins {
    id("foliumnotes.android")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
    id("foliumnotes.hilt")
}

android {
    namespace = "io.github.ianthella.foliumnotes.core.data"
}

dependencies {
    implementation(project(":core:model"))
    api(project(":core:backup"))
    api(project(":core:storage"))
    api(project(":core:ink"))
    implementation(project(":core:common"))
    implementation(project(":core:pdf"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    androidTestImplementation(libs.truth)
}
