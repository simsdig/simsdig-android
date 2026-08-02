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

    // No networking dependency: the feature owns no api service of its own any more — the wilayah
    // stack moved to :core:common (locationModule) along with the rest of the shared kernel.

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
