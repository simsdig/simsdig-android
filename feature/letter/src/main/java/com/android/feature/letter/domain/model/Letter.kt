package com.android.feature.letter.domain.model

data class Letter(
    val id: String? = null,
    val subject: String? = null,
    val reason: String? = null,
    val letterType: String? = null,
    val beginDate: String? = null,
    val endDate: String? = null,
    val recipientIds: List<String>? = null,
    val attachments: List<LetterAttachment>? = null,
    val isPrinted: Boolean? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val status: String? = null,
    val reviewer: String? = null,
    val applicantName: String? = null,
    /** The name of the letter type a request was filed under (SG-491); null on a letter of the older contract. */
    val typeName: String? = null
)
