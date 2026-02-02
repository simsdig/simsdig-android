package com.android.data.source.remote.dto.response

import com.android.data.source.remote.dto.response.base.Meta
import com.google.gson.annotations.SerializedName

data class PresignedResponse(

    @field:SerializedName("result")
	val result: ResultPresigned? = null,

    @field:SerializedName("success")
	val success: Boolean? = null,

    @field:SerializedName("meta")
	val meta: Meta? = null,

    @field:SerializedName("message")
	val message: String? = null,

    @field:SerializedName("errors")
	val errors: List<String?>? = null
)

data class ResultPresigned(

	@field:SerializedName("uploadUrl")
	val uploadUrl: String? = null,

    @field:SerializedName("fileUrl")
	val fileUrl: String? = null,

    @field:SerializedName("key")
	val key: String? = null,

    @field:SerializedName("expiresIn")
	val expiresIn: Int? = null,

)