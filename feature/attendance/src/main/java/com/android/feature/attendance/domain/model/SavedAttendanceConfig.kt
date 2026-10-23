package com.android.feature.attendance.domain.model

import com.android.feature.attendance.domain.usecase.ClockReading
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId

data class SavedAttendanceConfig(
    val config: AttendanceConfig,
    val receivedAt: ClockReading
) {

    fun isForDateOf(phoneWallMillis: Long): Boolean {
        val zone = runCatching { ZoneId.of(config.timeZone) }.getOrNull() ?: return false
        val served = runCatching { OffsetDateTime.parse(config.serverTime).toInstant() }.getOrNull() ?: return false
        return served.atZone(zone).toLocalDate() == Instant.ofEpochMilli(phoneWallMillis).atZone(zone).toLocalDate()
    }
}
