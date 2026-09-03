package com.android.feature.achievement.domain.model

/**
 * A new achievement as the form filled it in.
 *
 * Each file is one value, its S3 object key — the photo is required and the certificate optional.
 * The staged preview url the presigned response hands back stays on the form for its own preview
 * and never reaches the request: CR-745 dropped both url halves from the write schema.
 */
data class CreateAchievement(
    val participantType: String,
    val memberIds: List<String>,
    val type: String,
    val level: String,
    val name: String,
    val date: String,
    val organizer: String,
    val rank: Int,
    val photoKey: String? = null,
    val attachmentKey: String? = null
)
