package com.android.feature.cbt.domain.model

/**
 * One device-integrity problem the client detected (AND-64/AND-65).
 *
 * The constant names are the wire values: CR-539 accepts exactly `EMULATOR` · `ROOT` · `DEBUGGING` ·
 * `ACCESSIBILITY_SERVICE` · `EXTERNAL_DISPLAY` · `SCREEN_RECORDING`, both in the start request's
 * `integritySignals` array and as the `reason` of a mid-attempt violation report, so there is one
 * vocabulary rather than a client enum plus a translation table. (AND-64's description predates
 * that contract and spells two of them `ROOTED`/`DEBUGGING_ENABLED`.)
 *
 * Every one of these is a heuristic that runs inside an APK the student controls — they raise the
 * cost of cheating and catch ordinary students, but the layer that actually closes the hole is the
 * Play Integrity verdict Google signs and CR-539 decodes server-side.
 */
enum class ExamIntegritySignal(
    /** Indonesian refusal copy, naming the cause rather than a generic "perangkat tidak didukung". */
    val message: String,
    /**
     * Whether the student can plausibly fix this themselves and try again. Recoverable reasons get a
     * "Cek ulang" affordance; the other two are terminal for that device and say so instead of
     * offering a retry that can only fail.
     */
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
        message = "Matikan dulu Opsi Pengembang dan USB/Wireless Debugging di Setelan, lalu coba lagi.",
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
 * A detected [signal] plus, where there is one, the specific thing that tripped it — the package
 * name of the accessibility service, the name of the attached display, which debugging switch is on.
 * CR-539 stores it as the violation's `detail` (max 200 chars) so the committee reads evidence
 * rather than a bare enum.
 */
data class ExamIntegrityFinding(
    val signal: ExamIntegritySignal,
    val detail: String? = null,
)

/**
 * Result of `POST /exam-attempts/{attemptId}/integrity-violation` (AND-66). Unlike the app-switch
 * report this never locks or scores the attempt — these signals are heuristics that can fire on a
 * legitimate device, so the server builds a record the committee reads and leaves the attempt's
 * status alone. [recorded] is false when the exam's `enforceIntegrity` is off (nothing stored).
 */
data class ExamIntegrityViolationResult(
    val recorded: Boolean,
    val violationCount: Int,
)
