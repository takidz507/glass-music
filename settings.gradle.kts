pluginManagement {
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
        maven(url = "https://jitpack.io")
        // Local repo: PrismalAGSL v1.0.7 with minCompileSdk patched 37 -> 36
        // (no API 37 platform exists to compile against; see PrismalAGSL
        // note in app/build.gradle.kts). Only the metadata was changed.
        maven(url = uri("local-repo"))
    }
}
rootProject.name = "GlassMusic"
include(":app")
