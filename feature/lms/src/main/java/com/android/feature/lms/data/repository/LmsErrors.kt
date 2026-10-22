package com.android.feature.lms.data.repository

/**
 * The server refusals the assignment screen reacts to rather than only showing, matched by registry
 * code (`ApiErrorCode.matches`) in the repository and handed up as a fixed message the ViewModel can
 * recognise.
 */
internal object LmsErrors {

    /**
     * `E-160004` (400, ASSIGNMENT_DEADLINE_PASSED), from `assertDeadlineOpen` on PATCH, attach and
     * remove, and from submit. Since SG-237 a RETURNED submission never gets it, but each school runs
     * its own backend, and one without SG-237 still closes a returned submission at the deadline. The
     * app cannot tell which server it has, so it opens the form and lets this refusal close it.
     */
    const val DEADLINE_CLOSED_CODE = "E-160004"
    const val DEADLINE_CLOSED = "Tenggat sudah berakhir dan tugas ini tidak menerima keterlambatan."

    /**
     * Whether a `Resource.Error` message is [DEADLINE_CLOSED]. Not `==`: the repository appends the
     * failing step and codes for triage, as `… (saveText E-160004 400)`.
     */
    fun isDeadlineClosed(message: String?): Boolean =
        message != null && (message == DEADLINE_CLOSED || message.startsWith("$DEADLINE_CLOSED ("))
}
