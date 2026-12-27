import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

plugins {
    id("org.jetbrains.kotlin.plugin.compose")
}

// Modules that use Compose must also set buildFeatures { compose = true } in their android block.

// Compose BOM and libraries come from the version catalog. Configurations are named as
// strings because precompiled script plugins do not have accessors for them.
val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    add("implementation", platform(catalog.findLibrary("androidx-compose-bom").get()))
    add("implementation", catalog.findLibrary("androidx-compose-ui").get())
    add("implementation", catalog.findLibrary("androidx-compose-ui-graphics").get())
    add("implementation", catalog.findLibrary("androidx-compose-material3").get())
    add("implementation", catalog.findLibrary("androidx-compose-foundation").get())
    add("implementation", catalog.findLibrary("androidx-activity-compose").get())
    add("implementation", catalog.findLibrary("androidx-lifecycle-runtime-compose").get())
    add("implementation", catalog.findLibrary("androidx-lifecycle-viewmodel-compose").get())
}
