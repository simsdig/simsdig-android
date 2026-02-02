package com.android.domain.model.letter

data class History(
    val actor: UserInfo? = null,
    val note: String? = null,
    val attachment: String? = null,
    val status: String? = null,
    val timestamp: String? = null
)
