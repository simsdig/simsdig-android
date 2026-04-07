package com.android.data.source.remote.dto.response

import com.google.gson.annotations.SerializedName

data class GetSettingsResponse(

    @field:SerializedName("success")
    val success: Boolean? = null,

    @field:SerializedName("message")
    val message: String? = null,

    @field:SerializedName("result")
    val result: SettingsResult? = null,

    @field:SerializedName("errors")
    val errors: List<String?>? = null
)

data class SettingsResult(

    @field:SerializedName("schoolName")
    val schoolName: String? = null,

    @field:SerializedName("appShortName")
    val appShortName: String? = null,

    @field:SerializedName("logo")
    val logo: String? = null,

    @field:SerializedName("loginBackground")
    val loginBackground: String? = null,

    @field:SerializedName("activeAcademicYear")
    val activeAcademicYear: String? = null,

    @field:SerializedName("schoolDomain")
    val schoolDomain: String? = null,

    @field:SerializedName("mapboxToken")
    val mapboxToken: String? = null
)
