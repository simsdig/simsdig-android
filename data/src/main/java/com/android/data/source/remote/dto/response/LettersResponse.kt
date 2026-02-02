package com.android.data.source.remote.dto.response

import com.android.data.source.remote.dto.response.base.Meta
import com.google.gson.annotations.SerializedName

data class LettersResponse(

	@field:SerializedName("result")
	val result: List<ResultLetter>? = null,

	@field:SerializedName("success")
	val success: Boolean? = null,

	@field:SerializedName("meta")
	val meta: Meta? = null,

	@field:SerializedName("message")
	val message: String? = null,

	@field:SerializedName("errors")
	val errors: List<Any?>? = null
)
