package com.android.core.common.user.remote.dto.response

import com.google.gson.annotations.SerializedName

// The `meta` envelope field the backend also returns is intentionally omitted (never read here);
// Gson ignores unmapped JSON fields. This keeps the DTO self-contained in :core:common.
data class GetCurrentUserResponse(

    @field:SerializedName("result")
	val result: Result? = null,

    @field:SerializedName("success")
	val success: Boolean? = null,

    @field:SerializedName("message")
	val message: String? = null,

    @field:SerializedName("errors")
	val errors: List<String?>? = null
)

data class Result(
	@field:SerializedName("profile")
	val profile: Profile? = null,

	@field:SerializedName("type")
	val type: String? = null,

	@field:SerializedName("user")
	val user: User? = null,

    @field:SerializedName("permissions")
    val permissions: List<String>? = null,

    @field:SerializedName("roles")
    val roles: List<Any>? = null,

    @field:SerializedName("currentAcademicPeriod")
    val currentAcademicPeriod: Any? = null,

    @field:SerializedName("lastLogin")
    val lastLogin: String? = null
)

