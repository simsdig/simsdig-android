plugins {
    `kotlin-dsl`
}

group = "com.android.coreapp.buildlogic"

// AGP/Kotlin/Compose/Kover plugin artifacts are compileOnly here: the convention plugins only
// reference their DSL types. The actual plugin implementations come from the root build's
// `plugins { ... }` classpath at runtime.
dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.compiler.gradlePlugin)
    compileOnly(libs.kover.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidLibrary") {
            id = "coreapp.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidApplication") {
            id = "coreapp.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidCompose") {
            id = "coreapp.android.compose"
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("androidTest") {
            id = "coreapp.android.test"
            implementationClass = "AndroidTestConventionPlugin"
        }
        register("androidFeature") {
            id = "coreapp.android.feature"
            implementationClass = "AndroidFeatureConventionPlugin"
        }
    }
}
