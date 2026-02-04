package com.android.data.source.remote.dto.request

import com.google.gson.annotations.SerializedName

data class LetterActionRequest(

	@field:SerializedName("beginDate")
	val beginDate: String? = null,

	@field:SerializedName("reason")
	val reason: String? = null,

	@field:SerializedName("recipientIds")
	val recipientIds: List<String?>? = null,

	@field:SerializedName("attachment")
	val attachment: String? = null,

	@field:SerializedName("endDate")
	val endDate: String? = null,

	@field:SerializedName("subject")
	val subject: String? = null,

	@field:SerializedName("action")
	val action: String? = null
)
