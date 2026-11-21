package com.android.coreapp.baselineprofile

import android.graphics.Rect
import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.Properties

/** Only the development flavor signs in: staging is the one host with a test account (SG-516). */
internal val isDevelopment: Boolean = targetPackage.endsWith(".dev")

private const val ACCOUNT_ASSET = "benchmark-account.properties"
private const val STAGING_SCHOOL = "STAGING - SMAN 1 Samarinda"
private const val CALLBACK_HOST = "simsdig.janjianaja.net"

// Always on Beranda, whatever the account's role or the day's data.
private const val HOME_ANCHOR = "Layanan Utama"
private const val WHATS_NEW_DISMISS = "Mengerti"

// The sign-in page on the Core host (resource ids of its form fields) and its error for a bad account.
private const val USERNAME_FIELD = "identifier"
private const val PASSWORD_FIELD = "password"
private const val SIGN_IN_BUTTON = "Masuk"
private const val WRONG_CREDENTIALS = "password salah"
private const val PAGE_SETTLE_MS = 3_000L
private const val POLL_MS = 250L

// The sign-in page loads in a cold browser, and the callback then exchanges the code over the network.
private const val SIGN_IN_TIMEOUT_MS = 60_000L

// Presensi: the top bar action that is there for every role, and the map once it has a position.
private const val ATTENDANCE_TILE = "Presensi"
private const val ATTENDANCE_READY = "Riwayat presensi"
private const val MAP_LOADING = "Memuat peta"

/**
 * Grants what the journeys would otherwise stop at a dialog for: notifications, and location for
 * Presensi. Also approves the sign-in callback link for the app, in case the emulator could not verify
 * it against assetlinks.json at install time.
 */
internal fun MacrobenchmarkScope.grantPermissions() {
    grantNotifications()
    device.executeShellCommand("pm grant $packageName android.permission.ACCESS_FINE_LOCATION")
    device.executeShellCommand("pm grant $packageName android.permission.ACCESS_COARSE_LOCATION")
    device.executeShellCommand("pm set-app-links-user-selection --user cur --package $packageName true $CALLBACK_HOST")
}

/**
 * Leaves the app on Beranda with a session. Signs in through the browser with the staging test account
 * only when the app opens on the school picker, so a device that signed in before skips it.
 *
 * The account's username and password never appear in a message here: a failure says what went wrong,
 * not with what.
 */
internal fun MacrobenchmarkScope.ensureSignedIn() {
    pressHome()
    startActivityAndWait()
    val deadline = System.currentTimeMillis() + SCREEN_TIMEOUT_MS
    while (System.currentTimeMillis() < deadline) {
        if (device.wait(Until.hasObject(By.text(HOME_ANCHOR)), POLL_MS)) return
        if (device.hasObject(By.text(PICKER_SUBTITLE))) break
    }
    awaitSchoolPicker()

    val account = checkNotNull(benchmarkAccount()) {
        "No staging test account: set benchmark.username and benchmark.password in local.properties."
    }
    val username = account.getProperty("username")
    val password = account.getProperty("password")

    pickSchool(STAGING_SCHOOL)
    checkNotNull(device.findObject(By.text(SIGN_IN_BUTTON).pkg(packageName))) { "The Masuk button is missing." }.click()

    check(device.wait(Until.hasObject(By.res(USERNAME_FIELD)), SIGN_IN_TIMEOUT_MS)) {
        "The sign-in page did not open in the browser."
    }
    // The form shows before the page's scripts (the Turnstile check among them) finish loading.
    device.waitForIdle()
    Thread.sleep(PAGE_SETTLE_MS)
    check(device.hasObject(By.res(PASSWORD_FIELD))) { "The sign-in page has no password field." }
    checkNotNull(device.findObject(By.res(USERNAME_FIELD))) { "The sign-in page has no username field." }.click()
    typeQuietly(username)
    // Tab, not a tap: once the keyboard is up, it and the passkey bar cover the password field.
    device.pressKeyCode(KeyEvent.KEYCODE_TAB)
    typeQuietly(password)
    device.pressEnter()

    val signedIn = device.wait(Until.hasObject(By.text(HOME_ANCHOR).pkg(packageName)), SIGN_IN_TIMEOUT_MS)
    check(signedIn) {
        if (device.hasObject(By.textContains(WRONG_CREDENTIALS))) {
            "Staging rejected the test account in local.properties."
        } else {
            "The app did not reach Beranda after sign-in: is the callback link verified for $packageName?"
        }
    }
}

/**
 * Types [text] into the focused field as key events. Not [UiObject2.setText] or `input text`: both
 * write the text to logcat, and this is the account's password.
 */
private fun typeQuietly(text: String) {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val events = checkNotNull(KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(text.toCharArray())) {
        "The test account has a character the virtual keyboard cannot type."
    }
    events.forEach { automation.injectInputEvent(KeyEvent.changeTimeRepeat(it, SystemClock.uptimeMillis(), 0), true) }
}

/** The account `writeBenchmarkAccount` packs into this test APK, or null when local.properties has none. */
private fun benchmarkAccount(): Properties? = runCatching {
    InstrumentationRegistry.getInstrumentation().context.assets.open(ACCOUNT_ASSET).use { stream ->
        Properties().apply { load(stream) }
    }
}.getOrNull()

/** Waits for Beranda, dismissing the What's new dialog a new version shows once. */
internal fun MacrobenchmarkScope.awaitHome() {
    check(device.wait(Until.hasObject(By.text(HOME_ANCHOR)), SCREEN_TIMEOUT_MS)) {
        "Beranda did not open: the session may have expired. Clear the app's data to sign in again."
    }
    device.findObject(By.text(WHATS_NEW_DISMISS))?.let {
        it.click()
        device.wait(Until.gone(By.text(WHATS_NEW_DISMISS)), SCREEN_TIMEOUT_MS)
    }
}

/** Scrolls Beranda to its end and back, which composes every section below the menu tiles. */
internal fun MacrobenchmarkScope.browseHome() {
    awaitHome()
    // Beranda nests horizontal rows inside the page; the page is the largest scrollable.
    val page = device.findObjects(By.scrollable(true)).maxByOrNull { it.visibleBounds.area() } ?: return
    page.setGestureMargin(device.displayWidth / 5)
    page.fling(Direction.DOWN)
    device.waitForIdle()
    page.fling(Direction.UP)
    device.waitForIdle()
}

/**
 * Opens Presensi from Beranda, waits for the user's status and the map, and goes back. Never touches
 * the check-in or check-out button, so no attendance record is written.
 */
internal fun MacrobenchmarkScope.openAttendance() {
    tile(ATTENDANCE_TILE).click()
    check(device.wait(Until.hasObject(By.desc(ATTENDANCE_READY)), SCREEN_TIMEOUT_MS)) { "Presensi did not open." }
    device.wait(Until.gone(By.desc(MAP_LOADING)), SCREEN_TIMEOUT_MS)
    device.waitForIdle()
    device.pressBack()
    awaitHome()
}

private fun MacrobenchmarkScope.tile(name: String): UiObject2 =
    checkNotNull(device.findObject(By.desc(name).clickable(true)) ?: device.findObject(By.desc(name))) {
        "Beranda has no $name tile: the test account needs access to it."
    }

private fun Rect.area() = width() * height()
