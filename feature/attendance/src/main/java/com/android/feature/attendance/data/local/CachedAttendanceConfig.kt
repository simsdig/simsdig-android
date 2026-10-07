package com.android.feature.attendance.data.local

import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.domain.usecase.ClockReading
import com.google.gson.annotations.SerializedName

/**
 * The last `/me/config` answer that decoded, exactly as the server sent it, with the phone's clocks
 * at the moment it arrived.
 *
 * The clocks are what let the screen draw the answer later "as if it had just landed": the server's
 * time is read against the moment it was received rather than against now, so the ticker keeps the
 * offset it had, and a punch queued from it is judged for a hand-set clock (KB SG-A-12 rule 86)
 * exactly as if the screen had stayed open since — see
 * [com.android.feature.attendance.domain.usecase.ClockIntegrity].
 *
 * Saved as JSON across app updates, so every field names its own key (see [AttendancePendingPunch]).
 */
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
