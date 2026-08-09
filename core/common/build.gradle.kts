plugins {
    id("coreapp.android.library")
}

android {
    namespace = "com.android.core.common"

    // Repositories in this module log diagnostics through android.util.Log, whose stub in the JVM
    // unit-test android.jar throws "not mocked" on every call. Returning defaults instead turns
    // those calls into no-ops, so a test can exercise a repository without also having to stand up
    // the platform logger.
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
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
