package com.android.feature.achievement.domain.model

/**
 * Everything the app is allowed to assume about an achievement's `rank`.
 *
 * The server takes a required integer in [MIN]..[MAX], where **0 is a real value meaning "this award
 * carries no placement"** (a best-speaker prize, say) — not a not-filled-in-yet placeholder and not
 * an error. Parsing and labelling live in one place so the create form and the list card cannot
 * drift apart on what 0 means: a form that treats it as blank blocks a legitimate submission, and a
 * card that formats it like any other number renders the nonsense "Juara 0".
 */
object AchievementRank {

    const val MIN = 0
    const val MAX = 99

    /** The rank that means "no placement". */
    const val NONE = 0

    /**
     * The typed [raw] as a rank, or null when it is not a whole number inside [MIN]..[MAX] — which
     * covers blanks, decimals, signs and anything past 99. Note "0" parses: it is a value, so only
     * an *empty* field counts as missing.
     */
    fun parse(raw: String): Int? = raw.trim().toIntOrNull()?.takeIf { it in MIN..MAX }

    /**
     * Label for a stored rank, or null when there is nothing to render (unknown or a value the
     * server should never send). [NONE] gets its own wording rather than a "Juara" number.
     */
    fun label(rank: Int?): String? = when {
        rank == null || rank < MIN -> null
        rank == NONE -> "Tanpa peringkat"
        else -> "Juara $rank"
    }
}
