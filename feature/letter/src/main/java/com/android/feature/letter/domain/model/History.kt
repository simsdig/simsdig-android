package com.android.feature.letter.domain.model

data class History(
    val actor: UserInfo? = null,
    val note: String? = null,
    val attachment: String? = null,
    val attachments: List<LetterAttachment>? = null,
    val status: String? = null,
    val timestamp: String? = null
)
