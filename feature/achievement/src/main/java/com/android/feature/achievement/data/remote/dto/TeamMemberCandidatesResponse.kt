package com.android.feature.achievement.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Response shape for the school-wide pickable-user list used to build the "Anggota Tim" picker.
 * Backed by `GET api/letters/recipients` (permission `submit:letter`) rather than the admin-only
 * "Get All Users" (`GET api/users`, permission `manage:user`) — students/teachers submitting a
 * GROUP achievement don't hold `manage:user`, so that endpoint would 403 for them.
 */
data class TeamMemberCandidatesResponse(

    @field:SerializedName("result")
    val result: List<TeamMemberCandidateDto?>? = null,

    @field:SerializedName("success")
    val success: Boolean? = null,

    @field:SerializedName("message")
    val message: String? = null
)

data class TeamMemberCandidateDto(

    @field:SerializedName("id")
    val id: String? = null,

    @field:SerializedName("name")
    val name: String? = null,

    @field:SerializedName("email")
    val email: String? = null,

    @field:SerializedName("image")
    val image: String? = null
)
