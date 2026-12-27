import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// AGP 9 ships built-in Kotlin support, so the kotlin-android plugin must not be applied here.
// This convention only sets compiler behavior for every Kotlin compilation in the build.
tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}
