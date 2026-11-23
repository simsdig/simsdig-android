package com.android.feature.letter.data.remote.dto

import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.dto.request.PatchableBody
import com.google.gson.JsonObject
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
	val action: String? = null,

	// Replaces the stored answers whole; null omits the key and keeps them.
	@field:SerializedName("fieldValues")
	val fieldValues: JsonObject? = null,

	// Unset keeps the stored hours, Null is "whole days again", a value replaces them.
	@field:SerializedName("hours")
	val hours: Patchable<LetterHoursDto> = Patchable.Unset
) : PatchableBody
