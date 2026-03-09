package com.android.data.source.remote.dto.response

import com.android.data.source.remote.dto.response.base.Meta
import com.google.gson.annotations.SerializedName

data class AttendanceResponse(

    @field:SerializedName("result")
    val result: ResultAttendance? = null,

    @field:SerializedName("success")
    val success: Boolean? = null,

    @field:SerializedName("meta")
    val meta: Meta? = null,

    @field:SerializedName("message")
    val message: String? = null,

    @field:SerializedName("errors")
    val errors: List<Any?>? = null
)

data class AttendanceListResponse(

    @field:SerializedName("result")
    val result: List<ResultAttendance>? = null,

    @field:SerializedName("success")
    val success: Boolean? = null,

    @field:SerializedName("meta")
    val meta: Meta? = null,

    @field:SerializedName("message")
    val message: String? = null,

    @field:SerializedName("errors")
    val errors: List<Any?>? = null
)

data class ResultAttendance(

    @field:SerializedName("id")
    val id: String? = null,

    @field:SerializedName("userId")
    val userId: String? = null,

    @field:SerializedName("date")
    val date: String? = null,

    @field:SerializedName("status")
    val status: String? = null,

    @field:SerializedName("checkInAt")
    val checkInAt: String? = null,

    @field:SerializedName("checkOutAt")
    val checkOutAt: String? = null,

    @field:SerializedName("checkInMethod")
    val checkInMethod: String? = null,

    @field:SerializedName("checkOutMethod")
    val checkOutMethod: String? = null,

    @field:SerializedName("checkInLat")
    val checkInLat: Double? = null,

    @field:SerializedName("checkInLng")
    val checkInLng: Double? = null,

    @field:SerializedName("checkOutLat")
    val checkOutLat: Double? = null,

    @field:SerializedName("checkOutLng")
    val checkOutLng: Double? = null,

    @field:SerializedName("checkInPhotoUrl")
    val checkInPhotoUrl: String? = null,

    @field:SerializedName("checkOutPhotoUrl")
    val checkOutPhotoUrl: String? = null,

    @field:SerializedName("checkInIsOutOfZone")
    val checkInIsOutOfZone: Boolean? = null,

    @field:SerializedName("checkOutIsOutOfZone")
    val checkOutIsOutOfZone: Boolean? = null,

    @field:SerializedName("checkInMemo")
    val checkInMemo: String? = null,

    @field:SerializedName("checkOutMemo")
    val checkOutMemo: String? = null,

    @field:SerializedName("notes")
    val notes: String? = null,

    @field:SerializedName("evidenceUrl")
    val evidenceUrl: String? = null,

    @field:SerializedName("letterId")
    val letterId: String? = null,

    @field:SerializedName("markedById")
    val markedById: String? = null,

    @field:SerializedName("createdAt")
    val createdAt: String? = null,

    @field:SerializedName("updatedAt")
    val updatedAt: String? = null,

    @field:SerializedName("user")
    val user: AttendanceUser? = null
)

data class AttendanceUser(

    @field:SerializedName("name")
    val name: String? = null,

    @field:SerializedName("image")
    val image: String? = null,

    @field:SerializedName("userType")
    val userType: String? = null
)
