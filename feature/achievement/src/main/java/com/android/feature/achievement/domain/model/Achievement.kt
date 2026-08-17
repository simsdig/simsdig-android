package com.android.feature.achievement.domain.model

data class Achievement(
    val id: String? = null,
    val name: String? = null,
    val participantType: String? = null,
    val members: List<AchievementMember> = emptyList(),
    val type: String? = null,
    val level: String? = null,
    val date: String? = null,
    val organizer: String? = null,
    val rank: Int? = null,
    val photoUrl: String? = null,
    val attachmentUrl: String? = null,
    val status: String? = null,
    /** The verifier's reason for a `REJECTED` achievement; null on every other status. */
    val rejectionNote: String? = null
)
