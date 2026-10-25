package com.android.feature.achievement.data.remote.dto

import com.google.gson.annotations.SerializedName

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
