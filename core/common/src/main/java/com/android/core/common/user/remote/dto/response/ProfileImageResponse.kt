package com.android.core.common.user.remote.dto.response

import com.google.gson.annotations.SerializedName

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

