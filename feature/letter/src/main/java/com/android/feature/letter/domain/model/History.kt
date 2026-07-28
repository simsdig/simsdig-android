package com.android.feature.letter.domain.model

data class History(
    val actor: UserInfo? = null,
    val note: String? = null,
    // Legacy single-key field, kept for entries written before letters supported multiple
    // attachments (and for the published letter attached on approval).
    val attachment: String? = null,
    val attachments: List<LetterAttachment>? = null,
    val status: String? = null,
    val timestamp: String? = null
)
