package com.android.feature.letter.domain.model

data class LetterDetail(
    val id: String? = null,
    val subject: String? = null,
    val reason: String? = null,
    val letterType: String? = null,
    val beginDate: String? = null,
    val endDate: String? = null,
    val letterDate: String? = null,
    val letterNumber: String? = null,
    val letterResult: String? = null,
    val attachment: String? = null,
    val isPrinted: Boolean? = null,
    val status: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val applicant: UserInfo? = null,
    val reviewer: UserInfo? = null,
    val recipients: List<UserInfo>? = null,
    val history: List<History>? = null
)
