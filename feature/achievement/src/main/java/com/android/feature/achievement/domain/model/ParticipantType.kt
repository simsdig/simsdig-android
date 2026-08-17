package com.android.feature.achievement.domain.model

/**
 * `participantType` as Core stores it (`AchievementParticipantType`).
 *
 * Decoding is deliberately tolerant: an unrecognised value becomes [UNKNOWN] rather than being
 * folded into [INDIVIDUAL], so the next value the backend adds shows an honest label instead of
 * quietly claiming the achievement had exactly one winner (AND-104).
 */
enum class ParticipantType(val apiKey: String, val label: String) {
    INDIVIDUAL("INDIVIDUAL", "Individu"),

    // Backend enum-nya "GROUP", bukan "TEAM" — nama konstanta Kotlin tetap TEAM (label tampil "Tim").
    TEAM("GROUP", "Tim"),

    /**
     * The school itself winning something — Adiwiyata, Sekolah Sehat (CR-732). It has **no**
     * participants at all: `members` comes back as an empty array, and only a holder of
     * `verify:achievement` may record one, which the server then files already `APPROVED`.
     */
    SCHOOL("SCHOOL", "Sekolah"),

    /** Not a server value — what an unrecognised string decodes to. Never offered in a form. */
    UNKNOWN("", "Lainnya");

    /**
     * Whether an achievement of this type has a participant list to render at all.
     *
     * [SCHOOL] has none by design, so its detail screen shows no participant section rather than a
     * section reading "Tidak diketahui". [UNKNOWN] is treated the same way: a build that cannot name
     * the type cannot claim what its member list means either.
     */
    val hasParticipants: Boolean get() = this == INDIVIDUAL || this == TEAM

    companion object {
        /**
         * The types a create form may offer. [UNKNOWN] is never one of them, and [SCHOOL] is
         * filtered out again for anyone without `verify:achievement` — see
         * [com.android.feature.achievement.ui.create.AchievementCreateViewModel].
         */
        val selectable: List<ParticipantType> = listOf(INDIVIDUAL, TEAM, SCHOOL)

        fun fromApiKey(key: String?): ParticipantType =
            entries.firstOrNull { candidate ->
                candidate != UNKNOWN &&
                    (candidate.apiKey.equals(key, true) || candidate.name.equals(key, true))
            } ?: UNKNOWN
    }
}
