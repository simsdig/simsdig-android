package com.android.feature.letter.domain.model

import com.android.feature.letter.domain.model.request.Appointment
import com.android.feature.letter.domain.model.request.ApprovalStatus
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.Hours
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.domain.model.request.RequestFieldValue
import com.android.feature.letter.domain.model.request.RequestStage
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.domain.model.request.requestStageOf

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
    val approvalStatus: ApprovalStatus = ApprovalStatus.NOT_REQUIRED,
    val approver: UserInfo? = null,
    val typeName: String? = null,
    /** The type's field labels paired with the applicant's answers, in the type's order. */
    val answers: List<Pair<String, String>> = emptyList(),
    val applicantProfile: ApplicantProfile? = null,
    val appointment: Appointment? = null,
    /** An issued letter of a type with a validity rule; null for any other. */
    val validity: LetterValidity? = null,
    /** The type as its form reads it (fields, upload requirements); null on a letter of the older contract. */
    val type: RequestType? = null,
    /** The applicant's answers by field key, decoded with the type's field definitions. */
    val fieldValues: Map<String, RequestFieldValue> = emptyMap(),
    /** The set hours of a dispensation or surat tugas, when the server sends them. */
    val hours: Hours? = null,
    /** The row's own fulfillment (copied from the type when it was filed); wins over the type's current one. */
    val rowFulfillment: Fulfillment? = null,
) {
    val fulfillment: Fulfillment? get() = rowFulfillment ?: type?.fulfillment
    val stage: RequestStage get() = requestStageOf(status, approvalStatus, appointment != null, fulfillment)
}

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
