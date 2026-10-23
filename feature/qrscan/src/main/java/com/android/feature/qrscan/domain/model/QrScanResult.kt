package com.android.feature.qrscan.domain.model

import java.time.LocalDate

/**
 * What the server made of a decoded QR payload.
 *
 * The app never decides what a code means: it posts whatever the camera decoded and branches on the
 * `result.type` that comes back (`POST /api/qr/scan`, CR-392). Every subtype here is one server type
 * this build knows how to render — plus [Unsupported], which is what keeps an older build working
 * when Core ships a type it has never heard of.
 *
 * Adding a feature to the scanner is therefore a two-file change (a subtype here + a card in
 * `ui/result`) and, crucially, *not* an app release for users who only need the existing ones.
 */
sealed interface QrScanResult {

    /** The raw `result.type` the server dispatched on. Kept for logging and the unsupported case. */
    val type: String

    /**
     * `type == "ca"` — course attendance (presensi mata pelajaran). The caller has been marked on
     * the meeting behind the scanned session.
     */
    data class CourseAttendance(
        override val type: String,
        val attendanceId: String,
        val sessionId: String,
        val courseId: String,
        val courseTitle: String,
        /** Meeting date. Null only if the server sent something that is not an ISO date. */
        val date: LocalDate?,
        val status: CourseAttendanceStatus,
    ) : QrScanResult

    /**
     * A `result.type` this build does not render. Not an error — the scan itself succeeded and the
     * server acted on it; this app is simply older than the feature. Surfaced as "perbarui aplikasi"
     * rather than a failure, and never as a crash.
     */
    data class Unsupported(override val type: String) : QrScanResult
}

/** Per-subject roll-call status (`course-attendance-status.json`). */
enum class CourseAttendanceStatus(val label: String) {
    PRESENT("Hadir"),
    SICK("Sakit"),
    PERMIT("Izin"),
    ABSENT("Alpa"),

    /**
     * Away on school business (SG-257): set by a teacher, or by Core from an approved dispensation
     * letter or surat tugas. Only ever shown here — the app never marks it.
     */
    DISPENSATION("Dispensasi"),

    /** A status this build does not know. Rendered as "Tercatat" rather than dropped. */
    UNKNOWN("Tercatat");

    companion object {
        fun from(raw: String?): CourseAttendanceStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}
