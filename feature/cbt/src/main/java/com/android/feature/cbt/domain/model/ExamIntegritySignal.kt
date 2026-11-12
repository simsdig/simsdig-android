package com.android.feature.cbt.domain.model

enum class ExamIntegritySignal(
    val message: String,
    val recoverable: Boolean,
) {
    EMULATOR(
        message = "Ujian tidak bisa dijalankan di emulator. Gunakan HP Android asli.",
        recoverable = false,
    ),

    ROOT(
        message = "Perangkat terdeteksi sudah di-root, jadi ujian tidak bisa dijalankan di sini.",
        recoverable = false,
    ),

    DEBUGGING(
        message = "Matikan dulu USB debugging dan Wireless debugging di Opsi Pengembang, lalu coba lagi.",
        recoverable = true,
    ),

    ACCESSIBILITY_SERVICE(
        message = "Ada aplikasi kendali jarak jauh yang aktif. Matikan dulu di Setelan > Aksesibilitas, lalu coba lagi.",
        recoverable = true,
    ),

    EXTERNAL_DISPLAY(
        message = "Cabut kabel HDMI atau matikan screen mirroring sebelum mulai ujian.",
        recoverable = true,
    ),

    SCREEN_RECORDING(
        message = "Perekaman layar terdeteksi. Hentikan perekaman layar dulu, lalu coba lagi.",
        recoverable = true,
    ),
}

/**
 * A debugging-related setting the checker read as on. [key] is what the server receives as the finding's detail.
 * Developer Options alone does not block (SG-460): some ROMs, Infinix XOS among them, leave the menu's
 * state out of step with USB and Wireless debugging, which are the settings that actually open the phone up.
 */
enum class DebugSetting(val key: String, val label: String, val blocks: Boolean) {
    USB_DEBUGGING(key = "adb", label = "USB debugging", blocks = true),
    WIRELESS_DEBUGGING(key = "adb_wifi", label = "Wireless debugging", blocks = true),
    DEVELOPER_OPTIONS(key = "developer_options", label = "Opsi Pengembang", blocks = false),
    DEBUGGABLE_BUILD(key = "debuggable_build", label = "Aplikasi versi debug", blocks = true),
    ;

    companion object {
        fun on(adb: Boolean, adbWifi: Boolean, developerOptions: Boolean, debuggableBuild: Boolean): Set<DebugSetting> =
            buildSet {
                if (adb) add(USB_DEBUGGING)
                if (adbWifi) add(WIRELESS_DEBUGGING)
                if (developerOptions) add(DEVELOPER_OPTIONS)
                if (debuggableBuild) add(DEBUGGABLE_BUILD)
            }
    }
}

data class ExamIntegrityFinding(
    val signal: ExamIntegritySignal,
    val detail: String? = null,
    val debugSettings: Set<DebugSetting> = emptySet(),
) {

    /** A finding without settings keeps blocking, so a [ExamIntegritySignal.DEBUGGING] raised elsewhere stays strict. */
    val blocking: Boolean
        get() = signal != ExamIntegritySignal.DEBUGGING || debugSettings.isEmpty() || debugSettings.any { it.blocks }

    private val debuggingOn: List<DebugSetting>
        get() = debugSettings.filter { it == DebugSetting.USB_DEBUGGING || it == DebugSetting.WIRELESS_DEBUGGING }

    /** False for a debuggable build: no setting clears it, so neither a recheck nor waiting can help. */
    val recoverable: Boolean
        get() = signal.recoverable && DebugSetting.DEBUGGABLE_BUILD !in debugSettings

    /**
     * True when the runner's observer re-reads this cause on every change, so a block on it can lift by itself
     * once it is gone (SG-460). Screen recording comes from a window callback that never says "stopped".
     */
    val liftsByItself: Boolean
        get() = recoverable && signal in OBSERVED_SIGNALS

    /** True when the student can clear it in Developer Options, so the screen offers to open it. */
    val opensDeveloperOptions: Boolean
        get() = signal == ExamIntegritySignal.DEBUGGING && debuggingOn.isNotEmpty()

    val message: String
        get() {
            if (signal != ExamIntegritySignal.DEBUGGING) return signal.message
            val on = debuggingOn
            if (on.isEmpty()) {
                return if (DebugSetting.DEBUGGABLE_BUILD in debugSettings) DEBUGGABLE_BUILD_MESSAGE else signal.message
            }
            val names = on.joinToString(" dan ") { it.label }
            return if (DebugSetting.DEVELOPER_OPTIONS in debugSettings) {
                "$names masih aktif. Matikan $names di Opsi Pengembang, lalu coba lagi."
            } else {
                "$names masih aktif walaupun Opsi Pengembang sudah dimatikan. Nyalakan lagi Opsi Pengembang, " +
                    "matikan $names, lalu matikan Opsi Pengembang dan coba lagi."
            }
        }

    private companion object {
        val OBSERVED_SIGNALS = setOf(
            ExamIntegritySignal.DEBUGGING,
            ExamIntegritySignal.ACCESSIBILITY_SERVICE,
            ExamIntegritySignal.EXTERNAL_DISPLAY,
        )

        const val DEBUGGABLE_BUILD_MESSAGE =
            "Aplikasi ini versi debug, jadi ujian tidak bisa dijalankan. Pasang SIMSDIG dari Google Play."
    }
}

data class ExamIntegrityViolationResult(
    val recorded: Boolean,
    val violationCount: Int,
)
