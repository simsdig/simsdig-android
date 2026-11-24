package com.android.feature.lms.data.repository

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
}
