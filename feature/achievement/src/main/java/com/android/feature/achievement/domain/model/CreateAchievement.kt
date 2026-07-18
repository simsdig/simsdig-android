package com.android.feature.achievement.domain.model

data class CreateAchievement(
    val participantType: String,
    val memberIds: List<String>,
    val type: String,
    val level: String,
    val name: String,
    val date: String,
    val organizer: String,
    val rank: Int? = null,
    val photoKey: String? = null,
    val photoUrl: String? = null,
    val attachmentKey: String? = null,
    val attachmentUrl: String? = null
)
