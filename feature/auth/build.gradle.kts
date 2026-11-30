plugins {
    id("coreapp.android.feature")
}

android {
    namespace = "com.android.feature.auth"

    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }

    flavorDimensions += "environment"
    productFlavors {
        create("development") {
            dimension = "environment"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "true")
            buildConfigField("String", "STAGING_BASE_URL", "\"https://staging-sims.sman1samarinda.sch.id/\"")
            buildConfigField("String", "LOCAL_BASE_URL", "\"http://10.2.0.6:3000/\"")
        }
        create("production") {
            dimension = "environment"
            buildConfigField("Boolean", "IS_DEVELOPMENT", "false")
            buildConfigField("String", "STAGING_BASE_URL", "\"\"")
            buildConfigField("String", "LOCAL_BASE_URL", "\"\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.bundles.coil)
    implementation(libs.androidx.browser)
    implementation(libs.bundles.koin)
    testImplementation(libs.bundles.unit.test)
}
