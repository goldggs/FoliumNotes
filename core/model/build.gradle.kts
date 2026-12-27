plugins {
    kotlin("jvm")
    id("foliumnotes.testing")
    id("foliumnotes.quality")
}

kotlin {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}
