plugins {
    id("coreapp.android.library")
}

android {
    namespace = "com.android.core.common"

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.bundles.retrofit)
    implementation(libs.bundles.koin)
    testImplementation(libs.bundles.unit.test)
}
