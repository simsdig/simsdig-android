plugins {
    id("coreapp.android.library")
    id("coreapp.android.compose")
}

android {
    namespace = "com.android.core.assessment"
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(project(":core:common"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.converter.gson)
    implementation(libs.play.services.location)
    implementation(libs.bundles.koin)
    testImplementation(libs.bundles.unit.test)
}
