package com.android.feature.letter.data.remote.dto

import com.google.gson.annotations.SerializedName

data class LetterActionRequest(

	@field:SerializedName("beginDate")
	val beginDate: String? = null,

	@field:SerializedName("reason")
	val reason: String? = null,

	@field:SerializedName("recipientIds")
	val recipientIds: List<String?>? = null,

	// Optional on RESUBMIT (min 1 item if present) — null omits the key entirely (NetworkModule's
	// Gson has no serializeNulls, so an unset field is simply absent from the JSON body), leaving
	// the letter's existing attachments untouched server-side.
	@field:SerializedName("attachments")
	val attachments: List<LetterAttachmentDto>? = null,

	@field:SerializedName("endDate")
	val endDate: String? = null,

	@field:SerializedName("subject")
	val subject: String? = null,

	@field:SerializedName("action")
	val action: String? = null
)
