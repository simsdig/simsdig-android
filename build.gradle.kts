plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.play.publisher) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.firebase.appdistribution) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
    alias(libs.plugins.kotlinx.kover)
}

apply(from = "build_info.gradle.kts")

kover {
    currentProject {
        createVariant("coverage") { }
    }

    reports {
        filters {
            excludes {
                androidGeneratedClasses()

                annotatedBy("androidx.compose.runtime.Composable")

                classes(
                    "*ComposableSingletons*",
                    "*.di.*Module*",
                    "*.navigation.*Routes*",
                    "*NavGraph*",
                    "*.remote.dto.*",
                    "*.data.dto.*",
                )
            }
        }
    }
}

dependencies {
    kover(project(":app"))
    kover(project(":core:common"))
    kover(project(":core:network"))
    kover(project(":core:designsystem"))
    kover(project(":core:question"))
    kover(project(":core:assessment"))
    kover(project(":core:notification"))
    kover(project(":feature:auth"))
    kover(project(":feature:lms"))
    kover(project(":feature:announcement"))
    kover(project(":feature:profile"))
    kover(project(":feature:achievement"))
    kover(project(":feature:letter"))
    kover(project(":feature:attendance"))
    kover(project(":feature:extracurricular"))
    kover(project(":feature:calendar"))
    kover(project(":feature:roombooking"))
    kover(project(":feature:jadwal"))
    kover(project(":feature:cbt"))
    kover(project(":feature:classroster"))
    kover(project(":feature:directory"))
    kover(project(":feature:qrscan"))
    // No line for :baselineprofile: a com.android.test module runs on a device and has no unit tests.
}
