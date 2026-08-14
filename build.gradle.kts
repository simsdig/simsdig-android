// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.play.publisher) apply false
    // Reads google-services.json into the resources FirebaseApp auto-init needs (AND-97).
    alias(libs.plugins.google.services) apply false
}

// Single source of truth for versionCode/versionName, plus the build-history tasks.
// Applied here (not in :app) so rootProject.extra is populated before :app is evaluated.
apply(from = "build_info.gradle.kts")