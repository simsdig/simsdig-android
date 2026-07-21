package com.android.feature.achievement.domain.model

/** A user selectable as a "Tim" (GROUP) teammate when submitting an achievement. */
data class TeamMemberCandidate(
    val id: String,
    val name: String,
    val email: String? = null,
    val image: String? = null
)
