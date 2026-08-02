plugins {
    id("coreapp.android.library")
    id("coreapp.android.compose")
}

android {
    namespace = "com.android.core.designsystem"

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
    // The shared profile-field renderers take :core:common's EditProfileField as their parameter
    // type, so it has to be on the consumer's compile classpath too — hence `api`, not
    // `implementation`. Allowed by .docs/ARCHITECTURE.md (":core:designsystem → :core:common").
    api(project(":core:common"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.lottie.compose)

    testImplementation(libs.junit)
}
