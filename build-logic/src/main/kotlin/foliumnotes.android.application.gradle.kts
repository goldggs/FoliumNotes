plugins {
    id("com.android.application")
    id("foliumnotes.kotlin")
}

// Release version comes from the tag in release.yml (-PfoliumVersionCode, -PfoliumVersionName).
// Local and CI debug builds fall back to the development values below.
val releaseVersionCode: Int = (findProperty("foliumVersionCode") as String?)?.toInt() ?: 10000
val releaseVersionName: String = (findProperty("foliumVersionName") as String?) ?: "1.0.0-dev"

android {
    namespace = "io.github.ianthella.foliumnotes"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    defaultConfig {
        applicationId = "io.github.ianthella.foliumnotes"
        minSdk = 29
        targetSdk = 37
        versionCode = releaseVersionCode
        versionName = releaseVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // The release keystore comes only from CI environment variables. Nothing is stored in the repo.
    // Without them the release build is left unsigned (pull request builds).
    signingConfigs {
        create("release") {
            System.getenv("FN_KEYSTORE_PATH")?.let { storeFile = file(it) }
            storePassword = System.getenv("FN_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("FN_KEY_ALIAS")
            keyPassword = System.getenv("FN_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            signingConfig =
                if (System.getenv("FN_KEYSTORE_PATH") != null) {
                    signingConfigs.getByName("release")
                } else {
                    null
                }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            isMinifyEnabled = false
            isDebuggable = true
        }
        // Macrobenchmark target (spec 10): release code, but debuggable false and signed with the debug key,
        // so the benchmark can run on a device without the release keystore. R8 is off here (D133): R8 writes a
        // mapping file, and the macrobenchmark module refuses to run against an obfuscated app.
        create("benchmark") {
            initWith(getByName("release"))
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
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
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}
