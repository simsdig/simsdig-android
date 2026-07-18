package com.android.core.common.user.remote.dto.response

import com.google.gson.annotations.SerializedName

// The `meta` envelope field the backend also returns is intentionally omitted (never read here);
// Gson ignores unmapped JSON fields. This keeps the DTO self-contained in :core:common.
data class ProfileImageResponse(

    @field:SerializedName("result")
	val result: ResultProfileImage? = null,

    @field:SerializedName("success")
	val success: Boolean? = null,

    @field:SerializedName("message")
	val message: String? = null,

    @field:SerializedName("errors")
	val errors: List<Any?>? = null
)

data class ResultProfileImage(

	@field:SerializedName("image")
	val image: String? = null
)

