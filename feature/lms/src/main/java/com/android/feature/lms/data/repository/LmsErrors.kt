package com.android.feature.lms.data.repository

import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode

internal object LmsErrors {

    /**
     * `E-160004` ASSIGNMENT_DEADLINE_PASSED. A backend without SG-237 still closes a RETURNED
     * submission at the deadline and the app cannot tell, so it opens the form and lets this close it.
     */
    const val DEADLINE_CLOSED_CODE = "E-160004"
    const val DEADLINE_CLOSED = "Tenggat sudah berakhir dan tugas ini tidak menerima keterlambatan."

    // Not `==`: the repository appends the step and codes, as `… (saveText E-160004 400)`.
    fun isDeadlineClosed(message: String?): Boolean =
        message != null && (message == DEADLINE_CLOSED || message.startsWith("$DEADLINE_CLOSED ("))

    /** `E-160001` ASSIGNMENT_NOT_FOUND: a student gets it for scheduled work too (SG-281). */
    const val ASSIGNMENT_NOT_FOUND_CODE = "E-160001"

    /** `E-370004` QUIZ_NOT_FOUND: a student gets it for scheduled quizzes too (SG-281). */
    const val QUIZ_NOT_FOUND_CODE = "E-370004"
    const val ASSIGNMENT_UNAVAILABLE = "Tugas ini belum dibuka atau sudah tidak tersedia."
    const val QUIZ_UNAVAILABLE = "Kuis ini belum dibuka atau sudah tidak tersedia."

    fun isUnavailable(code: String?): Boolean =
        ApiErrorCode.matches(code, ASSIGNMENT_NOT_FOUND_CODE) || ApiErrorCode.matches(code, QUIZ_NOT_FOUND_CODE)

    /** `E-370005` (404): the attempt is gone, mostly because the teacher reset it. */
    const val QUIZ_ATTEMPT_NOT_FOUND_CODE = "E-370005"
    const val QUIZ_ATTEMPT_GONE =
        "Pengerjaan ini sudah tidak ada, mungkin dihapus guru. Kembali ke halaman kuis untuk melihat " +
            "riwayat pengerjaanmu."

    /** Nothing to resume, and the screen may not start one (SG-769); nothing was sent. */
    const val NO_OPEN_ATTEMPT =
        "Tidak ada pengerjaan yang sedang berjalan. Kembali ke halaman kuis untuk memulai atau melihat " +
            "riwayat pengerjaanmu."

    /** `E-370014` (400): a save or a submit of an attempt that is no longer open, handed in or locked elsewhere. */
    const val QUIZ_ATTEMPT_ALREADY_SUBMITTED_CODE = "E-370014"
    const val QUIZ_ATTEMPT_ALREADY_SUBMITTED = "Pengerjaan ini sudah dikumpulkan."

    fun isAttemptGone(code: String?): Boolean = ApiErrorCode.matches(code, QUIZ_ATTEMPT_NOT_FOUND_CODE)

    fun isAttemptOver(code: String?): Boolean =
        isAttemptGone(code) || ApiErrorCode.matches(code, QUIZ_ATTEMPT_ALREADY_SUBMITTED_CODE)

    /** `E-370037` (409): another device holds the attempt, or the teacher released it from this one (SG-724). */
    const val QUIZ_DEVICE_BOUND_CODE = "E-370037"
    const val QUIZ_DEVICE_BOUND =
        "Kuis ini sedang dikerjakan di perangkat lain. Lanjutkan di perangkat itu, atau minta guru " +
            "melepaskan perangkat lalu coba lagi di sini."

    /**
     * `E-370038` (400): the quiz was bound to one device after this phone read it, so no id was sent. Core's own
     * sentence sends the student to the browser, but reading the quiz again is enough.
     */
    const val QUIZ_DEVICE_ID_REQUIRED_CODE = "E-370038"
    const val QUIZ_DEVICE_ID_REQUIRED =
        "Kuis ini baru diatur untuk dikerjakan di satu perangkat saja. Coba lagi untuk mengerjakannya di HP ini."

    /** The device id could not be read or saved on the phone; nothing was sent. */
    const val DEVICE_ID_UNAVAILABLE =
        "Kuis ini hanya bisa dikerjakan di satu perangkat, tapi aplikasi tidak bisa menyimpan data di HP. " +
            "Pastikan penyimpanan HP tidak penuh lalu coba lagi."

