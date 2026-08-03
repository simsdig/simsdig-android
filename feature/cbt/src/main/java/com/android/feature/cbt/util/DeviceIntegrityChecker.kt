package com.android.feature.cbt.util

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.ApplicationInfo
import android.database.ContentObserver
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.Display
import android.view.accessibility.AccessibilityManager
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegritySignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.io.File

/**
 * The offline, client-side half of the exam device-integrity gate (AND-64 + AND-65): emulators,
 * rooted devices, active USB/wireless debugging, remote-control accessibility services and
 * external/virtual displays. A `Context`-backed utility like [LocationService], wired the same way
 * in `CbtModule`.
 *
 * Everything here is a heuristic running inside an APK the student controls, and deleting these
 * checks from a decompiled-and-rebuilt APK takes minutes. That is expected: this is the cheap layer
 * that catches ordinary students today and works with no network, while the layer that can't be
 * patched out is the Play Integrity verdict Google signs and CR-539 verifies server-side
 * ([PlayIntegrityProvider]).
 *
 * Two deliberate restraints, because a false positive costs a student their exam:
 * - Emulator detection combines signals instead of trusting any single one — a missing gyroscope or
 *   a `generic` brand alone is a budget phone as often as it is an emulator, so those only count
 *   towards a threshold, while a `goldfish` kernel or a `/dev/qemu_pipe` is conclusive on its own.
 * - Root detection stays deliberately shallow (`su`, Magisk, `test-keys`). Xposed/Frida detection is
 *   an arms race left to Play Integrity rather than fought in-app.
 *
 * The one thing this must never do is block a student who legitimately depends on an accessibility
 * service — see [isRemoteControlCapable].
 */
class DeviceIntegrityChecker(private val context: Context) {

