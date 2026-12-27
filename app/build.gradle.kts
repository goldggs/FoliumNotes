plugins {
    id("foliumnotes.android.application")
    id("foliumnotes.compose")
    id("foliumnotes.hilt")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
}

android {
    namespace = "io.github.goldggs.foliumnotes"
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:navigation"))
    implementation(project(":feature:library"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
}
