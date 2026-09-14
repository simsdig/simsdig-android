package com.android.core.common.user.remote.dto.response

import com.google.gson.annotations.SerializedName

/**
 * `GET api/users/me/session` (SG-65): the three access facts the session carries, answered the same
 * for a cookie session, a bearer session token and an OAuth access token. The `meta` and `errors`
 * envelope fields are omitted as in [GetCurrentUserResponse]; Gson ignores what is not mapped.
 */
data class GetSessionAccessResponse(

    @field:SerializedName("result")
    val result: SessionAccessResult? = null,

    @field:SerializedName("success")
    val success: Boolean? = null,

    @field:SerializedName("message")
    val message: String? = null
)

data class SessionAccessResult(

    @field:SerializedName("roles")
    val roles: List<String?>? = null,

    @field:SerializedName("permissions")
    val permissions: List<String?>? = null,

    @field:SerializedName("isHomeroomTeacher")
    val isHomeroomTeacher: Boolean? = null
)
