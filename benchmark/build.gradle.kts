plugins {
    // AGP is already on the build-logic classpath, so the plugin is applied by id without a version.
    id("com.android.test")
    id("foliumnotes.kotlin")
}

android {
    namespace = "io.github.ianthella.foliumnotes.benchmark"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    targetProjectPath = ":app"
    // Run the benchmark in its own process, as the benchmark library requires (D136).
    experimentalProperties["android.experimental.self-instrumenting"] = true
    // The emulator is not a reference device. Suppressing the EMULATOR error is only for the CI trend gate (D131, D136).
    if (providers.gradleProperty("benchmarkSuppressEmulator").isPresent) {
        defaultConfig {
            testInstrumentationRunnerArguments["androidx.benchmark.suppressErrors"] = "EMULATOR"
        }
    }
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
