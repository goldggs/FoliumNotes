plugins {
    id("com.android.library")
    id("foliumnotes.kotlin")
}

android {
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    defaultConfig {
        minSdk = 29
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        abortOnError = true
        warningsAsErrors = true
        checkDependencies = true
        // Version age is handled by Dependabot pull requests, not by blocking builds (see docs/DECISIONS.md D29).
        disable += "GradleDependency"
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }
}
