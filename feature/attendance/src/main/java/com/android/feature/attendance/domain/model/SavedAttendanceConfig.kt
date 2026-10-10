package com.android.feature.attendance.domain.model

import com.android.feature.attendance.domain.usecase.ClockReading
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId

/**
 * A `/me/config` answer saved on this phone for the signed-in account, and the phone's clocks at
 * the moment it arrived (KB SG-A-12 rule 103).
 *
 * Drawn only when a fresh read failed on the way there and back (no network, timeout) and nothing
 * is on screen yet — never over a refusal from the server. Its slot `state` is the one saved: the
 * server is the only one who could say otherwise, and it cannot be asked.
 */
data class SavedAttendanceConfig(
    val config: AttendanceConfig,
    /** Both phone clocks when the answer arrived — what [config]'s `serverTime` is read against. */
    val receivedAt: ClockReading
) {

    /**
     * Whether this answer still describes today: its `serverTime` and the phone's clock, at
     * [phoneWallMillis], name the same date in the answer's own `timeZone`.
     *
     * An answer from another day would show yesterday's slot and its state as today's, so anything
     * that cannot be read as a date — a missing zone, a time that does not parse — is not usable.
     */
    fun isForDateOf(phoneWallMillis: Long): Boolean {
        val zone = runCatching { ZoneId.of(config.timeZone) }.getOrNull() ?: return false
        val served = runCatching { OffsetDateTime.parse(config.serverTime).toInstant() }.getOrNull() ?: return false
        return served.atZone(zone).toLocalDate() == Instant.ofEpochMilli(phoneWallMillis).atZone(zone).toLocalDate()
    }
}
