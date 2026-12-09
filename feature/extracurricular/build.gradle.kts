plugins {
    id("coreapp.android.feature")
}

android {
    namespace = "com.android.feature.extracurricular"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.bundles.coil)
    implementation(libs.bundles.retrofit)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.bundles.koin)
    testImplementation(libs.bundles.unit.test)
}
