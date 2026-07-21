package com.android.feature.achievement.domain.model

enum class ParticipantType(val apiKey: String, val label: String) {
    INDIVIDUAL("INDIVIDUAL", "Individu"),
    // Backend enum-nya "GROUP", bukan "TEAM" — nama konstanta Kotlin tetap TEAM (label tampil "Tim").
    TEAM("GROUP", "Tim");

    companion object {
        fun fromApiKey(key: String?): ParticipantType =
            entries.find { it.apiKey.equals(key, true) || it.name.equals(key, true) } ?: INDIVIDUAL
    }
}
