// Generates :app's baseline profile and benchmarks cold start against it (SG-486). Runs on a connected
// device or emulator only, never in Jenkins: see CONTRIBUTING.md, "Baseline profile".
plugins {
    id("coreapp.android.test")
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.android.coreapp.baselineprofile"
    targetProjectPath = ":app"

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // The team has no spare low-end phone, so the profile and the benchmark run on an emulator.
        // Its timings are indicative only; without this the benchmark refuses to run there.
        testInstrumentationRunnerArguments["androidx.benchmark.suppressErrors"] = "EMULATOR"
    }

    // Production only: its school list is the central one, long enough to scroll, while the
    // development flavor lists two build-time schools. The one profile is merged into app/src/main
    // and so ships in both flavors.
    flavorDimensions += "environment"
    productFlavors {
        create("production") { dimension = "environment" }
    }
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.junit)
    implementation(libs.androidx.benchmark.macro.junit4)
}
