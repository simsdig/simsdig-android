package com.android.feature.letter.domain.model

import com.android.feature.letter.domain.model.request.Appointment
import com.android.feature.letter.domain.model.request.ApprovalStatus
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.RequestStage
import com.android.feature.letter.domain.model.request.requestStageOf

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
    val typeName: String? = null,
    val approvalStatus: ApprovalStatus = ApprovalStatus.NOT_REQUIRED,
    val appointment: Appointment? = null,
    /** How the request ends; null on a letter of the older contract. */
    val fulfillment: Fulfillment? = null,
    // The signed PDF, number, date and validity of an issued letter come with the detail only, never in the list.
) {
    val stage: RequestStage get() = requestStageOf(status, approvalStatus, appointment != null, fulfillment)
}
