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
    // Turns google-services.json into the resources FirebaseApp auto-init reads at startup (AND-97).
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.appdistribution)
    alias(libs.plugins.firebase.crashlytics)
    // Packages the startup profile :baselineprofile generates into every release (SG-486).
    alias(libs.plugins.androidx.baselineprofile)
}

// The version lives in build_info.gradle.kts at the root, not here, so local builds, CI,
// CHANGELOG and the release tag all use the same number. See CONTRIBUTING.md.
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
        // Every machine signs debug builds with this one committed key, so the OAuth callback App
        // Link verifies for com.simsdig.app.dev everywhere: its SHA-256 is listed on the central
        // host's assetlinks.json (SG-296). Debug only; release never falls back to it.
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
        // A debug build's crash is the developer's own and would only bury real ones, so Crashlytics
        // collects from release builds alone, in both flavors (SG-316). Read by the manifest.
        debug {
            signingConfig = signingConfigs.getByName("sharedDebug")
            manifestPlaceholders["crashlyticsCollectionEnabled"] = "false"
        }
        release {
            manifestPlaceholders["crashlyticsCollectionEnabled"] = "true"
            // Only a build that reaches phones needs its mapping in Crashlytics, so only the Jenkins stages that ship one
            // set CRASHLYTICS_UPLOAD_MAPPING. Every other release build, the local gate and the PR gate included, stays
            // offline and never fails on a Firebase outage.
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

            // QA installs this flavor from Firebase App Tester (SG-116). Only this flavor is
            // configured: production reaches testers through Play alpha, one flavor per channel.
            // The appId is read from google-services.json. CI sets both variables and runs
            // `appDistributionUploadDevelopmentRelease`; see the Distribute stage in Jenkinsfile. The credentials variable holds the PATH of the
            // service account key, not the key itself.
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

// One profile, merged into src/main so both flavors ship it: production records the signed-out
// journey, development the signed-in ones against staging (SG-516). Generated by hand on a device
// (CONTRIBUTING.md, "Baseline profile"), so no Jenkins build ever waits on an emulator.
baselineProfile {
    mergeIntoMain = true
    automaticGenerationDuringBuild = false
    variants {
        create("developmentRelease") { from(project(":baselineprofile")) }
        create("productionRelease") { from(project(":baselineprofile")) }
    }
}

// The plugin copies release into benchmarkRelease and nonMinifiedRelease, which only ever reach a test
// device: they report no crashes and send no R8 mapping to Crashlytics, so production's dashboard
// holds real users only. They sign with sharedDebug, the key assetlinks.json lists for
// com.simsdig.app.dev, so the OAuth callback reaches the signed-in journeys (SG-516); the plugin would
// otherwise sign with this machine's own debug key. Runs after the plugin has added them.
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

// Google Play publishing (Gradle Play Publisher). Reads the service account key from the
// ANDROID_PUBLISHER_CREDENTIALS env var (set by CI) — nothing to configure for local builds,
// and `./gradlew publishProductionReleaseBundle` simply isn't runnable without it.
//
// Naming note: "Production" in that task name is the *flavor* name, not a Play Store track.
// The track is set separately through PLAY_TRACK. Only `develop` uploads from here, to alpha;
// `main` uploads nothing at all — it promotes the artifact alpha already holds, so its rollout
// is decided by the promote stage in Jenkinsfile, not by this file.
//
// PLAY_TRACK is set only by the Jenkins stage that uploads. AUTO asks Play for the next free
// versionCode while building the bundle, which needs the service account, so every other build
// (a release APK on a pull request, the bundle main builds for its mapping) stays offline and
// keeps appVersionCode.
//
// No releaseName here: the code Play accepted is known only after the upload, and a provider of it
// is queried while Gradle configures. Jenkins names the release right after the upload, and a
// promotion sets no name, so production keeps that one.
val playUploadTrack = propertyOrEnv("PLAY_TRACK")

play {
    defaultToAppBundles = true
    track.set(playUploadTrack ?: "alpha")
    if (playUploadTrack != null) {
        resolutionStrategy.set(com.github.triplet.gradle.androidpublisher.ResolutionStrategy.AUTO)
    }

    // Every upload this file performs is a full rollout, because every upload this file
    // performs goes to a tester track, and testers need everything.
    //
    // The staged 20% rollout has moved out of here on purpose. It belongs to a promotion,
    // not an upload, so it is the promote stage in Jenkinsfile that passes --user-fraction to
    // promoteProductionReleaseArtifact — from the SECOND production release onward. The first
    // one is promoted with --release-status completed, because Play refuses a staged rollout on
    // an app's first production release. A userFraction left here would pin a percentage onto
    // exactly that release, the one the pipeline is asking Play to complete in full.
    releaseStatus.set(com.github.triplet.gradle.androidpublisher.ReleaseStatus.COMPLETED)
}

// The plugin's upload task does not depend on the APK it uploads. Run alone, or in parallel
// with the assemble under the configuration cache, it would send whatever APK an earlier build
// left behind. Here it always builds its own first (SG-116).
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

    // Koin
    implementation(libs.bundles.koin)

    // Coil
    implementation(libs.bundles.coil)

    // Lottie
    implementation(libs.lottie.compose)

    // Location
    implementation(libs.play.services.location)

    // Crashlytics
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)

    // WorkManager — CoreApplication implements Configuration.Provider to hand it the
    // Koin-aware WorkerFactory that feature:attendance's offline punch queue needs.
    implementation(libs.androidx.work.runtime.ktx)
}
