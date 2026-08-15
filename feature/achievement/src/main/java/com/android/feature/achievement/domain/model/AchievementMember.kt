package com.android.feature.achievement.domain.model

/**
 * One participant of an achievement.
 *
 * [id] is the participant's **user** id, taken from the member row's nested `user` — the row's own
 * id identifies the join record and is of no use to any screen here.
 */
data class AchievementMember(
    val id: String? = null,
    val name: String? = null,
    val imageUrl: String? = null
)
