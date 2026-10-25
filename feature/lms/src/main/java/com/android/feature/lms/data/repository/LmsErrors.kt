package com.android.feature.lms.data.repository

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
}
