pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "FoliumNotes"
include(
    ":app",
    ":benchmark",
    ":feature:library",
    ":feature:editor",
    ":feature:pdf",
    ":feature:settings",
    ":feature:update",
    ":feature:feedback",
    ":core:model",
    ":core:data",
    ":core:storage",
    ":core:ink",
    ":core:pdf",
    ":core:backup",
    ":core:navigation",
    ":core:designsystem",
    ":core:common",
    ":core:testing",
    ":core:update",
)
