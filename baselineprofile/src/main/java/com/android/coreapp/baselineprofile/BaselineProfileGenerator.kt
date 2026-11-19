package com.android.coreapp.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the journey reachable without a session: cold start, the splash, the school picker and its
 * list. Journeys behind sign-in follow in SG-516.
 *
 * Run `./gradlew :app:generateBaselineProfile`; the profile lands in
 * `app/src/main/generated/baselineProfiles/` and is committed.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = targetPackage, includeInStartupProfile = false) {
        grantNotifications()
        pressHome()
        startActivityAndWait()
        awaitSchoolPicker()
        pickSchool()
    }
}
