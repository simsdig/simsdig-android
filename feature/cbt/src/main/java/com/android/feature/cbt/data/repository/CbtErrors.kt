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

    /** 403 on an attempt endpoint: the attempt exists but isn't this student's. */
    const val EXAM_ATTEMPT_NOT_FOUND = "Sesi ujian tidak ditemukan. Coba buka kembali dari daftar ujian."

    /* The refusals on an attempt call that retrying can never clear (CR-705). Matched by registry
     * code rather than status, because status alone cannot separate them from refusals that are
     * routine: a 403 on the camera endpoint is `cameraMode` being OFF, which the capture loop is
     * meant to shrug off, while a 403 on the same attempt from E-310035 ends it. The runner reacts
     * to both messages below identically — stop everything, go back to the exam page — but they say
     * different things, because "your work was reset" and "you are no longer on this exam" send the
     * student to different people. */

    /**
     * `E-310002` (404) on any `…/exam-attempts/{attemptId}` call: the attempt row is gone.
     *
     * Since CR-646 a committee's full answer reset **deletes** the attempt rather than blanking it,
     * so the id the app is holding stops resolving on every endpoint at once — GET, autosave,
     * submit, app-switch, camera, mic, audio, location, integrity-violation. CR-650 then routed
     * roster removal through the same deletion, so this is also what a student removed mid-attempt
     * reads. Never retried: the only way forward is to drop the id and start again from the exam
     * page. See [isAttemptGone], which is how callers recognise it.
     */
    const val ATTEMPT_GONE_CODE = "E-310002"
    const val ATTEMPT_GONE =
        "Sesi ujian ini direset oleh pengawas ujian. Mulai lagi dari halaman ujian."

    /**
     * The other three terminal refusals (CR-705), which all say the same thing to a student: this
     * attempt is not theirs to write to any more.
     *
     * `E-310001` is the one that actually reaches this app — `denyOrHide` answers a student dropped
     * from the roster with the exam's own 404 rather than the roster refusal, so E-310043 is only
     * ever read by a staff caller. `E-310035` needs an attempt id belonging to someone else, which
     * this app never holds. Both are matched anyway: the cost is two lines and the alternative is an
     * autosave loop that retries a 403 forever.
     */
    const val EXAM_GONE_CODE = "E-310001"
    const val NOT_ATTEMPT_OWNER_CODE = "E-310035"
    const val NOT_ROSTERED_CODE = "E-310043"
    const val ATTEMPT_ACCESS_LOST =
        "Kamu tidak lagi terdaftar pada ujian ini, atau ujiannya sudah dihapus. Hubungi pengawas ujian."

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

    /* No LOCATION_REQUIRED / LOCATION_UNAVAILABLE any more. AND-53 refused a start when the student
     * denied the permission or when no GPS fix arrived; CR-706 states the rule the server, the web
     * client and iOS are all held to — `requireLocation` makes a client *ask* for a fix and send it
     * when it has one, and no surface refuses a start for its absence. Those two strings were the
     * only refusals this app had that the server did not, and they fell on exactly the student the
     * rule is written for: the honest one in a room with poor reception. */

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

    /** True when [message] is this module's [ATTEMPT_GONE] — the attempt no longer exists (AND-96). */
    fun isAttemptGone(message: String?): Boolean = message.isFixedMessage(ATTEMPT_GONE)

    /** True when [message] is this module's [ATTEMPT_ACCESS_LOST] — the attempt is not this
     *  student's to write to any more (CR-705). */
    fun isAttemptAccessLost(message: String?): Boolean = message.isFixedMessage(ATTEMPT_ACCESS_LOST)

    /** True for either terminal refusal above: nothing the app does can reach this attempt again,
     *  so the caller must stop rather than retry. The two are kept apart only for what they say. */
    fun isAttemptUnreachable(message: String?): Boolean =
        isAttemptGone(message) || isAttemptAccessLost(message)

    /** True when [message] is this module's [ATTEMPT_CLOSED] — the attempt no longer takes changes. */
    fun isAttemptClosed(message: String?): Boolean = message.isFixedMessage(ATTEMPT_CLOSED)

    /**
     * The terminal refusal [errorBody] carries, or null when this failure is not one of them.
     *
     * Checked ahead of the status `when` in every attempt-scoped mapper below, so the recognition
     * follows CR-705's registry codes rather than the status codes those refusals share with the
     * routine ones. The four code branches are unconditional for every caller: an explicit
     * `E-310002`, or one of CR-705's lost-access codes, ends the attempt wherever it arrives —
     * that is the contract AND-96 signed up to.
     *
     * [trustBare404] gates only the last branch: a 404 carrying no `errors[]` at all, or a body the
     * envelope cannot parse. AND-96 read that as a reset too, reasoning that on an attempt route
     * there is no other thing a 404 can mean. That holds for the four calls carrying the student's
     * work — if the GET, autosave, submit or app-switch route answers 404 with nothing to read,
     * there is nowhere left to save the answers either way. It does **not** hold for the five
     * fire-and-forget proctoring calls (AND-133): there a route missing from the deployment, a
     * proxy's own 404 or a non-JSON body would end a live exam and discard the student's answers on
     * a signal that was never authoritative. Those pass `false`, and the bare 404 falls through to
     * the mapper's own `when`, where every caller logs it and carries on to the next tick.
     */
    private const val HTTP_NOT_FOUND = 404

    private fun attemptTerminalMessage(code: Int, errorBody: String?, trustBare404: Boolean): String? {
        val errorCode = firstErrorCode(errorBody)
        return when {
            ApiErrorCode.matches(errorCode, ATTEMPT_GONE_CODE) -> ATTEMPT_GONE
            ApiErrorCode.matches(errorCode, EXAM_GONE_CODE) -> ATTEMPT_ACCESS_LOST
            ApiErrorCode.matches(errorCode, NOT_ATTEMPT_OWNER_CODE) -> ATTEMPT_ACCESS_LOST
            ApiErrorCode.matches(errorCode, NOT_ROSTERED_CODE) -> ATTEMPT_ACCESS_LOST
            trustBare404 && code == HTTP_NOT_FOUND -> ATTEMPT_GONE
            else -> null
        }
    }

    /**
     * Whether a `Resource.Error` message is one of the fixed strings above.
     *
     * Not `==`: [withCode] stamps the server's registry code onto every one of them (AND-95), so
     * what reaches a caller is `Sesi ujian ini direset… (E-310002)`, not the bare constant. Every
     * suffix this object can produce is ` (`-delimited and appended, so matching the head is exact
     * without being brittle about which code arrived.
     */
    private fun String?.isFixedMessage(base: String): Boolean =
        this != null && (this == base || startsWith("$base ("))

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
     *  to the student — the report is fire-and-forget, same as the camera/mic/location calls — but
     *  an `E-310002` still has to be told apart from the rest, since it ends the attempt (AND-96).
     *  A 404 that names no code is not that signal: see [attemptTerminalMessage] (AND-133). */
    fun integrityViolationErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = false) ?: when (code) {
            400, 403, 404 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    /** Maps a `GET /exams/{examId}` failure (AND-48 detail screen) to a distinct Indonesian message. */
    fun examDetailErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        403 -> EXAM_NOT_ROSTERED_DETAIL
        404 -> EXAM_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    /** Maps a `GET /exam-attempts/{attemptId}` failure (AND-49 runner) to a distinct Indonesian message. */
    fun examAttemptErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = true) ?: when (code) {
            403 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    /** Maps a `PATCH /exam-attempts/{attemptId}` failure (AND-50 autosave) to a distinct Indonesian
     *  message. The 400 covers `E-310008` (no longer IN_PROGRESS) and `E-310022` (past the deadline)
     *  alike — both are terminal for the autosave loop, and [ATTEMPT_CLOSED] is what stops it. */
    fun saveAnswersErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = true) ?: when (code) {
            400 -> ATTEMPT_CLOSED
            403 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    /** Maps a `POST /exam-attempts/{attemptId}/submit` failure (AND-50) to a distinct Indonesian message. */
    fun submitErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = true) ?: when (code) {
            400 -> ATTEMPT_CLOSED
            403 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    /** Maps a `POST /exam-attempts/{attemptId}/app-switch` failure (AND-51) to a distinct Indonesian message. */
    fun appSwitchErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = true) ?: when (code) {
            400 -> ATTEMPT_CLOSED
            403 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    /** Maps a `POST /exam-attempts/{attemptId}/camera` failure (AND-52) to a distinct Indonesian
     *  message. 403 is a benign "cameraMode is OFF" signal, distinguishable from a real 404 (the
     *  attempt itself doesn't exist/isn't this student's) only by status code. */
    fun cameraFrameErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        // The terminal check runs first but leaves this 403 alone: `E-310038` (cameraMode OFF) is
        // not on CR-705's list, so it falls through to the benign branch below. A bare 404 is left
        // alone for the same reason — a dropped frame must never end the exam (AND-133).
        attemptTerminalMessage(code, errorBody, trustBare404 = false) ?: when (code) {
            403 -> CAMERA_CAPTURE_DISABLED
            400, 404 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    /** Maps a `GET /exam-attempts/{attemptId}/mic` failure (AND-52) to a distinct Indonesian
     *  message. The 5s poll is the loop most likely to meet a stray 404 first, and the one that used
     *  to eject the student a second after the questions rendered (AND-133) — so a bare 404 stays
     *  non-terminal here, and only the registry codes end the attempt. */
    fun microphoneStateErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = false) ?: when (code) {
            403, 404 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    /** Maps a `POST /exam-attempts/{attemptId}/audio` failure (AND-52) to a distinct Indonesian
     *  message. 403 is a benign "not currently unmuted" signal (a local mute-state race, since the
     *  client only records after its own poll says unmuted). */
    fun audioChunkErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        // Same shape as the camera above: the "not currently unmuted" 403 is not a terminal code,
        // and neither is a bare 404 on a fire-and-forget upload (AND-133).
        attemptTerminalMessage(code, errorBody, trustBare404 = false) ?: when (code) {
            403 -> AUDIO_CAPTURE_DISABLED
            400, 404 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    /** Maps a `POST /exam-attempts/{attemptId}/location` failure (AND-53) to an Indonesian message.
     *  Logged and silently skipped on failure, same as camera/mic capture — with the one exception
     *  of an `E-310002`, which is the attempt itself disappearing (AND-96) and stops the runner. A
     *  404 that names no code is not that exception (AND-133). */
    fun locationReportErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = false) ?: when (code) {
            400, 403, 404 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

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
