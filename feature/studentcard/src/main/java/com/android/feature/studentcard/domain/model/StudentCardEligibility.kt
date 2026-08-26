package com.android.feature.studentcard.domain.model

/**
 * What `GET api/student-card/me` says about this student's card right now.
 *
 * There is no offline card: this is re-read every time the screen opens, and nothing about it is
 * cached to disk. The downloaded PDF is the offline copy (AND-106).
 */
data class StudentCardEligibility(
    val status: StudentCardStatus,

    /**
     * True when the card can be fetched. Taken from the server's own verdict where it gives one.
     *
     * When the server sends a status this build cannot read, the fallback is "there is nothing
     * blocking it, so try" — the PDF request is the real gate, and it refuses with its own readable
     * message if the answer is no. An unknown status therefore shows a card, never a dead screen.
     */
    val eligible: Boolean,

    /** Everything standing in the way, empty when [eligible]. */
    val blockers: List<CardBlocker> = emptyList(),
) {

    /** The badge text, or null for a status this build does not recognise. */
    val statusLabel: String? get() = status.label

    /** True when the screen should offer the download action. */
    val canDownload: Boolean get() = eligible
}
