plugins {
    id("coreapp.android.feature")
}

android {
    namespace = "com.android.feature.lms"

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
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    // Question model + answer-field renderers, shared with :feature:cbt's exam runner — quizzes and
    // exams speak the same Question JSON contract (CR-422).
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

    // Image loading
    implementation(libs.bundles.coil)

    // Lottie — success/celebration overlay animations
    implementation(libs.lottie.compose)

    // Networking — reuse the shared Retrofit/OkHttp/Gson via Koin qualifiers (no :data dep)
    implementation(libs.bundles.retrofit)

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
