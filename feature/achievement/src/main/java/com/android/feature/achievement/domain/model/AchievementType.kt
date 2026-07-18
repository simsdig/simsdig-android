package com.android.feature.achievement.domain.model

enum class AchievementType(val apiKey: String, val label: String) {
    SAINS("SAINS", "Sains"),
    SENI("SENI", "Seni"),
    OLAHRAGA("OLAHRAGA", "Olahraga"),
    LAINNYA("LAINNYA", "Lainnya");

    companion object {
        fun fromApiKey(key: String?): AchievementType =
            entries.find { it.apiKey.equals(key, true) || it.name.equals(key, true) } ?: LAINNYA
    }
}
