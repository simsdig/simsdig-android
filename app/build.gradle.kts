import com.google.firebase.appdistribution.gradle.firebaseAppDistribution
import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension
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
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.appdistribution)
    alias(libs.plugins.firebase.crashlytics)
    alias(libs.plugins.androidx.baselineprofile)
}

val appVersionCode = rootProject.extra["appVersionCode"] as Int
val appVersionName = rootProject.extra["appVersionName"] as String

android {
    namespace = "com.android.coreapp"

    defaultConfig {
        applicationId = "com.simsdig.app"
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("sharedDebug") {
            storeFile = file("debug-shared.jks")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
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
        debug {
            signingConfig = signingConfigs.getByName("sharedDebug")
            manifestPlaceholders["crashlyticsCollectionEnabled"] = "false"
        }
        release {
            manifestPlaceholders["crashlyticsCollectionEnabled"] = "true"

            configure<CrashlyticsExtension> {
                mappingFileUploadEnabled = propertyOrEnv("CRASHLYTICS_UPLOAD_MAPPING") == "true"
            }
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

            firebaseAppDistribution {
                artifactType = "APK"
                groups = "qa"
                propertyOrEnv("FIREBASE_APP_DISTRIBUTION_CREDENTIALS")?.let { serviceCredentialsFile = it }
                propertyOrEnv("FIREBASE_RELEASE_NOTES")?.let { releaseNotes = it }
            }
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

baselineProfile {
    mergeIntoMain = true
    automaticGenerationDuringBuild = false
    variants {
        create("developmentRelease") { from(project(":baselineprofile")) }
        create("productionRelease") { from(project(":baselineprofile")) }
    }
}

androidComponents {
    finalizeDsl { android ->
        android.buildTypes
            .filter { it.name.startsWith("benchmark") || it.name.startsWith("nonMinified") }
            .forEach { buildType ->
                buildType.manifestPlaceholders["crashlyticsCollectionEnabled"] = "false"
                buildType.signingConfig = android.signingConfigs.getByName("sharedDebug")
                (buildType as ExtensionAware).configure<CrashlyticsExtension> {
                    mappingFileUploadEnabled = false
                }
            }
    }
}

val playUploadTrack = propertyOrEnv("PLAY_TRACK")

play {
    defaultToAppBundles = true
    track.set(playUploadTrack ?: "alpha")
    if (playUploadTrack != null) {
        resolutionStrategy.set(com.github.triplet.gradle.androidpublisher.ResolutionStrategy.AUTO)
    }

    releaseStatus.set(com.github.triplet.gradle.androidpublisher.ReleaseStatus.COMPLETED)
}

tasks.named { it == "appDistributionUploadDevelopmentRelease" }.configureEach {
    dependsOn("assembleDevelopmentRelease")
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:network"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:notification"))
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
    implementation(project(":feature:studentcard"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.profileinstaller)

    testImplementation(libs.bundles.unit.test)
    androidTestImplementation(libs.bundles.android.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.test.manifest)

    implementation(libs.bundles.koin)
    implementation(libs.bundles.coil)
    implementation(libs.lottie.compose)
    implementation(libs.play.services.location)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)
    implementation(libs.androidx.work.runtime.ktx)
}
