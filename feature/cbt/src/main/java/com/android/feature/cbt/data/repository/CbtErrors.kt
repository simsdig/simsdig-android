package com.android.feature.cbt.data.repository

import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Feature-local error strings + retry helper, inlined so the feature carries no dependency on
 * `:data` (matches the :feature:calendar / :feature:extracurricular precedent).
 */
internal object CbtErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val SESSION_EXPIRED = "Sesi telah berakhir, silakan login kembali"

    /** 404: the roster guard on attempt-start — an unrostered student is not told the exam even exists. */
    const val NOT_ROSTERED = "Kamu tidak terdaftar sebagai peserta ujian ini."

    /** 403: the roster guard on `GET /exams/{examId}` (unlike attempt-start, which uses 404 here). */
    const val EXAM_NOT_ROSTERED_DETAIL = "Kamu tidak terdaftar sebagai peserta ujian ini."

    /** 404: the exam itself doesn't exist. */
    const val EXAM_NOT_FOUND = "Ujian tidak ditemukan."

    /** 403/404 on `GET /exam-attempts/{attemptId}`: not this student's attempt, or it doesn't exist. */
    const val EXAM_ATTEMPT_NOT_FOUND = "Sesi ujian tidak ditemukan. Coba buka kembali dari daftar ujian."

    /**
     * 400 on `PATCH /exam-attempts/{attemptId}` or `POST .../submit` (AND-50): the attempt no longer
     * accepts changes — either already SUBMITTED/GRADED, or (autosave only) past the exam's `dueAt`
     * plus the 30s grace window. The two causes aren't distinguishable from the response alone, and
     * both call for the same client reaction: stop trying to save/submit and let the student finish.
     */
    const val ATTEMPT_CLOSED = "Ujian ini sudah tidak menerima perubahan jawaban."

    /** 400 with a `passcode` field error: the passcode guard. */
    const val WRONG_PASSCODE = "Kode akses salah. Periksa kembali kode dari pengawas ujian."

    /** 400 without a `passcode` field error: not-PUBLISHED or outside the openAt..dueAt window. */
    const val EXAM_NOT_AVAILABLE = "Ujian ini belum bisa dimulai sekarang. Muat ulang daftar ujian lalu coba lagi."

    /** 403: the surface guard (WEB without allowBrowser) — unreachable from this app, which always sends MOBILE. */
    const val SURFACE_NOT_ALLOWED = "Ujian ini tidak bisa dikerjakan lewat aplikasi ini."

    /** 409: the device-binding guard, checked last. */
    const val DEVICE_CONFLICT =
        "Ujian ini sudah dimulai di perangkat lain. Minta panitia ujian melepas ikatan perangkat itu " +
            "sebelum kamu bisa melanjutkan di sini."

    /** 403 on `POST /exam-attempts/{attemptId}/camera`: the exam's `cameraMode` is OFF. Not shown
     *  to the student — the caller treats this as "capture disabled" (AND-52 DoD). */
    const val CAMERA_CAPTURE_DISABLED = "Fitur kamera pengawasan tidak aktif untuk ujian ini."

    /** 403 on `POST /exam-attempts/{attemptId}/audio`: the committee doesn't currently have this
     *  attempt unmuted. Not shown to the student — treated as "capture disabled" (AND-52 DoD). */
    const val AUDIO_CAPTURE_DISABLED = "Mikrofon tidak sedang diaktifkan oleh panitia ujian."

    /** Client-side guard (AND-53): `ExamDetail.requireLocation` is true but the student denied
     *  (or permanently denied) the location permission request before start/resume. */
    const val LOCATION_REQUIRED = "Ujian ini mewajibkan akses lokasi. Aktifkan izin lokasi untuk memulai ujian."

    /** Client-side guard (AND-53): permission was granted but a GPS fix couldn't be obtained in time. */
    const val LOCATION_UNAVAILABLE = "Tidak dapat mengambil lokasi. Pastikan GPS aktif dan coba lagi."

    /* Play Integrity refusals on attempt start (AND-66/CR-539). Distinguished by the registry code
     * in the error body rather than the status code, since 403 and 400 are already spoken for by
     * the surface and passcode guards. Both 403s are terminal for that device; the 400 is the one
     * worth retrying, and the retry must carry a freshly minted token because Play Integrity clears
     * the verdicts of a token decoded twice. The codes are matched through [ApiErrorCode], which
     * also accepts the old `CR-` prefix Core is renaming away from (AND-94). */

    /** `E-310047` (403): `MEETS_VIRTUAL_INTEGRITY` without `MEETS_DEVICE_INTEGRITY`. */
    const val INTEGRITY_EMULATOR_CODE = "E-310047"
    const val INTEGRITY_EMULATOR = "Ujian tidak dapat dikerjakan melalui emulator. Gunakan HP Android asli."

    /** `E-310048` (403): empty verdict (rooted/tampered), or `MEETS_BASIC_INTEGRITY` alone. */
    const val INTEGRITY_DEVICE_UNTRUSTED_CODE = "E-310048"
    const val INTEGRITY_DEVICE_UNTRUSTED =
        "Perangkat tidak memenuhi standar keamanan ujian. Hubungi pengawas ujian untuk mengerjakan " +
            "di perangkat lain."

    /** `E-310049` (400): Google rejected the token as malformed or expired — recoverable. */
    const val INTEGRITY_TOKEN_INVALID_CODE = "E-310049"
    const val INTEGRITY_TOKEN_INVALID = "Verifikasi perangkat gagal, mulai ulang aplikasi lalu coba lagi."

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    /**
     * The server's own copy with its registry code appended (AND-95) — `Ujian tidak ditemukan
     * (E-310004)` — so a screenshot names one specific refusal instead of a shape of refusal.
     *
     * The fixed messages above stay as they are: they exist because several distinct guards answer
     * with the same status and the same unhelpful server copy, so the app says something better.
     * This is the path for everything that has no dedicated wording.
     */
    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)

    /**
     * Maps a `POST /exams/{examId}/attempts` guard failure to a distinct, actionable Indonesian
     * message (AND-48). 400 covers three guards (not-published, outside-window, wrong passcode);
     * only the passcode guard is field-level (`field: "passcode"`), so that's what distinguishes it
     * from the other two, which share one generic "not available right now" message.
     */
    fun attemptStartMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        // Checked ahead of the status code: the integrity refusals (AND-66) reuse 403 and 400,
        // which already carry the surface and passcode guards, so only the registry code tells them
        // apart.
        integrityRefusalMessage(errorBody)
            ?: when (code) {
                404 -> NOT_ROSTERED
                400 -> if (firstErrorField(errorBody) == "passcode") WRONG_PASSCODE else EXAM_NOT_AVAILABLE
                403 -> SURFACE_NOT_ALLOWED
                409 -> DEVICE_CONFLICT
                401 -> SESSION_EXPIRED
                else -> httpErrorWithDetail(code, errorBody)
            }
    }

    /** The Indonesian message for an `E-3100xx` integrity refusal, or null when this isn't one. */
    private fun integrityRefusalMessage(errorBody: String?): String? {
        val code = firstErrorCode(errorBody)
        return when {
            ApiErrorCode.matches(code, INTEGRITY_EMULATOR_CODE) -> INTEGRITY_EMULATOR
            ApiErrorCode.matches(code, INTEGRITY_DEVICE_UNTRUSTED_CODE) -> INTEGRITY_DEVICE_UNTRUSTED
            ApiErrorCode.matches(code, INTEGRITY_TOKEN_INVALID_CODE) -> INTEGRITY_TOKEN_INVALID
            else -> null
        }
    }

    /** Maps a `POST /exam-attempts/{attemptId}/integrity-violation` failure (AND-66). Never shown
     *  to the student — the report is fire-and-forget, same as the camera/mic/location calls. */
    fun integrityViolationErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        400, 403, 404 -> EXAM_ATTEMPT_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /** Maps a `GET /exams/{examId}` failure (AND-48 detail screen) to a distinct Indonesian message. */
    fun examDetailErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        403 -> EXAM_NOT_ROSTERED_DETAIL
        404 -> EXAM_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /** Maps a `GET /exam-attempts/{attemptId}` failure (AND-49 runner) to a distinct Indonesian message. */
    fun examAttemptErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        403, 404 -> EXAM_ATTEMPT_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /** Maps a `PATCH /exam-attempts/{attemptId}` failure (AND-50 autosave) to a distinct Indonesian message. */
    fun saveAnswersErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        400 -> ATTEMPT_CLOSED
        403, 404 -> EXAM_ATTEMPT_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /** Maps a `POST /exam-attempts/{attemptId}/submit` failure (AND-50) to a distinct Indonesian message. */
    fun submitErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        400 -> ATTEMPT_CLOSED
        403, 404 -> EXAM_ATTEMPT_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /** Maps a `POST /exam-attempts/{attemptId}/app-switch` failure (AND-51) to a distinct Indonesian message. */
    fun appSwitchErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        400 -> ATTEMPT_CLOSED
        403, 404 -> EXAM_ATTEMPT_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /** Maps a `POST /exam-attempts/{attemptId}/camera` failure (AND-52) to a distinct Indonesian
     *  message. 403 is a benign "cameraMode is OFF" signal, distinguishable from a real 404 (the
     *  attempt itself doesn't exist/isn't this student's) only by status code. */
    fun cameraFrameErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        403 -> CAMERA_CAPTURE_DISABLED
        400, 404 -> EXAM_ATTEMPT_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /** Maps a `GET /exam-attempts/{attemptId}/mic` failure (AND-52) to a distinct Indonesian message. */
    fun microphoneStateErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        403, 404 -> EXAM_ATTEMPT_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /** Maps a `POST /exam-attempts/{attemptId}/audio` failure (AND-52) to a distinct Indonesian
     *  message. 403 is a benign "not currently unmuted" signal (a local mute-state race, since the
     *  client only records after its own poll says unmuted). */
    fun audioChunkErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        403 -> AUDIO_CAPTURE_DISABLED
        400, 404 -> EXAM_ATTEMPT_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /** Maps a `POST /exam-attempts/{attemptId}/location` failure (AND-53) to an Indonesian message.
     *  Never surfaced to the student (the report is logged and silently skipped on failure, same as
     *  camera/mic capture) — kept only for consistent logging. */
    fun locationReportErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        400, 403, 404 -> EXAM_ATTEMPT_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /**
     * Stamps the server's registry code onto copy the app wrote itself (AND-95).
     *
     * The fixed messages above replace server wording that is too generic to act on, but the
     * refusal underneath is still one specific registry entry — and that is exactly what a support
     * screenshot needs. `httpErrorWithDetail` already carries its own code, and the stamping is
     * idempotent, so wrapping a whole `when` is safe.
     */
    private inline fun withCode(errorBody: String?, message: () -> String): String {
        val text = message()
        return ApiError.withCode(text, firstErrorCode(errorBody)) ?: text
    }

    private fun firstErrorField(errorBody: String?): String? =
        ApiErrorEnvelope.parse(errorBody).errors.firstOrNull()?.field

    private fun firstErrorCode(errorBody: String?): String? =
        ApiErrorEnvelope.parse(errorBody).errors.firstOrNull()?.code
}

/**
 * Retries a suspend block with exponential backoff on IOException (network errors).
 * Non-network exceptions are thrown immediately without retry.
 */
internal suspend fun <T> retryWithBackoff(
    times: Int = 3,
    initialDelayMs: Long = 1000,
    factor: Double = 2.0,
    block: suspend () -> T,
): T {
    var currentDelay = initialDelayMs
    repeat(times - 1) {
        try {
            return block()
        } catch (e: IOException) {
            delay(currentDelay)
            currentDelay = (currentDelay * factor).toLong()
        }
    }
    return block()
}
