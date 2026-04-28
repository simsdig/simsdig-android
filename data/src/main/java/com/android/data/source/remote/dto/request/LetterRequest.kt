package com.android.data.source.remote.dto.request

import com.google.gson.annotations.SerializedName

data class LetterRequest(
	@field:SerializedName("reason")
	val reason: String? = null,

	@field:SerializedName("recipientIds")
	val recipientIds: List<String?>? = null,

	@field:SerializedName("attachment")
	val attachment: String? = null,

	@field:SerializedName("subject")
	val subject: String? = null,

	@field:SerializedName("letterType")
	val letterType: String? = null,

    @field:SerializedName("meta")
    val meta: Map<String, Any?>? = null
)
