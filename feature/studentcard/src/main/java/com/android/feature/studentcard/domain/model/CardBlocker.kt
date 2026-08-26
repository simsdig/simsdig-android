package com.android.feature.studentcard.domain.model

/**
 * One reason the card cannot be issued, in the words the server used.
 *
 * The message is never rewritten here. Core states each refusal in Indonesian and names the exact
 * item that is missing — a completeness field, a letterhead setting, or the signing position — and
 * the screen's whole job is to relay that, not to summarise it into "profil belum lengkap".
 */
data class CardBlocker(
    /** What the reader sees. Already Indonesian, already specific. */
    val label: String,

    /**
     * Whether tapping this row can lead anywhere useful.
     *
     * Only the student's own profile is theirs to fix. The letterhead settings and the signing
     * position (Core CR-798) are the administrator's, and they fire on day one for any deployment
     * whose Settings are still empty — so those rows read as an explanation and stay inert rather
     * than deep-linking a student into a screen they cannot open.
     */
    val fixable: Boolean = false,
)
