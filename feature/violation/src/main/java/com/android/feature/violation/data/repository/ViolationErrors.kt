package com.android.feature.violation.data.repository

import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope

/** The registry codes a violation screen branches on; everything else only shows the server's message. */
enum class ViolationErrorKind(val code: String) {
    TYPE_INACTIVE("E-540004"),
    REPORT_NOT_FOUND("E-540005"),
    STUDENT_NOT_FOUND("E-540006"),
    REVIEW_NOT_PENDING("E-540007"),
    NOT_REPORTER("E-540008"),
    REVIEWED_LOCKED("E-540009"),
    STUDENT_NOT_FOUND_SINGLE("E-540010"),
    REDUCTION_EXCEEDS_TOTAL("E-540011"),
    REDUCTION_ACHIEVEMENT_INVALID("E-540012"),
    PHOTO_INVALID("E-540013"),
    DATE_IN_FUTURE("E-540014"),
    NOT_A_STUDENT("E-540015"),
    UPLOAD_PAYLOAD_REJECTED("E-100026");

    companion object {
        fun of(code: String?): ViolationErrorKind? = entries.firstOrNull { ApiErrorCode.matches(code, it.code) }
    }
}

internal object ViolationErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val PARSE_ERROR = "Gagal memproses data"

    /**
     * Core words E-540008 for deleting ("hanya pelapor yang dapat menghapus"), yet it also answers a
     * plain view of someone else's report, where that sentence would read as a non-sequitur.
     */
    const val DETAIL_NOT_REPORTER = "Laporan ini hanya bisa dibuka oleh pelapornya."

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    /** Keeps the envelope's own Indonesian message and its per-field errors, so a form can show them under the input. */
    fun <T> failure(httpCode: Int, body: String?): Resource.Error<T> {
        val envelope = ApiErrorEnvelope.parse(body)
        return Resource.Error(
            message = envelope.displayMessage(httpError(httpCode)),
            fieldErrors = envelope.toFieldErrors(),
            isRefused = ApiErrorEnvelope.isRefusal(httpCode, body),
            code = envelope.code
        )
    }

    fun <T> detailFailure(httpCode: Int, body: String?): Resource.Error<T> {
        val failure = failure<T>(httpCode, body)
        val kind = ViolationErrorKind.of(failure.code)
        return if (kind == ViolationErrorKind.NOT_REPORTER) {
            Resource.Error(
                message = DETAIL_NOT_REPORTER,
                fieldErrors = failure.fieldErrors,
                isRefused = failure.isRefused,
                code = failure.code
            )
        } else {
            failure
        }
    }
}
