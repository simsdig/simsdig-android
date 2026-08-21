package com.android.feature.studentcard.domain.model

/**
 * A "no" from the card endpoints, ready to be shown.
 *
 * [message] is the server's own Indonesian sentence with its registry code appended — never a
 * generic "terjadi kesalahan". Core names the exact item that is missing, and relaying that is the
 * whole point: the refusals introduced with the letterhead settings (Core CR-798) fire on day one
 * for any deployment whose administrator has not filled Settings yet, so they are the ordinary
 * case, not an edge one.
 */
data class StudentCardRefusal(
    /** The registry code, when the server sent one. Kept for [fixableInApp] and for diagnosis. */
    val code: String? = null,

    /** What the reader sees. Always non-blank. */
    val message: String,

    /**
     * True when the missing thing is the student's own profile, so the screen can offer the way
     * there. False for anything owned by an administrator or by the school's records — pointing a
     * student at a screen they cannot open is worse than saying nothing.
     */
    val fixableInApp: Boolean = false,

    /**
     * True when the same request might succeed unchanged — a dropped connection, a 5xx. A refusal
     * on the merits is not retryable, and offering "Coba lagi" for one only wastes the reader's
     * time.
     */
    val retryable: Boolean = false,
)
