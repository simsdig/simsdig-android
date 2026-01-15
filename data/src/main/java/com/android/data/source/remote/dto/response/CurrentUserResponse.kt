package com.android.data.source.remote.dto.response

import com.android.data.source.remote.dto.response.base.Meta
import com.android.data.source.remote.dto.response.common.Profile
import com.android.data.source.remote.dto.response.common.User
import com.google.gson.annotations.SerializedName

data class GetCurrentUserResponse(

    @field:SerializedName("result")
	val result: Result? = null,

    @field:SerializedName("success")
	val success: Boolean? = null,

    @field:SerializedName("meta")
	val meta: Meta? = null,

    @field:SerializedName("message")
	val message: String? = null,

    @field:SerializedName("errors")
	val errors: List<String?>? = null
)

data class Result(
	val profile: Profile? = null,

	@field:SerializedName("type")
	val type: String? = null,

	@field:SerializedName("user")
	val user: User? = null
)

