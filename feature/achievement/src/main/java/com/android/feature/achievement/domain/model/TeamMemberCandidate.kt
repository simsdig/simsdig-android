package com.android.feature.achievement.domain.model

data class TeamMemberCandidate(
    val id: String,
    val name: String,
    val email: String? = null,
    val image: String? = null
)
