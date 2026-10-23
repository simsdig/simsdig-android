package com.android.feature.studentcard.data.repository

import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope
import com.android.feature.studentcard.domain.model.StudentCardRefusal

internal object StudentCardErrors {

    const val NOT_A_STUDENT = "E-570001"

    const val PROFILE_INCOMPLETE = "E-570002"

    const val PHOTO_MISSING = "E-570003"

    const val STUDENT_NOT_FOUND = "E-570004"

    const val NO_CLASS = "E-570013"

    const val CONNECTION_MESSAGE =
        "Tidak ada koneksi. Kartu pelajar dibuat di server, jadi perlu internet untuk membukanya."
    const val SERVER_MESSAGE = "Server sedang bermasalah. Coba buka lagi sebentar lagi."
    const val UNEXPECTED_MESSAGE = "Kartu pelajar tidak bisa dimuat. Coba lagi."
    const val SESSION_MESSAGE = "Sesi telah berakhir, silakan login kembali."

    fun refusalFor(httpCode: Int, body: String?): StudentCardRefusal {
        val envelope = ApiErrorEnvelope.parse(body)
        val code = envelope.code
        return StudentCardRefusal(
            code = code,
            message = envelope.displayMessage(messageForHttp(httpCode)),
            fixableInApp = isFixableInApp(code),
            retryable = httpCode in 500..599,
        )
    }

    fun transportRefusal(message: String): StudentCardRefusal = StudentCardRefusal(
        code = null,
        message = message,
        fixableInApp = false,
        retryable = true,
    )

    private fun isFixableInApp(code: String?): Boolean =
        ApiErrorCode.matches(code, PROFILE_INCOMPLETE) || ApiErrorCode.matches(code, PHOTO_MISSING)

    private fun messageForHttp(httpCode: Int): String = when (httpCode) {
        401 -> SESSION_MESSAGE
        in 500..599 -> SERVER_MESSAGE
        else -> UNEXPECTED_MESSAGE
    }
}
