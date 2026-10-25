plugins {
    id("coreapp.android.feature")
}

android {
    namespace = "com.android.feature.cbt"

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")

        // Google Cloud project number the Play Integrity Standard API mints tokens against
        // (AND-66). 0 means "not provisioned": no token is requested at all and attempt start goes
        // out without one, which CR-539 accepts and records as unverified rather than refusing.
        // Deliberately left at 0 until the Cloud project, Play Console linkage and service account
        // from CR-539 exist — a request against an unlinked project would only cost every start a
        // few seconds of timeout for a token the server can't decode anyway. The app's own Cloud
        // project is 175468438411 (see :feature:auth's GOOGLE_WEB_CLIENT_ID); flip this to that
        // number once the Play Integrity API is enabled on it and the gate starts biting with no
        // other app change.
        buildConfigField("long", "PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER", "0L")
    }

    buildFeatures {
        buildConfig = true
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
    // Lockdown, app-leave reporting and the passcode field, shared by exams and strict quizzes.
    implementation(project(":core:assessment"))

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

    // Play Integrity (AND-66): the one integrity signal the student can't patch out of the APK,
    // since the verdict is signed by Play services and decoded server-side (CR-539).
    implementation(libs.play.integrity)

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
