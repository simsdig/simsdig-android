plugins {
    id("coreapp.android.feature")
}

android {
    namespace = "com.android.feature.auth"

    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }

    // Auth carries flavor-specific config (IS_DEVELOPMENT / STAGING_BASE_URL / LOCAL_BASE_URL)
    // consumed by the school picker and the splash/login ViewModels — mirrors :app /
    // :core:network / :data. The shared "environment" dimension lets :app's development/production
    // variants resolve the matching auth variant. IS_DEVELOPMENT is also what decides where the
    // school list comes from (SG-4): the central host on production, the two servers named below on
    // development.
    flavorDimensions += "environment"
    productFlavors {
        create("development") {
            dimension = "environment"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "true")
            buildConfigField("String", "STAGING_BASE_URL", "\"https://staging-sims.sman1samarinda.sch.id/\"")
            // A Core server running on the LAN, offered as a second entry in the school picker so a
            // development build can be pointed at a work-in-progress backend without a new build.
            // Plain http, and reachable only from inside the network — see the cleartext opt-in in
            // app/src/development/AndroidManifest.xml.
            buildConfigField("String", "LOCAL_BASE_URL", "\"http://10.2.0.6:3000/\"")
        }
        create("production") {
            dimension = "environment"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "false")
            buildConfigField("String", "STAGING_BASE_URL", "\"\"")
            buildConfigField("String", "LOCAL_BASE_URL", "\"\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    // Both auth ViewModels trace the sign-in through android.util.Log, whose stub in the JVM
    // unit-test android.jar throws "not mocked" on every call. Returning defaults instead turns
    // those calls into no-ops, so a test can follow the flow without standing up the platform
    // logger. Same reason as :core:common.
    testOptions {
        unitTests.isReturnDefaultValues = true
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

    // Chrome Custom Tabs — the system browser hosts the OAuth2 sign-in page (SG-4)
    implementation(libs.androidx.browser)

    // Lottie — animated login scenery (mascots, sky, stars/leaf)
    implementation(libs.lottie.compose)

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
