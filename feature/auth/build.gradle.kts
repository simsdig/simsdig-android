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
    // variants resolve the matching auth variant.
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
            // WEB OAuth client ID (Google Cloud project 175468438411) used as serverClientId so the
            // Google ID token's audience is trusted by the backend. Same value for both flavors.
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"175468438411-icplvpdhmedl7n0lkm3fp62glpg27bhg.apps.googleusercontent.com\"")
        }
        create("production") {
            dimension = "environment"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "false")
            buildConfigField("String", "STAGING_BASE_URL", "\"\"")
            buildConfigField("String", "LOCAL_BASE_URL", "\"\"")
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"175468438411-icplvpdhmedl7n0lkm3fp62glpg27bhg.apps.googleusercontent.com\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    // The three auth ViewModels trace the sign-in through android.util.Log, whose stub in the JVM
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

    // Networking — reuse the shared Retrofit/OkHttp/Gson via Koin qualifiers (no :data / :core:network dep)
    implementation(libs.bundles.retrofit)

    // Credential Manager — native Google sign-in (obtain a Google ID token)
    implementation(libs.bundles.credential.manager)

    // Chrome Custom Tabs — the system browser hosts the OAuth2 sign-in page (SG-4)
    implementation(libs.androidx.browser)

    // Lottie — animated login scenery (mascots, sky, stars/leaf)
    implementation(libs.lottie.compose)

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
