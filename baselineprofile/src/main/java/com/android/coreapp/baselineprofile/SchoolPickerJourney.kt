package com.android.coreapp.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

/** The application id under test: the flavor's, set in this module's build file. */
internal const val targetPackage: String = BuildConfig.TARGET_PACKAGE

// The splash waits 2 s before it leaves, and the school list comes over the network.
internal const val SCREEN_TIMEOUT_MS = 15_000L
private const val SHEET_TIMEOUT_MS = 5_000L

// Always on the picker, whatever the field shows: a device that signed in before shows its last
// school there instead of "Pilih Sekolah".
internal const val PICKER_SUBTITLE = "Silakan pilih instansi sekolah Anda"
private const val SEARCH_PLACEHOLDER = "Cari sekolah"
private const val RETRY_LABEL = "Coba lagi"

/** The first launch asks for notifications; the dialog would cover the screens the journey taps. */
internal fun MacrobenchmarkScope.grantNotifications() {
    device.executeShellCommand("pm grant $packageName android.permission.POST_NOTIFICATIONS")
}

/** Waits past the splash until the school picker is on screen. */
internal fun MacrobenchmarkScope.awaitSchoolPicker() {
    check(device.wait(Until.hasObject(By.text(PICKER_SUBTITLE)), SCREEN_TIMEOUT_MS)) {
        "The school picker did not open. A signed-in session goes to Beranda instead: clear the app's data."
    }
}

/**
 * Opens the school list, scrolls it both ways when it is long enough to scroll, and picks [name], or
 * the first school when [name] is null. Stops before "Masuk": [ensureSignedIn] takes it from there.
 */
internal fun MacrobenchmarkScope.pickSchool(name: String? = null) {
    // The school field is the first thing to tap below the subtitle.
    val subtitleBottom = device.findObject(By.text(PICKER_SUBTITLE)).visibleBounds.bottom
    checkNotNull(device.findObjects(By.clickable(true)).firstOrNull { it.visibleBounds.top >= subtitleBottom }) {
        "The school field is missing."
    }.click()

    val search = checkNotNull(device.wait(Until.findObject(By.text(SEARCH_PLACEHOLDER)), SHEET_TIMEOUT_MS)) {
        "The school list did not open."
    }
    val searchBottom = search.visibleBounds.bottom
    fun firstRow() = device.findObjects(By.clickable(true)).firstOrNull { it.visibleBounds.top >= searchBottom }

    // Rows arrive with the network response, after the sheet itself. A failed load puts a retry button
    // below the search bar instead, which must not pass for a row.
    val deadline = System.currentTimeMillis() + SCREEN_TIMEOUT_MS
    while (firstRow() == null && System.currentTimeMillis() < deadline) device.waitForIdle()
    check(!device.hasObject(By.text(RETRY_LABEL))) { "The school list failed to load: is the device online?" }
    checkNotNull(firstRow()) { "The school list stayed empty: is the device online?" }

    // The central list held one school when this was written, too few to scroll.
    device.findObject(By.scrollable(true))?.let { list ->
        list.setGestureMargin(device.displayWidth / 5)
        list.fling(Direction.DOWN)
        device.waitForIdle()
        list.fling(Direction.UP)
        device.waitForIdle()
    }

    val school = if (name == null) firstRow() else device.findObject(By.text(name))
    checkNotNull(school) { "The school list has no \"$name\"." }.click()
    device.wait(Until.gone(By.text(SEARCH_PLACEHOLDER)), SHEET_TIMEOUT_MS)
    device.waitForIdle()
}
