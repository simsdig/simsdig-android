package com.android.feature.achievement.ui

import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementRank
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.AchievementItemData
import com.android.feature.achievement.ui.components.AchievementStatus
import com.android.feature.achievement.ui.detail.AchievementDetailData
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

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

    fun toDetailUiModel(achievement: Achievement): AchievementDetailData {
        val rank = achievement.rank
        return AchievementDetailData(
            id = achievement.id ?: "",
            name = achievement.name ?: "Tanpa Judul",
            type = AchievementType.fromApiKey(achievement.type),
            level = AchievementLevel.fromApiKey(achievement.level),
            participantType = ParticipantType.fromApiKey(achievement.participantType),
            date = formatFullDate(achievement.date),
            organizer = achievement.organizer ?: "-",
            rankLabel = AchievementRank.label(rank),
            isRankNone = rank == AchievementRank.NONE,
            memberNames = achievement.members.mapNotNull { it.name },
            photoUrl = achievement.photoUrl,
            attachmentUrl = achievement.attachmentUrl,
            status = mapStatus(achievement.status),
            rejectionNote = achievement.rejectionNote?.takeIf { it.isNotBlank() }
        )
    }

    /**
     * `2026-08-12T00:00:00.000Z` → `12 Agustus 2026`.
     *
     * Rendered in UTC on purpose: the server stores an achievement date at UTC midnight, so
     * formatting it in the device's zone would show the day before for anyone west of Greenwich.
     */
    private fun formatFullDate(date: String?): String {
        val raw = date?.takeIf { it.isNotBlank() } ?: return "-"
        return runCatching { FULL_DATE_FORMAT.format(Instant.parse(raw)) }
            .getOrElse { raw.take(10) }
    }

    private val FULL_DATE_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("id-ID"))
            .withZone(ZoneOffset.UTC)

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
