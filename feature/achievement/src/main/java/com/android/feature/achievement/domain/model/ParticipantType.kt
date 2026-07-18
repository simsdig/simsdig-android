package com.android.feature.achievement.domain.model

enum class ParticipantType(val apiKey: String, val label: String) {
    INDIVIDUAL("INDIVIDUAL", "Individu"),
    TEAM("TEAM", "Tim");

    companion object {
        fun fromApiKey(key: String?): ParticipantType =
            entries.find { it.apiKey.equals(key, true) || it.name.equals(key, true) } ?: INDIVIDUAL
    }
}
