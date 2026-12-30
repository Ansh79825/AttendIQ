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

rootProject.name = "AttendIQ"

include(":app")
include(":core:model")
include(":core:common")
include(":core:database")
include(":core:data")
include(":core:designsystem")
include(":core:notifications")
