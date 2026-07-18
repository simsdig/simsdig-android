plugins {
    id("coreapp.android.library")
}

android {
    namespace = "com.android.core.common"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)

    // DataStore (session/token persistence)
    implementation(libs.androidx.datastore.preferences)

    // Networking — shared kernel concerns (upload/presigned, current-user) reuse the
    // Retrofit built by :core:network via the Koin qualifier named("retrofit"). No compile
    // dependency on :core:network is required (resolved at runtime).
    implementation(libs.bundles.retrofit)

    // Koin (dataStoreModule, uploadModule, userModule)
    implementation(libs.bundles.koin)

    testImplementation(libs.bundles.unit.test)
}
