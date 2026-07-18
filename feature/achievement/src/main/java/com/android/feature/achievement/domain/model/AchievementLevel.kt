package com.android.feature.achievement.domain.model

enum class AchievementLevel(val apiKey: String, val label: String) {
    KABUPATEN_KOTA("KABUPATEN_KOTA", "Kabupaten/Kota"),
    PROVINSI("PROVINSI", "Provinsi"),
    NASIONAL("NASIONAL", "Nasional"),
    INTERNASIONAL("INTERNASIONAL", "Internasional");

    companion object {
        fun fromApiKey(key: String?): AchievementLevel =
            entries.find { it.apiKey.equals(key, true) || it.name.equals(key, true) } ?: KABUPATEN_KOTA
    }
}
