package com.android.data.source.remote.dto.response

import com.android.data.source.remote.dto.response.base.Meta
import com.google.gson.annotations.SerializedName

data class ListRecipientsResponse(

    @field:SerializedName("result")
	val result: List<ResultListRecipients?>? = null,

    @field:SerializedName("success")
	val success: Boolean? = null,

    @field:SerializedName("meta")
	val meta: Meta? = null,

    @field:SerializedName("message")
	val message: String? = null,

    @field:SerializedName("errors")
	val errors: List<ErrorsItem?>? = null
)

data class ErrorsItem(

	@field:SerializedName("code")
	val code: String? = null,

	@field:SerializedName("field")
	val field: String? = null,

	@field:SerializedName("message")
	val message: String? = null
)

data class ResultListRecipients(

	@field:SerializedName("image")
	val image: String? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("email")
	val email: String? = null
)
