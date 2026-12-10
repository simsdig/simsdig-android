plugins {
    id("coreapp.android.library")
}

android {
    namespace = "com.android.core.notification"
}

dependencies {
    implementation(project(":core:common"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.bundles.retrofit)
    implementation(libs.bundles.koin)
    testImplementation(libs.bundles.unit.test)
}
