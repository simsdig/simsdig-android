import java.util.Properties

// Generates :app's baseline profile and benchmarks cold start against it (SG-486, SG-516). Runs on a
// connected device or emulator only, never in Jenkins: see CONTRIBUTING.md, "Baseline profile".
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

    // production records the signed-out journey: its school list is the central one. development
    // records the signed-in journeys against staging, the only host with a test account. Both
    // profiles merge into app/src/main and so ship in both flavors. TARGET_PACKAGE is the flavor's
    // application id, which the instrumentation does not otherwise tell the test.
    flavorDimensions += "environment"
    productFlavors {
        create("development") {
            dimension = "environment"
            buildConfigField("String", "TARGET_PACKAGE", "\"com.simsdig.app.dev\"")
        }
        create("production") {
            dimension = "environment"
            buildConfigField("String", "TARGET_PACKAGE", "\"com.simsdig.app\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.junit)
    implementation(libs.androidx.benchmark.macro.junit4)
}

// The staging test account the signed-in journeys sign in with (SG-516), copied from local.properties
// into an asset of this test APK at execution time. Not an instrumentation argument: `am instrument -e`
// lands in logcat (adbd logs the command) and in the test runner's log. The asset stays in build/ and
// on the test device, and the value never enters the configuration cache.
abstract class WriteBenchmarkAccount : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val localProperties: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun write() {
        val source = Properties()
        localProperties.files.filter { it.isFile }.forEach { file -> file.inputStream().use(source::load) }
        val out = outputDir.get().asFile.apply {
            deleteRecursively()
            mkdirs()
        }
        val username = source.getProperty("benchmark.username")
        val password = source.getProperty("benchmark.password")
        if (username.isNullOrBlank() || password.isNullOrBlank()) return
        val account = Properties().apply {
            setProperty("username", username)
            setProperty("password", password)
        }
        out.resolve("benchmark-account.properties").outputStream().use { account.store(it, null) }
    }
}

val writeBenchmarkAccount = tasks.register<WriteBenchmarkAccount>("writeBenchmarkAccount") {
    localProperties.from(rootProject.file("local.properties"))
    outputDir.set(layout.buildDirectory.dir("generated/benchmarkAccount"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(writeBenchmarkAccount, WriteBenchmarkAccount::outputDir)
    }
}
