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
    }
}

rootProject.name = "Picadoosh"

include(":app")
include(":core:contracts")
include(":core:storage")
include(":feature:ai")
include(":feature:ai-runtime")
include(":test-tools:fixture-owner")
include(":test-tools:ai-benchmark")
