plugins {
    id("foliumnotes.android")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
    id("com.google.devtools.ksp")
}

android {
    namespace = "io.github.ianthella.foliumnotes.core.storage"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:backup"))
    implementation(project(":core:common"))
    implementation(project(":core:ink"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    androidTestImplementation(libs.truth)
}
