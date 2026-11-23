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
    val attachments: List<LetterAttachment>? = null,
    val isPrinted: Boolean? = null,
    val status: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val applicant: UserInfo? = null,
    val reviewer: UserInfo? = null,
    val recipients: List<UserInfo>? = null,
    val history: List<History>? = null,
    val can: LetterRequestCan? = null,
    val approvalStatus: String? = null,
    val approver: UserInfo? = null,
    val typeName: String? = null,
    /** The type's field labels paired with the applicant's answers, in the type's order. */
    val answers: List<Pair<String, String>> = emptyList(),
    val applicantProfile: ApplicantProfile? = null
)

data class LetterRequestCan(
    val approve: Boolean,
    val decline: Boolean
)

data class ApplicantProfile(
    val nisn: String? = null,
    val className: String? = null,
    val studentStatus: String? = null,
    val graduationYear: Int? = null,
    val violationPoints: Int? = null
)

/** The approver's answer on a request waiting for approval. */
sealed interface RequestDecision {
    data class Approve(val note: String? = null) : RequestDecision
    data class Decline(val note: String) : RequestDecision
}
