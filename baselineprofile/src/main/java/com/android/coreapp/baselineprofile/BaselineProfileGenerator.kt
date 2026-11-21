package com.android.coreapp.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the journeys the profile covers. The production flavor records what runs without a session:
 * cold start, the splash, the school picker and its list (SG-486). The development flavor signs in to
 * staging once and records cold start into Beranda, Beranda itself and Presensi (SG-516).
 *
 * Run `./gradlew :app:generateBaselineProfile`; both flavors' rules merge into
 * `app/src/main/generated/baselineProfiles/` and are committed.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generateSignedOut() {
        assumeFalse("The signed-out journey runs on the production flavor", isDevelopment)
        rule.collect(packageName = targetPackage, includeInStartupProfile = false) {
            grantNotifications()
            pressHome()
            startActivityAndWait()
            awaitSchoolPicker()
            pickSchool()
        }
    }

    @Test
    fun generateSignedIn() {
        assumeTrue("The signed-in journeys run on the development flavor", isDevelopment)
        rule.collect(packageName = targetPackage, includeInStartupProfile = false) {
            grantPermissions()
            ensureSignedIn()
            killProcess()
            startActivityAndWait()
            browseHome()
            openAttendance()
        }
    }
}
