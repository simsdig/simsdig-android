package com.android.feature.letter.data.remote.dto

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

data class LetterDetailResponse(

	@field:SerializedName("result")
	val result: ResultDetail? = null,

	@field:SerializedName("success")
	val success: Boolean? = null,

	@field:SerializedName("message")
	val message: String? = null,

	@field:SerializedName("errors")
	val errors: List<Any?>? = null
)

data class ActorDetail(

	@field:SerializedName("image")
	val image: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("email")
	val email: String? = null
)

data class RecipientsDetailItem(

	@field:SerializedName("image")
	val image: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("email")
	val email: String? = null
)

data class ResultDetail(

	@field:SerializedName("reason")
	val reason: String? = null,

	@field:SerializedName("letterDate")
	val letterDate: String? = null,

	@field:SerializedName("subject")
	val subject: String? = null,

	@field:SerializedName("letterResult")
	val letterResult: String? = null,

	@field:SerializedName("reviewer")
	val reviewer: Reviewer? = null,

	@field:SerializedName("history")
	val history: List<HistoryDetailItem?>? = null,

	@field:SerializedName("applicant")
	val applicant: Applicant? = null,

	@field:SerializedName("createdAt")
	val createdAt: String? = null,

	@field:SerializedName("attachments")
	val attachments: List<LetterAttachmentDto?>? = null,

	@field:SerializedName("recipients")
	val recipients: List<RecipientsDetailItem?>? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("letterType")
	val letterType: String? = null,

	@field:SerializedName("status")
	val status: String? = null,

	@field:SerializedName("letterNumber")
	val letterNumber: String? = null,

	@field:SerializedName("updatedAt")
	val updatedAt: String? = null,

	@field:SerializedName("beginDate")
	val beginDate: String? = null,

	@field:SerializedName("endDate")
	val endDate: String? = null,

	@field:SerializedName("isPrinted")
	val isPrinted: Boolean? = null,

	@field:SerializedName("can")
	val can: LetterRequestCanDto? = null,

	@field:SerializedName("approvalStatus")
	val approvalStatus: String? = null,

	@field:SerializedName("approver")
	val approver: ActorDetail? = null,

	@field:SerializedName("type")
	val type: LetterRequestTypeDto? = null,

	@field:SerializedName("fieldValues")
	val fieldValues: JsonObject? = null,

	@field:SerializedName("applicantProfile")
	val applicantProfile: ApplicantProfileDto? = null,

	@field:SerializedName("appointment")
	val appointment: LetterAppointmentDto? = null,

	@field:SerializedName("fulfillment")
	val fulfillment: String? = null,

	@field:SerializedName("validity")
	val validity: String? = null,

	@field:SerializedName("startTime")
	val startTime: String? = null,

	@field:SerializedName("endTime")
	val endTime: String? = null
)

data class LetterRequestCanDto(

	@field:SerializedName("approve")
	val approve: Boolean? = null,

	@field:SerializedName("decline")
	val decline: Boolean? = null
)

data class ApplicantProfileDto(

	@field:SerializedName("nisn")
	val nisn: String? = null,

	@field:SerializedName("className")
	val className: String? = null,

	@field:SerializedName("studentStatus")
	val studentStatus: String? = null,

	@field:SerializedName("graduationYear")
	val graduationYear: Int? = null,

	@field:SerializedName("violationPoints")
	val violationPoints: Int? = null
)

data class HistoryDetailItem(

	@field:SerializedName("actor")
	val actor: ActorDetail? = null,

	@field:SerializedName("note")
	val note: String? = null,

	@field:SerializedName("attachment")
	val attachment: String? = null,

	@field:SerializedName("attachments")
	val attachments: List<LetterAttachmentDto?>? = null,

	@field:SerializedName("status")
	val status: String? = null,

	@field:SerializedName("timestamp")
	val timestamp: String? = null,

	@field:SerializedName("kind")
	val kind: String? = null,

	@field:SerializedName("items")
	val items: List<RevisionItemDto?>? = null,

	@field:SerializedName("appointment")
	val appointment: LetterAppointmentDto? = null
)
