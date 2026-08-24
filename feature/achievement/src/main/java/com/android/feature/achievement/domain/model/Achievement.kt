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
    /**
     * S3 object key behind [photoUrl]. Null on a row saved before the photo became mandatory
     * (CR-727) — such a row stays editable, so no screen may treat this as always present.
     */
    val photoKey: String? = null,
    val attachmentUrl: String? = null,
    /** S3 object key behind [attachmentUrl]; null exactly when there is no certificate. */
    val attachmentKey: String? = null,
    /** Who filed it; null once that account is deleted. Decides who may edit, alongside the ability. */
    val submittedById: String? = null,
    val status: String? = null,
    /** The verifier's reason for a `REJECTED` achievement; null on every other status. */
    val rejectionNote: String? = null
)
