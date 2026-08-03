plugins {
    id("coreapp.android.feature")
}

android {
    namespace = "com.android.feature.qrscan"

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    // Live camera preview + per-frame analysis, and the QR decoder that runs on those frames.
    // The in-app camera is the whole point: a Core code rotates every 3 seconds, so the decode
    // and the POST have to happen in one continuous pass (~200ms), not via the stock camera app.
    implementation(libs.bundles.camerax)
    implementation(libs.mlkit.barcode.scanning)

    // Networking — reuse the shared Retrofit/OkHttp/Gson via Koin qualifiers (no :data / :core:network dep)
    implementation(libs.bundles.retrofit)

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
