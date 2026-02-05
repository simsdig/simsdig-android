package com.android.domain.model.letter

data class LetterActions(
    val beginDate: String,
    val reason: String,
    val recipientIds: List<String>,
    val attachment: String,
    val endDate: String,
    val subject: String,
    val isPrinted: Boolean,
    val letterType: String,
    val actions: String
)