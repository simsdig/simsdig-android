package com.android.feature.letter.data.remote.dto

import com.google.gson.JsonObject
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

	// The type-driven form (SG-491) sends this and no `letterType`; Gson omits nulls, so the older body is unchanged.
	@field:SerializedName("letterTypeId")
	val letterTypeId: String? = null,

	@field:SerializedName("fieldValues")
	val fieldValues: JsonObject? = null,

	@field:SerializedName("hours")
	val hours: LetterHoursDto? = null,
)
