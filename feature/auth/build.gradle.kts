plugins {
    id("coreapp.android.feature")
}

android {
    namespace = "com.android.feature.auth"

    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }

    // Auth carries flavor-specific config (IS_DEVELOPMENT / STAGING_BASE_URL) consumed by the
    // splash/login ViewModels — mirrors :app / :core:network / :data. The shared "environment"
    // dimension lets :app's development/production variants resolve the matching auth variant.
    flavorDimensions += "environment"
    productFlavors {
        create("development") {
            dimension = "environment"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "true")
            buildConfigField("String", "STAGING_BASE_URL", "\"https://staging-sims.sman1samarinda.sch.id/\"")
        }
        create("production") {
            dimension = "environment"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "false")
            buildConfigField("String", "STAGING_BASE_URL", "\"\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}

dependencies {
    // Blueprint-compliant feature: depends only on :core:* (self-contained ui + session kernel).
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.navigation.compose)

    // Image loading
    implementation(libs.bundles.coil)

    // Networking — reuse the shared Retrofit/OkHttp/Gson via Koin qualifiers (no :data / :core:network dep)
    implementation(libs.bundles.retrofit)

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
