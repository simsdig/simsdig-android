package com.android.feature.achievement.ui

import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.AchievementItemData
import com.android.feature.achievement.ui.components.AchievementStatus

object AchievementUiMapper {

    fun toUiModel(achievement: Achievement): AchievementItemData {
        return AchievementItemData(
            id = achievement.id ?: "",
            name = achievement.name ?: "Tanpa Judul",
            type = AchievementType.fromApiKey(achievement.type),
            level = AchievementLevel.fromApiKey(achievement.level),
            participantType = ParticipantType.fromApiKey(achievement.participantType),
            year = extractYear(achievement.date),
            organizer = achievement.organizer ?: "-",
            rank = achievement.rank,
            memberNames = achievement.members.mapNotNull { it.name },
            photoUrl = achievement.photoUrl,
            status = mapStatus(achievement.status)
        )
    }

    private fun extractYear(date: String?): String {
        if (date.isNullOrBlank() || date.length < 4) return "-"
        val year = date.take(4)
        return if (year.all { it.isDigit() }) year else "-"
    }

    private fun mapStatus(status: String?): AchievementStatus {
        return when (status?.uppercase()) {
            "APPROVED" -> AchievementStatus.APPROVED
            "REJECTED" -> AchievementStatus.REJECTED
            else -> AchievementStatus.PENDING
        }
    }
}
