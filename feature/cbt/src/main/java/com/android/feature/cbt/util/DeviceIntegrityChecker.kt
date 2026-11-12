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
import com.android.feature.cbt.domain.model.DebugSetting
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

class DeviceIntegrityChecker(private val context: Context) {

    fun check(): List<ExamIntegrityFinding> = buildList {
        if (isEmulator()) add(ExamIntegrityFinding(ExamIntegritySignal.EMULATOR))
        rootDetail()?.let { add(ExamIntegrityFinding(ExamIntegritySignal.ROOT, it)) }
        debuggingFinding()?.let(::add)
        addAll(checkRemoteAccess())
    }

    fun checkRemoteAccess(): List<ExamIntegrityFinding> = buildList {
        remoteControlServicePackage()?.let {
            add(ExamIntegrityFinding(ExamIntegritySignal.ACCESSIBILITY_SERVICE, it))
        }
        externalDisplayName()?.let { add(ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY, it)) }
    }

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

    private fun networkOperatorName(): String? =
        (context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)?.networkOperatorName

    private fun rootDetail(): String? {
        SU_PATHS.firstOrNull { fileExists(it) }?.let { return it }
        MAGISK_PATHS.firstOrNull { fileExists(it) }?.let { return it }
        if (Build.TAGS?.contains("test-keys") == true) return "test-keys"
        return null
    }

    private fun debuggingFinding(): ExamIntegrityFinding? {
        val on = DebugSetting.on(
            adb = globalFlag(Settings.Global.ADB_ENABLED),
            adbWifi = globalFlag(ADB_WIFI_ENABLED),
            developerOptions = globalFlag(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
            debuggableBuild = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
        )
        if (on.isEmpty()) return null
        return ExamIntegrityFinding(
            signal = ExamIntegritySignal.DEBUGGING,
            detail = on.joinToString(",") { it.key },
            debugSettings = on,
        )
    }

    private fun globalFlag(name: String): Boolean =
        runCatching { Settings.Global.getInt(context.contentResolver, name, 0) == 1 }.getOrDefault(false)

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

        val ACCESSIBILITY_ALLOWLIST = setOf(
            "com.google.android.marvin.talkback",
            "com.android.talkback",
            "com.google.android.apps.accessibility.voiceaccess",
            "com.google.android.accessibility.soundamplifier",
            "com.google.android.accessibility.switchaccess",
        )
    }
}
