package com.android.coreapp.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start with no compilation, as a fresh install without a profile starts, against cold start
 * with the baseline profile installed, as a release from this repository now starts. Signed out on the
 * production flavor (splash to the school picker), signed in on the development flavor (splash to
 * Beranda, against staging).
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun startupWithoutProfile() = signedOutStartup(CompilationMode.None())

    @Test
    fun startupWithBaselineProfile() = signedOutStartup(CompilationMode.Partial(BaselineProfileMode.Require))

    @Test
    fun signedInStartupWithoutProfile() = signedInStartup(CompilationMode.None())

    @Test
    fun signedInStartupWithBaselineProfile() = signedInStartup(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun signedOutStartup(mode: CompilationMode) {
        assumeFalse("Signed-out startup runs on the production flavor", isDevelopment)
        startup(
            mode,
            setup = {
                grantNotifications()
                pressHome()
            },
            awaitScreen = { awaitSchoolPicker() },
        )
    }

    private fun signedInStartup(mode: CompilationMode) {
        assumeTrue("Signed-in startup runs on the development flavor", isDevelopment)
        startup(
            mode,
            setup = {
                grantPermissions()
                ensureSignedIn()
                killProcess()
                pressHome()
            },
            awaitScreen = { awaitHome() },
        )
    }

    private fun startup(
        mode: CompilationMode,
        setup: MacrobenchmarkScope.() -> Unit,
        awaitScreen: MacrobenchmarkScope.() -> Unit,
    ) = rule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 10,
        setupBlock = setup,
    ) {
        startActivityAndWait()
        awaitScreen()
    }
}
