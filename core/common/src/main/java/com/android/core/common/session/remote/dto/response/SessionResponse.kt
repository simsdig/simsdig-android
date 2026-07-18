package com.android.core.common.session.remote.dto.response

import com.google.gson.annotations.SerializedName

data class SessionResponse(

	@field:SerializedName("session")
	val session: Session? = null,

	@field:SerializedName("user")
	val user: UserAuth? = null
)

data class UserAuth(

	@field:SerializedName("emailVerified")
	val emailVerified: Boolean? = null,

	@field:SerializedName("image")
	val image: String? = null,

	@field:SerializedName("createdAt")
	val createdAt: String? = null,

	@field:SerializedName("secondaryEmail")
	val secondaryEmail: String? = null,

	@field:SerializedName("permissions")
	val permissions: List<String?>? = null,

	@field:SerializedName("roles")
	val roles: List<String?>? = null,

	@field:SerializedName("name")
	val name: String? = null,

	@field:SerializedName("active")
	val active: Boolean? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("email")
	val email: String? = null,

	@field:SerializedName("updatedAt")
	val updatedAt: String? = null
)

data class Session(

	@field:SerializedName("createdAt")
	val createdAt: String? = null,

	@field:SerializedName("ipAddress")
	val ipAddress: String? = null,

	@field:SerializedName("userAgent")
	val userAgent: String? = null,

	@field:SerializedName("id")
	val id: String? = null,

	@field:SerializedName("userId")
	val userId: String? = null,

	@field:SerializedName("expiresAt")
	val expiresAt: String? = null,

	@field:SerializedName("token")
	val token: String? = null,

	@field:SerializedName("updatedAt")
	val updatedAt: String? = null
)
