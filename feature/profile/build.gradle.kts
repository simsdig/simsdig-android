plugins {
    id("coreapp.android.feature")
}

android {
    namespace = "com.android.feature.profile"

    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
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
    // Blueprint-compliant feature: depends only on :core:* (self-contained domain/data/ui).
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

    implementation(libs.androidx.compose.material.icons.extended)

    // Networking for Keamanan Akun (SG-13) — reuse the shared Retrofit/OkHttp/Gson via Koin
    // qualifiers (no :data / :core:network dep). The wilayah stack stays in :core:common.
    implementation(libs.bundles.retrofit)

    // Custom Tabs: adding a passkey and linking Google or Apple happen on the web page (SG-13)
    implementation(libs.androidx.browser)

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
