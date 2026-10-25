package com.android.feature.attendance.data.local

import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.domain.usecase.ClockReading
import com.google.gson.annotations.SerializedName

data class CachedAttendanceConfig(
    @field:SerializedName("response") val response: AttendanceConfigResponse?,
    @field:SerializedName("receivedWallMillis") val receivedWallMillis: Long = 0L,
    @field:SerializedName("receivedElapsedMillis") val receivedElapsedMillis: Long = 0L,
    @field:SerializedName("receivedBootCount") val receivedBootCount: Int? = null
) {
    val receivedAt: ClockReading
        get() = ClockReading(
            wallMillis = receivedWallMillis,
            elapsedMillis = receivedElapsedMillis,
            bootCount = receivedBootCount
        )

    companion object {
        fun of(response: AttendanceConfigResponse, receivedAt: ClockReading) = CachedAttendanceConfig(
            response = response,
            receivedWallMillis = receivedAt.wallMillis,
            receivedElapsedMillis = receivedAt.elapsedMillis,
            receivedBootCount = receivedAt.bootCount
        )
    }
}
