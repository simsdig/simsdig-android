package com.android.feature.studentcard.data.repository

import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope
import com.android.feature.studentcard.domain.model.StudentCardRefusal

/**
 * Turns a card refusal into something the screen can show.
 *
 * Unlike `:feature:qrscan`, the wording here is the server's, not ours. Core answers every card
 * refusal with the exact item that is missing — which of the 34 completeness fields, which
 * letterhead setting, whether the signing position is vacant — and the app has no way to say it
 * better. All this decides is what the reader can *do* about it:
 *
 *  - [PROFILE_INCOMPLETE] and [PHOTO_MISSING] are the student's own record, so the screen offers
 *    the way to the profile form;
 *  - everything else in the `E-57xxxx` block belongs to an administrator or to the school's
 *    records, so it reads as an explanation and stays inert;
 *  - a transport failure is the only thing worth a "Coba lagi".
 *
 * Codes this build has never seen — the letterhead and signing-position refusals added in Core
 * CR-798, and whatever comes after them — fall through to the last branch and still carry their own
 * message. Matching runs through [ApiErrorCode], so the historical `CR-` prefix is recognised too
 * (AND-94).
 */
internal object StudentCardErrors {

    /** The account is not a student's; there is no card to issue (403). */
    const val NOT_A_STUDENT = "E-570001"

    /** Some of the 34 completeness fields are still empty (403). The student's to fix. */
    const val PROFILE_INCOMPLETE = "E-570002"

    /** No profile photo has been uploaded (403). The student's to fix. */
    const val PHOTO_MISSING = "E-570003"

    /** The student record behind the session was not found (404). */
    const val STUDENT_NOT_FOUND = "E-570004"

    /** The student is on no rombel, so the card's validity cannot be worked out (403). */
    const val NO_CLASS = "E-570013"

    const val CONNECTION_MESSAGE =
        "Tidak ada koneksi. Kartu pelajar dibuat di server, jadi perlu internet untuk membukanya."
    const val SERVER_MESSAGE = "Server sedang bermasalah. Coba buka lagi sebentar lagi."
    const val UNEXPECTED_MESSAGE = "Kartu pelajar tidak bisa dimuat. Coba lagi."
    const val SESSION_MESSAGE = "Sesi telah berakhir, silakan login kembali."

    /** The refusal behind a non-2xx response body. */
    fun refusalFor(httpCode: Int, body: String?): StudentCardRefusal {
        val envelope = ApiErrorEnvelope.parse(body)
        val code = envelope.code
        return StudentCardRefusal(
            code = code,
            message = envelope.displayMessage(messageForHttp(httpCode)),
            fixableInApp = isFixableInApp(code),
            // A 5xx is the server having a bad minute, not a verdict on this student. Everything
            // else that reached the endpoint has been decided, and asking again changes nothing.
            retryable = httpCode in 500..599,
        )
    }

    /** The request never got an answer: no connection, or something unforeseen on the way. */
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
