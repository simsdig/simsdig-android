package com.android.feature.achievement.domain.model

enum class ParticipantType(val apiKey: String, val label: String) {
    INDIVIDUAL("INDIVIDUAL", "Individu"),

    TEAM("GROUP", "Tim"),

    SCHOOL("SCHOOL", "Sekolah"),

    UNKNOWN("", "Lainnya");

    val hasParticipants: Boolean get() = this == INDIVIDUAL || this == TEAM

    companion object {
        val selectable: List<ParticipantType> = listOf(INDIVIDUAL, TEAM, SCHOOL)

        fun fromApiKey(key: String?): ParticipantType =
            entries.firstOrNull { candidate ->
                candidate != UNKNOWN &&
                    (candidate.apiKey.equals(key, true) || candidate.name.equals(key, true))
            } ?: UNKNOWN
    }
}
