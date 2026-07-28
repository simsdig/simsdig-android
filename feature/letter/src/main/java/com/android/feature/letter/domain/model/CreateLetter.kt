package com.android.feature.letter.domain.model

data class CreateLetter(
    val beginDate: String,
    val reason: String,
    val recipientIds: List<String>,
    val attachments: List<LetterAttachment>,
    val endDate: String,
    val subject: String,
    val isPrinted: Boolean,
    val letterType: String,
)
