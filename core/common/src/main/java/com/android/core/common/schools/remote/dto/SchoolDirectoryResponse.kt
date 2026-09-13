package com.android.core.common.schools.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * `GET /schools` on the central host. It answers Core's envelope even though it is a static host,
 * so the shape below is the same one every other response in this app carries.
 */
data class SchoolDirectoryResponse(

    @field:SerializedName("success")
    val success: Boolean? = null,

    @field:SerializedName("message")
    val message: String? = null,

    @field:SerializedName("result")
    val result: List<SchoolDirectoryItem?>? = null,

    @field:SerializedName("errors")
    val errors: List<String?>? = null
)

data class SchoolDirectoryItem(

    @field:SerializedName("npsn")
    val npsn: String? = null,

    @field:SerializedName("name")
    val name: String? = null,

    @field:SerializedName("baseUrl")
    val baseUrl: String? = null,

    @field:SerializedName("logoUrl")
    val logoUrl: String? = null
)
