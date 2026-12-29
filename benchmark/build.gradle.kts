plugins {
    // AGP is already on the build-logic classpath, so the plugin is applied by id without a version.
    id("com.android.test")
    id("foliumnotes.kotlin")
}

android {
    namespace = "io.github.goldggs.foliumnotes.benchmark"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    targetProjectPath = ":app"
    defaultConfig {
        minSdk = 29
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        create("benchmark") {
            isDebuggable = true
            signingConfig = getByName("debug").signingConfig
            matchingFallbacks += listOf("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.macrobenchmark)
    implementation(libs.androidx.junit)
    implementation(libs.androidx.test.uiautomator)
}
