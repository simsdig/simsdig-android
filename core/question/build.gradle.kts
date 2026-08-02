plugins {
    id("coreapp.android.library")
    id("coreapp.android.compose")
}

android {
    namespace = "com.android.core.question"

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
    // Answer fields are styled with the shared tokens (Dimens/theme colors); nothing from
    // :core:designsystem leaks into this module's public API, so `implementation` is enough.
    implementation(project(":core:designsystem"))

    implementation(libs.androidx.core.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.compose.material.icons.extended)

    // Remote images inside a question stem or an answer option (CR-579).
    implementation(libs.bundles.coil)

    // Gson only for the wire DTOs: a per-type `response`/`content` payload needs JsonElement to stay
    // untyped until the paired question's type disambiguates it.
    implementation(libs.converter.gson)

    testImplementation(libs.junit)
}