    /**
     * Every signal currently tripped, in the order the milestone treats them. Empty means clean —
     * which is itself worth sending: CR-539 stores an empty `integritySignals` array as a positive
     * "client says clean" claim, and a claim that contradicts Google's verdict is the signature of
     * a patched build.
     *
     * Blocking: stats a dozen paths and queries the package manager, so call it off the main
     * thread ([observe] already does).
     */
    fun check(): List<ExamIntegrityFinding> = buildList {
        if (isEmulator()) add(ExamIntegrityFinding(ExamIntegritySignal.EMULATOR))
        rootDetail()?.let { add(ExamIntegrityFinding(ExamIntegritySignal.ROOT, it)) }
        debuggingDetail()?.let { add(ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING, it)) }
        addAll(checkRemoteAccess())
    }

    /** The subset that can appear or disappear mid-attempt without the device changing (AND-65). */
    fun checkRemoteAccess(): List<ExamIntegrityFinding> = buildList {
        remoteControlServicePackage()?.let {
            add(ExamIntegrityFinding(ExamIntegritySignal.ACCESSIBILITY_SERVICE, it))
        }
        externalDisplayName()?.let { add(ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY, it)) }
    }

    /**
     * [check] re-run whenever something that feeds it changes, for the duration of an attempt.
     *
     * Event-driven rather than polled: the three things that can realistically change while the
     * student sits there each have a system callback — a display attached or detached, the enabled
     * accessibility services list, and the debugging switches — so a poll loop would only add
     * wake-ups without catching anything sooner. Screen recording is the exception and is handled in
     * the UI layer, since `WindowManager.addScreenRecordingCallback` needs a window rather than the
     * application context this class holds.
     *
     * Emits once immediately on collection, so the caller doesn't need a separate initial [check].
     * The system callbacks land on the main looper but only signal; [check] itself runs off it,
     * since it stats a dozen paths and queries the package manager.
     */
    fun observe(): Flow<List<ExamIntegrityFinding>> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val signal = { trySend(Unit) }

        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) { signal() }
            override fun onDisplayRemoved(displayId: Int) { signal() }
            override fun onDisplayChanged(displayId: Int) { signal() }
        }
        displayManager?.registerDisplayListener(displayListener, handler)

        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) { signal() }
        }
        val watchedSettings = listOf(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
            Settings.Global.getUriFor(Settings.Global.ADB_ENABLED),
            Settings.Global.getUriFor(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
            Settings.Global.getUriFor(ADB_WIFI_ENABLED),
        )
        watchedSettings.forEach { uri ->
            runCatching { context.contentResolver.registerContentObserver(uri, false, observer) }
        }

        signal()

        awaitClose {
            displayManager?.unregisterDisplayListener(displayListener)
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }.conflate().map { check() }.flowOn(Dispatchers.IO)

    // ---------------------------------------------------------------------------------------
    // Emulator
    // ---------------------------------------------------------------------------------------

    /** Conclusive on any strong signal, otherwise on two independent weak ones. */
    private fun isEmulator(): Boolean = hasStrongEmulatorSignal() || weakEmulatorSignalCount() >= 2

    private fun hasStrongEmulatorSignal(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val product = Build.PRODUCT.lowercase()
        val hardware = Build.HARDWARE.lowercase()

        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            fingerprint.contains("emulator") ||
            fingerprint.contains("genymotion") ||
            EMULATOR_MODEL_MARKERS.any { model.contains(it) } ||
            Build.MANUFACTURER.contains("Genymotion", ignoreCase = true) ||
            product.startsWith("sdk_") ||
            product in EMULATOR_PRODUCTS ||
            hardware in EMULATOR_HARDWARE ||
            EMULATOR_FILES.any { fileExists(it) } ||
            // Every real Android phone ships an accelerometer; the AOSP emulator ships none by
            // default. Missing gyroscope/light sensors, by contrast, are ordinary on budget
            // hardware, so those only count as weak signals below.
            !hasSensor(Sensor.TYPE_ACCELEROMETER) ||
            (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
    }

    private fun weakEmulatorSignalCount(): Int {
        var count = 0
        if (Build.BRAND.startsWith("generic")) count++
        if (Build.DEVICE.startsWith("generic")) count++
        if (!hasSensor(Sensor.TYPE_GYROSCOPE) || !hasSensor(Sensor.TYPE_LIGHT)) count++
        if (networkOperatorName().equals("Android", ignoreCase = true)) count++
        return count
    }

    private fun hasSensor(type: Int): Boolean {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return true
        return manager.getDefaultSensor(type) != null
    }

    /** No permission required for the operator *name* (unlike the subscriber id / line number). */
    private fun networkOperatorName(): String? =
        (context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)?.networkOperatorName

    // ---------------------------------------------------------------------------------------
    // Root
    // ---------------------------------------------------------------------------------------

    private fun rootDetail(): String? {
        SU_PATHS.firstOrNull { fileExists(it) }?.let { return it }
        MAGISK_PATHS.firstOrNull { fileExists(it) }?.let { return it }
        // A ROM signed with the public AOSP test keys rather than a vendor's own release keys.
        // Listed by AND-64; it is the weakest of the three and the one that can misfire on an
        // oddly-built budget ROM, which is part of why enforcement is gated on the exam's
        // enforceIntegrity flag rather than applied to every exam.
        if (Build.TAGS?.contains("test-keys") == true) return "test-keys"
        return null
    }

    // ---------------------------------------------------------------------------------------
    // Debugging
    // ---------------------------------------------------------------------------------------

    /**
     * scrcpy and Vysor mirror and control the screen over ADB as the shell user, which no window
     * flag of ours applies to — so the switch that lets them in is what gets blocked, since the
     * mirroring itself is invisible to us.
     */
    private fun debuggingDetail(): String? {
        val on = buildList {
            if (globalFlag(Settings.Global.ADB_ENABLED)) add("adb")
            if (globalFlag(ADB_WIFI_ENABLED)) add("adb_wifi")
            if (globalFlag(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)) add("developer_options")
            // AND-64 asks for BuildConfig.DEBUG; the app's own debuggable flag says the same thing
            // about the installed build without this module needing to reason about which variant
            // it was compiled into.
            if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) add("debuggable_build")
        }
        return on.takeIf { it.isNotEmpty() }?.joinToString(",")
    }

    private fun globalFlag(name: String): Boolean =
        runCatching { Settings.Global.getInt(context.contentResolver, name, 0) == 1 }.getOrDefault(false)

    // ---------------------------------------------------------------------------------------
    // Remote control / screen sharing
    // ---------------------------------------------------------------------------------------

    /**
     * The package name of an enabled accessibility service that could drive the exam, or null.
     *
     * `FLAG_SECURE` blocks screenshots and mirrored capture but has no effect on the accessibility
     * node tree, so a remote-support app running as an accessibility service reads every question's
     * text and injects taps while the helper's mirrored view is blacked out. Reading the questions
     * is already enough to cheat.
     */
    private fun remoteControlServicePackage(): String? {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return null
        val enabled = runCatching {
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        }.getOrNull().orEmpty()
        return enabled.firstNotNullOfOrNull { info ->
            info.resolveInfo?.serviceInfo?.packageName?.takeIf { isRemoteControlCapable(info, it) }
        }
    }

    /**
     * The fairness constraint of AND-65, honoured rather than worked around: students who depend on
     * TalkBack, Switch Access, Select to Speak or Voice Access must not be locked out of exams.
     *
     * So the test is what a service *is* and *can do* — a non-system package that can read window
     * content or inject gestures — not a blocklist of remote-support package names, which is
     * defeated by renaming. The Google accessibility suite is allowlisted by name on top of the
     * system-app test, because on some devices those ship as ordinary updatable apps.
     */
    private fun isRemoteControlCapable(info: AccessibilityServiceInfo, packageName: String): Boolean {
        if (packageName in ACCESSIBILITY_ALLOWLIST) return false
        if (isSystemPackage(packageName)) return false
        val canRetrieveContent =
            info.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT != 0
        val canPerformGestures =
            info.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES != 0
        return canRetrieveContent || canPerformGestures
    }

    private fun isSystemPackage(packageName: String): Boolean = runCatching {
        val flags = context.packageManager.getApplicationInfo(packageName, 0).flags
        flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
    }.getOrDefault(false)

    /**
     * The name of an attached external or virtual display, or null. Covers an HDMI cable, a cast
     * session and a `Presentation` surface alike. Displays that are off are ignored — a docked
     * device can report a sleeping secondary panel nobody is looking at.
     */
    private fun externalDisplayName(): String? {
        val manager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return null
        val displays = manager.displays.orEmpty()
        return displays.firstOrNull { display ->
            if (display.state == Display.STATE_OFF) return@firstOrNull false
            display.displayId != Display.DEFAULT_DISPLAY ||
                display.flags and Display.FLAG_PRESENTATION != 0
        }?.name
    }

    private fun fileExists(path: String): Boolean = runCatching { File(path).exists() }.getOrDefault(false)

    private companion object {
        /** Android 11+ wireless debugging; there is no public `Settings.Global` constant for it. */
        const val ADB_WIFI_ENABLED = "adb_wifi_enabled"

        val EMULATOR_MODEL_MARKERS = listOf(
            "google_sdk",
            "sdk_gphone",
            "emulator",
            "android sdk built for",
        )

        val EMULATOR_PRODUCTS = setOf(
            "sdk",
            "google_sdk",
            "sdk_x86",
            "vbox86p",
            "emulator",
            "simulator",
        )

        val EMULATOR_HARDWARE = setOf(
            "goldfish",
            "ranchu",
            "vbox86",
            "cutf_cvm",
            "android_x86",
            "waydroid",
        )

        /** Paths that only ever exist inside QEMU, Genymotion, or an Android-on-x86 player. */
        val EMULATOR_FILES = listOf(
            "/dev/socket/qemud",
            "/dev/qemu_pipe",
            "/system/bin/qemu-props",
            "/system/lib/libc_malloc_debug_qemu.so",
            "/dev/socket/genyd",
            "/system/bin/microvirt-prop",
            "/system/bin/androVM-prop",
        )

        val SU_PATHS = listOf(
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/vendor/bin/su",
            "/data/local/xbin/su",
            "/su/bin/su",
        )

        val MAGISK_PATHS = listOf("/sbin/.magisk", "/data/adb/magisk")

        /** The Google accessibility suite: TalkBack, Switch Access and Select to Speak all live in
         *  the first package; Voice Access and Sound Amplifier ship separately. */
        val ACCESSIBILITY_ALLOWLIST = setOf(
            "com.google.android.marvin.talkback",
            "com.android.talkback",
            "com.google.android.apps.accessibility.voiceaccess",
            "com.google.android.accessibility.soundamplifier",
            "com.google.android.accessibility.switchaccess",
        )
    }
}
