pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven(url = "<https://jitpack.io>")
    }
}

rootProject.name = "CoreApp"
include(":app")
include(":core:common")
include(":core:network")
include(":core:designsystem")
include(":core:question")
include(":core:assessment")
include(":core:notification")
include(":feature:auth")
include(":feature:lms")
include(":feature:announcement")
include(":feature:profile")
include(":feature:achievement")
include(":feature:letter")
include(":feature:attendance")
include(":feature:extracurricular")
include(":feature:calendar")
include(":feature:roombooking")
include(":feature:jadwal")
include(":feature:cbt")
include(":feature:classroster")
include(":feature:directory")
include(":feature:qrscan")
include(":feature:studentcard")
include(":baselineprofile")
