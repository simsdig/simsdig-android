plugins {
    id("coreapp.android.library")
    id("coreapp.android.compose")
}

android {
    namespace = "com.android.core.assessment"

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
    // PasscodeField is styled with the shared tokens; nothing from :core:designsystem leaks into
    // this module's public API, so `implementation` is enough.
    implementation(project(":core:designsystem"))

    implementation(libs.androidx.core.ktx)
    // LocalActivity for the lockdown, LocalLifecycleOwner for the leave observer.
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // LeaveReporter runs its reports in the caller's scope and reads their Resource.
    implementation(libs.kotlinx.coroutines.core)
    implementation(project(":core:common"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.compose.material.icons.extended)

    // Gson only for @SerializedName on the app-switch result DTO both assessments receive.
    implementation(libs.converter.gson)

    testImplementation(libs.bundles.unit.test)
}
