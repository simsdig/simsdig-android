plugins {
    id("coreapp.android.library")
}

android {
    namespace = "com.android.core.network"

    flavorDimensions += "environment"
    productFlavors {
        create("development") {
            dimension = "environment"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "true")
            buildConfigField("String", "BASE_URL", "\"https://staging-sims.sman1samarinda.sch.id/\"")
            buildConfigField("String", "SCHOOL_DIRECTORY_URL", "\"https://simsdig.janjianaja.net/\"")
        }
        create("production") {
            dimension = "environment"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "false")
            buildConfigField("String", "BASE_URL", "\"http://localhost/\"")
            buildConfigField("String", "SCHOOL_DIRECTORY_URL", "\"https://simsdig.janjianaja.net/\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:common"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.bundles.retrofit)
    implementation(libs.bundles.koin)
    testImplementation(libs.bundles.unit.test)
}
