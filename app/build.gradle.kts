import java.util.Properties

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use(::load)
    }
}

fun propertyOrEnv(name: String): String? =
    localProperties.getProperty(name) ?: System.getenv(name)

val releaseKeystoreFile = propertyOrEnv("KEYSTORE_FILE")
val releaseKeystorePassword = propertyOrEnv("KEYSTORE_PASSWORD")
val releaseKeyAlias = propertyOrEnv("KEY_ALIAS")
val releaseKeyPassword = propertyOrEnv("KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseKeystoreFile,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { !it.isNullOrBlank() }

plugins {
    id("coreapp.android.application")
    id("coreapp.android.compose")
    alias(libs.plugins.play.publisher)
}

// CI (GitHub Actions) provides a unique, ever-increasing build number; every Play Store
// upload needs a versionCode higher than the last, so CI builds override the local default.
val releaseVersionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 6

android {
    namespace = "com.android.coreapp"

    defaultConfig {
        applicationId = "com.simsdig.app"
        versionCode = releaseVersionCode
        versionName = "2.0.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystoreFile.orEmpty())
                storePassword = releaseKeystorePassword.orEmpty()
                keyAlias = releaseKeyAlias.orEmpty()
                keyPassword = releaseKeyPassword.orEmpty()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    flavorDimensions += "environment"
    productFlavors {
        create("development") {
            dimension = "environment"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "true")
            buildConfigField("String", "STAGING_BASE_URL", "\"https://staging-sims.sman1samarinda.sch.id/\"")
        }
        create("production") {
            dimension = "environment"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "false")
            buildConfigField("String", "STAGING_BASE_URL", "\"\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }
}

// Google Play publishing (Gradle Play Publisher). Reads the service account key from the
// ANDROID_PUBLISHER_CREDENTIALS env var (set by CI) — nothing to configure for local builds,
// and `./gradlew publishProductionReleaseBundle` simply isn't runnable without it.
play {
    defaultToAppBundles = true
    track.set(propertyOrEnv("PLAY_TRACK") ?: "alpha")
    releaseStatus.set(com.github.triplet.gradle.androidpublisher.ReleaseStatus.COMPLETED)
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:network"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:auth"))
    implementation(project(":feature:lms"))
    implementation(project(":feature:announcement"))
    implementation(project(":feature:profile"))
    implementation(project(":feature:achievement"))
    implementation(project(":feature:letter"))
    implementation(project(":feature:attendance"))
    implementation(project(":feature:extracurricular"))
    implementation(project(":feature:calendar"))
    implementation(project(":feature:roombooking"))
    implementation(project(":feature:jadwal"))
    implementation(project(":feature:cbt"))
    implementation(project(":feature:classroster"))
    implementation(project(":feature:directory"))
    implementation(project(":feature:qrscan"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.webkit)

    testImplementation(libs.bundles.unit.test)
    androidTestImplementation(libs.bundles.android.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.test.manifest)

    // Koin
    implementation(libs.bundles.koin)

    // Coil
    implementation(libs.bundles.coil)

    // Lottie
    implementation(libs.lottie.compose)

    // Location
    implementation(libs.play.services.location)

    // WorkManager — CoreApplication implements Configuration.Provider to hand it the
    // Koin-aware WorkerFactory that feature:attendance's offline punch queue needs.
    implementation(libs.androidx.work.runtime.ktx)
}
