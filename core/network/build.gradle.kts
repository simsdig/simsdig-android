plugins {
    id("coreapp.android.library")
}

android {
    namespace = "com.android.core.network"

    // SCHOOL_DIRECTORY_URL is the central host every installed app is baked with (SG-4). It is the
    // one address that is NOT a school: it serves the school list the picker reads, so it carries
    // the same value in both flavors and is never rewritten by DynamicBaseUrlInterceptor. Which of
    // the schools it lists a build may sign into is decided in :feature:auth, not here.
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

    // Retrofit / OkHttp / Gson
    implementation(libs.bundles.retrofit)

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
