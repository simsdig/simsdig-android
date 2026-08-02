plugins {
    id("coreapp.android.feature")
}

android {
    namespace = "com.android.feature.cbt"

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
    // Question model + answer-field renderers, shared with :feature:lms's quiz flow — exams and
    // quizzes speak the same Question JSON contract (CR-422).
    implementation(project(":core:question"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    // Remote images inside a question stem or an answer option (CR-579 rich options, AND-71).
    implementation(libs.bundles.coil)

    // Networking — reuse the shared Retrofit/OkHttp/Gson via Koin qualifiers (no :data / :core:network dep)
    implementation(libs.bundles.retrofit)

    // DataStore — reuse the shared DataStore<Preferences> instance from core.common.di.dataStoreModule
    // (device-id persistence for exam attempt device binding, AND-48).
    implementation(libs.androidx.datastore.preferences)

    // Front-camera webcam frame capture for exam proctoring (AND-52); no preview UI, ImageCapture only.
    implementation(libs.bundles.camerax)

    // GPS fix for exam location reporting (AND-53), same dep as feature/attendance's LocationService.
    implementation(libs.play.services.location)

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
