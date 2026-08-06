plugins {
    id("coreapp.android.library")
}

android {
    namespace = "com.android.core.notification"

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
    // PushTokenLifecycle (the contract this module implements), AuthTokenProvider and Resource.
    implementation(project(":core:common"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)

    // FCM: the token registry plus the service that receives pushes and token rotations.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    // Networking — reuse the shared Retrofit/OkHttp/Gson via the Koin qualifier named("retrofit"),
    // exactly like the other non-:core:network modules (no compile dependency needed).
    implementation(libs.bundles.retrofit)

    // Koin
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
