package com.android.feature.letter.data.remote.dto

import com.android.feature.letter.data.remote.dto.disposition.DispositionMetaDto
import com.google.gson.annotations.SerializedName

data class LettersResponse(

	@field:SerializedName("result")
	val result: List<ResultLetter>? = null,

	@field:SerializedName("success")
	val success: Boolean? = null,

	@field:SerializedName("message")
	val message: String? = null,

	// Only the paged endpoints (approvals) send it.
	@field:SerializedName("meta")
	val meta: DispositionMetaDto? = null,

	@field:SerializedName("errors")
	val errors: List<Any?>? = null
)
