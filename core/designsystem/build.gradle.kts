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
    // Below API 29 files are saved through the Storage Access Framework picker (SaveLocation.kt).
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.lottie.compose)

    // In-app file preview (FilePreviewDialog / PdfViewer): Coil renders the image case, OkHttp
    // fetches the PDF into the cache, and Koin supplies the asset-URL resolver at the call site.
    implementation(libs.bundles.coil)
    implementation(libs.bundles.retrofit)
    implementation(libs.bundles.koin)

    testImplementation(libs.junit)
}
