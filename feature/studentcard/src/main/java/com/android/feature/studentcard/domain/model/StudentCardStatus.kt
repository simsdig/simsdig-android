package com.android.feature.studentcard.domain.model

/**
 * The card's own state, as the server names it.
 *
 * The three known values carry Core's verbatim Indonesian labels (AND-106) — they are shown
 * exactly as written and are never translated. [UNKNOWN] is the landing spot for anything else:
 * Core owns this vocabulary and will add to it, and a build that has never heard of the new value
 * must still draw the screen. So the decode below never throws and never returns null; an
 * unrecognised status simply loses its badge and leaves the rest of the screen intact.
 */
enum class StudentCardStatus(val label: String?) {

    /** The card can be viewed and downloaded. */
    READY("Siap"),

    /** The profile is not complete enough yet; the screen shows what is still missing. */
    INCOMPLETE("Belum lengkap"),

    /**
     * Graduated, transferred or left. The card still opens and still downloads — the server
     * renders the overlay onto both sides itself, so nothing here has to draw it.
     */
    FORMER_STUDENT("Tidak Berlaku"),

    /** A value this build does not know. Deliberately label-less rather than mislabelled. */
    UNKNOWN(null);

    companion object {

        /**
         * Decodes the wire value. Matching is on the server's own string, case- and
         * whitespace-insensitive, so a later capitalisation change is not a regression.
         */
        fun from(raw: String?): StudentCardStatus {
            val value = raw?.trim()?.lowercase().orEmpty()
            return when (value) {
                "" -> UNKNOWN
                "siap", "ready", "eligible" -> READY
                "belum lengkap", "belum_lengkap", "incomplete" -> INCOMPLETE
                "tidak berlaku", "tidak_berlaku", "expired", "former_student", "former" -> FORMER_STUDENT
                else -> UNKNOWN
            }
        }
    }
}
