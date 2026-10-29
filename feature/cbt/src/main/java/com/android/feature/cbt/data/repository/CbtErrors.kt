package com.android.feature.cbt.data.repository

import com.android.core.common.Resource
import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

internal object CbtErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val SESSION_EXPIRED = "Sesi telah berakhir, silakan login kembali"

    const val NOT_ROSTERED = "Kamu tidak terdaftar sebagai peserta ujian ini."

    const val EXAM_NOT_ROSTERED_DETAIL = "Kamu tidak terdaftar sebagai peserta ujian ini."

    const val EXAM_NOT_FOUND = "Ujian tidak ditemukan."

    const val EXAM_ATTEMPT_NOT_FOUND = "Sesi ujian tidak ditemukan. Coba buka kembali dari daftar ujian."

    /* Terminal refusals (CR-705) are matched by registry code, not status: a 403 can be cameraMode OFF (benign) or E-310035 (ends the attempt). */

    /** `E-310002` (404): the attempt was deleted (CR-646, CR-650). Never retried; see [isAttemptGone]. */
    const val ATTEMPT_GONE_CODE = "E-310002"
    const val ATTEMPT_GONE =
        "Sesi ujian ini direset oleh pengawas ujian. Mulai lagi dari halaman ujian."

    const val EXAM_GONE_CODE = "E-310001"
    const val NOT_ATTEMPT_OWNER_CODE = "E-310035"
    const val NOT_ROSTERED_CODE = "E-310043"
    const val ATTEMPT_ACCESS_LOST =
        "Kamu tidak lagi terdaftar pada ujian ini, atau ujiannya sudah dihapus. Hubungi pengawas ujian."

    const val ATTEMPT_CLOSED = "Ujian ini sudah tidak menerima perubahan jawaban."

    const val WRONG_PASSCODE = "Kode akses salah. Periksa kembali kode dari pengawas ujian."

    const val EXAM_NOT_AVAILABLE = "Ujian ini belum bisa dimulai sekarang. Muat ulang daftar ujian lalu coba lagi."

    const val SURFACE_NOT_ALLOWED = "Ujian ini tidak bisa dikerjakan lewat aplikasi ini."

    const val DEVICE_CONFLICT =
        "Ujian ini sudah dimulai di perangkat lain. Minta panitia ujian melepas ikatan perangkat itu " +
            "sebelum kamu bisa melanjutkan di sini."

    /** The device id could not be read or saved on the phone (SG-334); nothing was sent. */
    const val DEVICE_ID_UNAVAILABLE =
        "Ujian tidak bisa dimulai karena aplikasi tidak bisa menyimpan data di HP. Pastikan penyimpanan HP " +
            "tidak penuh lalu coba lagi."

    /** 403 on the camera endpoint: `cameraMode` is OFF. Not shown to the student. */
    const val CAMERA_CAPTURE_DISABLED = "Fitur kamera pengawasan tidak aktif untuk ujian ini."

    const val AUDIO_CAPTURE_DISABLED = "Mikrofon tidak sedang diaktifkan oleh panitia ujian."

    const val INTEGRITY_EMULATOR_CODE = "E-310047"
    const val INTEGRITY_EMULATOR = "Ujian tidak dapat dikerjakan melalui emulator. Gunakan HP Android asli."

    const val INTEGRITY_DEVICE_UNTRUSTED_CODE = "E-310048"
    const val INTEGRITY_DEVICE_UNTRUSTED =
        "Perangkat tidak memenuhi standar keamanan ujian. Hubungi pengawas ujian untuk mengerjakan " +
            "di perangkat lain."

    const val INTEGRITY_TOKEN_INVALID_CODE = "E-310049"
    const val INTEGRITY_TOKEN_INVALID = "Verifikasi perangkat gagal, mulai ulang aplikasi lalu coba lagi."

    fun isAttemptGone(message: String?): Boolean = message.isFixedMessage(ATTEMPT_GONE)

    fun isAttemptAccessLost(message: String?): Boolean = message.isFixedMessage(ATTEMPT_ACCESS_LOST)

    fun isAttemptUnreachable(message: String?): Boolean =
        isAttemptGone(message) || isAttemptAccessLost(message)

    fun isAttemptClosed(message: String?): Boolean = message.isFixedMessage(ATTEMPT_CLOSED)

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

    private fun String?.isFixedMessage(base: String): Boolean =
        this != null && (this == base || startsWith("$base ("))

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)

    fun <T> attemptStartError(code: Int, errorBody: String?): Resource.Error<T> = Resource.Error(
        message = attemptStartMessage(code, errorBody),
        isUnauthorized = code == 401,
        code = firstErrorCode(errorBody),
    )

    /** A stale or replayed Play Integrity token: the one start refusal worth a single retry with a fresh token. */
    fun isIntegrityTokenInvalid(code: String?): Boolean = ApiErrorCode.matches(code, INTEGRITY_TOKEN_INVALID_CODE)

    fun attemptStartMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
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

    private fun integrityRefusalMessage(errorBody: String?): String? {
        val code = firstErrorCode(errorBody)
        return when {
            ApiErrorCode.matches(code, INTEGRITY_EMULATOR_CODE) -> INTEGRITY_EMULATOR
            ApiErrorCode.matches(code, INTEGRITY_DEVICE_UNTRUSTED_CODE) -> INTEGRITY_DEVICE_UNTRUSTED
            ApiErrorCode.matches(code, INTEGRITY_TOKEN_INVALID_CODE) -> INTEGRITY_TOKEN_INVALID
            else -> null
        }
    }

    /** Fire-and-forget report; only `E-310002` ends the attempt (AND-96), a bare 404 does not (AND-133). */
    fun integrityViolationErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = false) ?: when (code) {
            400, 403, 404 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    fun examDetailErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) { when (code) {
        403 -> EXAM_NOT_ROSTERED_DETAIL
        404 -> EXAM_NOT_FOUND
        401 -> SESSION_EXPIRED
        else -> httpErrorWithDetail(code, errorBody)
    } }

    fun examAttemptErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = true) ?: when (code) {
            403 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    fun saveAnswersErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = true) ?: when (code) {
            400 -> ATTEMPT_CLOSED
            403 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    fun submitErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = true) ?: when (code) {
            400 -> ATTEMPT_CLOSED
            403 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    fun appSwitchErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = true) ?: when (code) {
            400 -> ATTEMPT_CLOSED
            403 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    /** Camera/mic upload failures, even a stray 404, must never end the exam (AND-133). */
    fun cameraFrameErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        // E-310038 (cameraMode OFF) is not on CR-705's list, so it stays benign (AND-133).
        attemptTerminalMessage(code, errorBody, trustBare404 = false) ?: when (code) {
            403 -> CAMERA_CAPTURE_DISABLED
            400, 404 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    fun microphoneStateErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = false) ?: when (code) {
            403, 404 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    fun audioChunkErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        // Not terminal: neither the "not unmuted" 403 nor a bare 404 (AND-133).
        attemptTerminalMessage(code, errorBody, trustBare404 = false) ?: when (code) {
            403 -> AUDIO_CAPTURE_DISABLED
            400, 404 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    /** Skipped on failure; only `E-310002` stops the runner (AND-96), a bare 404 does not (AND-133). */
    fun locationReportErrorMessage(code: Int, errorBody: String?): String = withCode(errorBody) {
        attemptTerminalMessage(code, errorBody, trustBare404 = false) ?: when (code) {
            400, 403, 404 -> EXAM_ATTEMPT_NOT_FOUND
            401 -> SESSION_EXPIRED
            else -> httpErrorWithDetail(code, errorBody)
        }
    }

    private inline fun withCode(errorBody: String?, message: () -> String): String {
        val text = message()
        return ApiError.withCode(text, firstErrorCode(errorBody)) ?: text
    }

    private fun firstErrorField(errorBody: String?): String? =
        ApiErrorEnvelope.parse(errorBody).errors.firstOrNull()?.field

    private fun firstErrorCode(errorBody: String?): String? =
        ApiErrorEnvelope.parse(errorBody).errors.firstOrNull()?.code
}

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
