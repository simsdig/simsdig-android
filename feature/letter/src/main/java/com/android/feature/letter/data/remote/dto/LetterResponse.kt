package com.android.feature.letter.data.remote.dto

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

data class LetterResponse(

    @field:SerializedName("result")
	val result: ResultLetter? = null,

    @field:SerializedName("success")
	val success: Boolean? = null,

    @field:SerializedName("message")
	val message: String? = null,

    @field:SerializedName("errors")
	val errors: List<String?>? = null
)

data class Reviewer(

	@field:SerializedName("image")
	val image: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("email")
	val email: String? = null
)

data class HistoryItem(

	@field:SerializedName("actor")
	val actor: Actor? = null,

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

data class Applicant(

	@field:SerializedName("image")
	val image: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("email")
	val email: String? = null
)

data class RecipientsItem(

	@field:SerializedName("image")
	val image: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("email")
	val email: String? = null
)

data class Actor(

	@field:SerializedName("image")
	val image: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("email")
	val email: String? = null
)

data class ResultLetter(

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
	val history: List<HistoryItem?>? = null,

	@field:SerializedName("applicant")
	val applicant: Applicant? = null,

	@field:SerializedName("createdAt")
	val createdAt: String? = null,

	@field:SerializedName("attachments")
	val attachments: List<LetterAttachmentDto?>? = null,

	@field:SerializedName("recipients")
	val recipients: List<RecipientsItem?>? = null,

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

	// A request filed under a letter type (SG-491): the list names it by `letterTypeDefinition`, the detail by `type`.
	@field:SerializedName("letterTypeDefinition")
	val letterTypeDefinition: LetterRequestTypeDto? = null,

	@field:SerializedName("type")
	val type: LetterRequestTypeDto? = null,

	@field:SerializedName("approvalStatus")
	val approvalStatus: String? = null,

	@field:SerializedName("appointment")
	val appointment: LetterAppointmentDto? = null,

	@field:SerializedName("fulfillment")
	val fulfillment: String? = null,

	@field:SerializedName("validity")
	val validity: String? = null,

	@field:SerializedName("startTime")
	val startTime: String? = null,

	@field:SerializedName("endTime")
	val endTime: String? = null,

	@field:SerializedName("fieldValues")
	val fieldValues: JsonObject? = null
)
