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
    val photoKey: String? = null,
    val attachmentUrl: String? = null,
    val attachmentKey: String? = null,
    val submittedById: String? = null,
    val status: String? = null,
    val rejectionNote: String? = null
)
