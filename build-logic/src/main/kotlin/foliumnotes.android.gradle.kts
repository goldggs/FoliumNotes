plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("foliumnotes.kotlin")
}

android {
    compileSdk = 37
    defaultConfig {
        minSdk = 29
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        abortOnError = true
        warningsAsErrors = true
        checkDependencies = true
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }
}
