package com.android.feature.achievement.domain.model

object AchievementRank {

    const val MIN = 0
    const val MAX = 99

    const val NONE = 0

    fun parse(raw: String): Int? = raw.trim().toIntOrNull()?.takeIf { it in MIN..MAX }

    fun label(rank: Int?): String? = when {
        rank == null || rank < MIN -> null
        rank == NONE -> "Tanpa peringkat"
        else -> "Juara $rank"
    }
}
