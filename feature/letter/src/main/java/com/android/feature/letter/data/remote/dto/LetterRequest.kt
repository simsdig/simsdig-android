package com.android.feature.letter.data.remote.dto

import com.google.gson.annotations.SerializedName

data class LetterRequest(
	@field:SerializedName("reason")
	val reason: String? = null,

	@field:SerializedName("recipientIds")
	val recipientIds: List<String?>? = null,

	@field:SerializedName("attachments")
	val attachments: List<LetterAttachmentDto>? = null,

	@field:SerializedName("subject")
	val subject: String? = null,

	@field:SerializedName("letterType")
	val letterType: String? = null,

	@field:SerializedName("beginDate")
	val beginDate: String? = null,

	@field:SerializedName("endDate")
	val endDate: String? = null,

	@field:SerializedName("isPrinted")
	val isPrinted: Boolean? = null,
)
