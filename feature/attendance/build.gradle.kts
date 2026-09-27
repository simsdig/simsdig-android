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
    // The periodic tap reminder opens the attendance screen through the same tap path a Core push
    // takes (PushPayload -> PushRouteResolver), so it speaks that payload's type rather than a
    // second deep-link scheme.
    implementation(project(":core:notification"))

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

    // The map card under the punch (SG-127): OpenStreetMap tiles, no API key.
    implementation(libs.osmdroid.android)

    // The in-sheet camera for a schedule that requires a photo (SG-127): a live front-camera
    // viewfinder with a face guide, which the stock camera app cannot draw.
    implementation(libs.bundles.camerax)

    // Offline punch queue — replays a check-in/out made while offline once connectivity returns
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.bundles.unit.test)
}
