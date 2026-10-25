package com.android.feature.letter.data.remote.dto

import com.google.gson.annotations.SerializedName

data class LetterActionRequest(

	@field:SerializedName("beginDate")
	val beginDate: String? = null,

	@field:SerializedName("reason")
	val reason: String? = null,

	@field:SerializedName("recipientIds")
	val recipientIds: List<String?>? = null,

	// null omits the key (Gson has no serializeNulls), leaving existing attachments untouched.
	@field:SerializedName("attachments")
	val attachments: List<LetterAttachmentDto>? = null,

	@field:SerializedName("endDate")
	val endDate: String? = null,

	@field:SerializedName("subject")
	val subject: String? = null,

	@field:SerializedName("action")
	val action: String? = null
)
