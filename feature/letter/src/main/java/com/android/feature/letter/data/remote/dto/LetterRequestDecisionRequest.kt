package com.android.feature.letter.data.remote.dto

import com.google.gson.annotations.SerializedName

// APPROVE_REQUEST or REJECT_REQUEST; Gson omits a null note, so an optional note stays out of the body.
data class LetterRequestDecisionRequest(

	@field:SerializedName("action")
	val action: String,

	@field:SerializedName("note")
	val note: String? = null
)
