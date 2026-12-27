import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    add("testImplementation", catalog.findLibrary("junit").get())
    add("testImplementation", catalog.findLibrary("mockk").get())
    add("testImplementation", catalog.findLibrary("turbine").get())
    add("testImplementation", catalog.findLibrary("truth").get())
    add("testImplementation", catalog.findLibrary("kotlinx-coroutines-test").get())
}

// Instrumented test dependencies only exist for Android modules.
pluginManager.withPlugin("com.android.base") {
    dependencies {
        add("androidTestImplementation", catalog.findLibrary("androidx-junit").get())
        add("androidTestImplementation", catalog.findLibrary("androidx-espresso-core").get())
        add("androidTestImplementation", catalog.findLibrary("androidx-test-runner").get())
        add("androidTestImplementation", catalog.findLibrary("androidx-test-rules").get())
    }
}
