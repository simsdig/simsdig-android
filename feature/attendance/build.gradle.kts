plugins {
    id("coreapp.android.feature")
}

android {
    namespace = "com.android.feature.attendance"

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
    implementation(libs.androidx.compose.material.icons.extended)

    // Image loading
    implementation(libs.bundles.coil)

    // Networking — reuse the shared Retrofit/OkHttp/Gson via Koin qualifiers (no :data / :core:network dep)
    implementation(libs.bundles.retrofit)

    // Koin
    implementation(libs.bundles.koin)

    // GPS — FusedLocationProviderClient used by LocationService
    implementation(libs.play.services.location)

    // Offline punch queue — replays a check-in/out made while offline once connectivity returns
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)

    // Camera preview + QR decoding for lesson-attendance scanning
    implementation(libs.bundles.camerax)
    implementation(libs.mlkit.barcode.scanning)

    testImplementation(libs.bundles.unit.test)
}
