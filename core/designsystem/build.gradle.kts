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
    // `implementation`. A :core module may depend on another :core module.
    api(project(":core:common"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    // The only module that may compile against the window size class library (SG-32); everything
    // else reads the bucket through com.android.core.designsystem.adaptive.rememberWindowWidth().
    implementation(libs.androidx.material3.windowsizeclass)
    implementation(libs.lottie.compose)

    // In-app file preview (FilePreviewDialog / PdfViewer): Coil renders the image case, OkHttp
    // fetches the PDF into the cache, and Koin supplies the asset-URL resolver at the call site.
    implementation(libs.bundles.coil)
    implementation(libs.bundles.retrofit)
    implementation(libs.bundles.koin)

    testImplementation(libs.junit)
}