    /** `E-370041` (403): the integrity verdict says emulator, on a start of a quiz that enforces integrity (SG-735). */
    const val QUIZ_INTEGRITY_EMULATOR_CODE = "E-370041"
    const val QUIZ_INTEGRITY_EMULATOR = "Kuis tidak dapat dikerjakan melalui emulator. Gunakan HP Android asli."

    /** `E-370042` (403): the verdict does not trust the device. */
    const val QUIZ_INTEGRITY_DEVICE_UNTRUSTED_CODE = "E-370042"
    const val QUIZ_INTEGRITY_DEVICE_UNTRUSTED =
        "Perangkat tidak memenuhi standar keamanan kuis. Hubungi guru untuk mengerjakan di perangkat lain."

    /** `E-370043` (400): the token was rejected. */
    const val QUIZ_INTEGRITY_TOKEN_INVALID_CODE = "E-370043"
    const val QUIZ_INTEGRITY_TOKEN_INVALID = "Verifikasi perangkat gagal, mulai ulang aplikasi lalu coba lagi."

    /** `E-370040` (400): the quiz requires a position and the start carried none (SG-725). */
    const val QUIZ_LOCATION_REQUIRED_CODE = "E-370040"
    const val QUIZ_LOCATION_REQUIRED =
        "Kuis ini wajib mengirim lokasi. Izinkan akses lokasi dan aktifkan GPS, lalu coba lagi."

    /** No fix in time, so no start is sent: Core would refuse it with [QUIZ_LOCATION_REQUIRED_CODE]. */
    const val LOCATION_UNAVAILABLE =
        "Lokasimu belum terdeteksi. Pastikan GPS aktif, pindah ke dekat jendela atau tempat terbuka, lalu coba lagi."

    /** A fake position on a strict quiz that requires one (SG-751); nothing was sent. */
    const val FAKE_LOCATION = "Lokasi palsu terdeteksi. Matikan aplikasi lokasi palsu di HP-mu, lalu coba lagi."

    fun isFakeLocation(message: String?): Boolean = message == FAKE_LOCATION

    fun isLocationNeeded(code: String?): Boolean = ApiErrorCode.matches(code, QUIZ_LOCATION_REQUIRED_CODE)

    fun isIntegrityTokenInvalid(code: String?): Boolean =
        ApiErrorCode.matches(code, QUIZ_INTEGRITY_TOKEN_INVALID_CODE)

    fun isHeldByAnotherDevice(code: String?): Boolean = ApiErrorCode.matches(code, QUIZ_DEVICE_BOUND_CODE)

    fun isDeviceRefusal(code: String?): Boolean =
        isHeldByAnotherDevice(code) || ApiErrorCode.matches(code, QUIZ_DEVICE_ID_REQUIRED_CODE)

    /** The student's sentence for a refusal the screen acts on by its code, null for any other [code]. */
    fun quizRefusalMessage(code: String?): String? = when {
        ApiErrorCode.matches(code, QUIZ_DEVICE_BOUND_CODE) -> ApiError.withCode(QUIZ_DEVICE_BOUND, code)
        ApiErrorCode.matches(code, QUIZ_DEVICE_ID_REQUIRED_CODE) -> ApiError.withCode(QUIZ_DEVICE_ID_REQUIRED, code)
        ApiErrorCode.matches(code, QUIZ_INTEGRITY_EMULATOR_CODE) -> ApiError.withCode(QUIZ_INTEGRITY_EMULATOR, code)
        ApiErrorCode.matches(code, QUIZ_INTEGRITY_DEVICE_UNTRUSTED_CODE) ->
            ApiError.withCode(QUIZ_INTEGRITY_DEVICE_UNTRUSTED, code)
        isIntegrityTokenInvalid(code) -> ApiError.withCode(QUIZ_INTEGRITY_TOKEN_INVALID, code)
        isLocationNeeded(code) -> ApiError.withCode(QUIZ_LOCATION_REQUIRED, code)
        isAttemptGone(code) -> ApiError.withCode(QUIZ_ATTEMPT_GONE, code)
        isAttemptOver(code) -> ApiError.withCode(QUIZ_ATTEMPT_ALREADY_SUBMITTED, code)
        else -> null
    }
}
