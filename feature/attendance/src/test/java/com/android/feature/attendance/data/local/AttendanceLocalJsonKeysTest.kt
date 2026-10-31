package com.android.feature.attendance.data.local

import com.android.feature.attendance.data.remote.dto.AttendanceConfigDto
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceHolidayDto
import com.android.feature.attendance.data.remote.dto.AttendanceScheduleDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekDayDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekGroupDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekResponse
import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The queue, the refusals and the evidence outlive the build that wrote them. Their JSON keys are
 * pinned here so that renaming a property, or a minified build renaming a field, cannot make an
 * update read yesterday's entries back as empty.
 */
class AttendanceLocalJsonKeysTest {

    private val gson = Gson()

    @Test
    fun `a queued punch is saved under its own names`() {
        val punch = AttendancePendingPunch(
            clientRequestId = "req-1",
            slotId = "slot-1",
            isCheckIn = true,
            latitude = -0.4655,
            longitude = 117.13,
            accuracyMeters = 12f,
            note = "Ban bocor",
            localPhotoFilePath = "/data/punch.jpg",
            queuedAtEpochMillis = 1_000L,
            tapWallMillis = 900L,
            tapElapsedMillis = 50L,
            tapBootCount = 3,
            isClockChanged = true
        )

        assertEquals(
            setOf(
                "clientRequestId", "slotId", "isCheckIn", "latitude", "longitude", "accuracyMeters", "note",
                "localPhotoFilePath", "queuedAtEpochMillis", "tapWallMillis", "tapElapsedMillis", "tapBootCount",
                "isClockChanged"
            ),
            keysOf(gson.toJson(punch))
        )
    }

    @Test
    fun `a queued punch saved by an earlier build reads back whole`() {
        val saved = """
            {"clientRequestId":"req-1","slotId":"slot-1","isCheckIn":false,"latitude":-0.4655,
             "longitude":117.13,"accuracyMeters":12.0,"note":"Ban bocor","localPhotoFilePath":"/data/punch.jpg",
             "queuedAtEpochMillis":1000,"tapWallMillis":900,"tapElapsedMillis":50,"tapBootCount":3,
             "isClockChanged":true}
        """.trimIndent()

        val punch = gson.fromJson(saved, AttendancePendingPunch::class.java)

        assertEquals(
            AttendancePendingPunch(
                clientRequestId = "req-1",
                slotId = "slot-1",
                isCheckIn = false,
                latitude = -0.4655,
                longitude = 117.13,
                accuracyMeters = 12f,
                note = "Ban bocor",
                localPhotoFilePath = "/data/punch.jpg",
                queuedAtEpochMillis = 1_000L,
                tapWallMillis = 900L,
                tapElapsedMillis = 50L,
                tapBootCount = 3,
                isClockChanged = true
            ),
            punch
        )
    }

    @Test
    fun `a refused punch is saved under its own names and reads back whole`() {
        val failed = AttendanceFailedPunch(
            clientRequestId = "req-1",
            slotId = "slot-1",
            isCheckIn = true,
            note = "Ban bocor",
            photoFilePath = "/data/punch.jpg",
            message = "Hari presensi sudah berakhir",
            queuedAtEpochMillis = 1_000L,
            failedAtEpochMillis = 2_000L,
            occurredAtEpochMillis = 900L
        )
        val json = gson.toJson(failed)

        assertEquals(
            setOf(
                "clientRequestId", "slotId", "isCheckIn", "note", "photoFilePath", "message",
                "queuedAtEpochMillis", "failedAtEpochMillis", "occurredAtEpochMillis"
            ),
            keysOf(json)
        )
        assertEquals(failed, gson.fromJson(json, AttendanceFailedPunch::class.java))
    }

    @Test
    fun `punch evidence is saved under its own names and reads back whole`() {
        val evidence = AttendancePunchEvidence(
            date = "2026-10-05",
            slotId = "slot-1",
            isCheckIn = false,
            photoFilePath = "/data/punch.jpg",
            note = "Pulang cepat",
            recordedAtEpochMillis = 3_000L
        )
        val json = gson.toJson(evidence)

        assertEquals(
            setOf("date", "slotId", "isCheckIn", "photoFilePath", "note", "recordedAtEpochMillis"),
            keysOf(json)
        )
        assertEquals(evidence, gson.fromJson(json, AttendancePunchEvidence::class.java))
    }

    @Test
    fun `a saved config is kept under its own names and reads back whole`() {
        val saved = CachedAttendanceConfig(
            response = AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(serverTime = "2026-10-07T01:00:00Z", timeZone = "Asia/Makassar")
            ),
            receivedWallMillis = 1_000L,
            receivedElapsedMillis = 50L,
            receivedBootCount = 3
        )
        val json = gson.toJson(saved)

        assertEquals(
            setOf("response", "receivedWallMillis", "receivedElapsedMillis", "receivedBootCount"),
            keysOf(json)
        )
        assertEquals(saved, gson.fromJson(json, CachedAttendanceConfig::class.java))
    }

    @Test
    fun `a saved week is kept under the server's own names and reads back whole`() {
        val saved = AttendanceWeekResponse(
            success = true,
            result = AttendanceWeekDto(
                timeZone = "Asia/Makassar",
                group = AttendanceWeekGroupDto(id = "g", name = "Guru"),
                week = listOf(
                    AttendanceWeekDayDto(
                        dayOfWeek = 1,
                        schedules = listOf(
                            AttendanceScheduleDto(
                                scheduleId = "s",
                                requiresCheckOut = false,
                                requiresGeofence = true,
                                photoPolicy = "REQUIRED",
                                checkInOpenAt = "06:00",
                                periodicTapIntervalMinutes = 30
                            )
                        )
                    )
                ),
                holidays = listOf(AttendanceHolidayDto(date = "2026-12-25", type = "SCHOOL_HOLIDAY", title = "Hari Raya Natal"))
            )
        )
        val json = gson.toJson(saved)
        val result = JsonParser.parseString(json).asJsonObject.getAsJsonObject("result")

        assertEquals(setOf("timeZone", "group", "week", "holidays"), result.keySet())
        assertEquals(
            setOf("scheduleId", "requiresCheckOut", "requiresGeofence", "photoPolicy", "checkInOpenAt", "periodicTapIntervalMinutes"),
            result.getAsJsonArray("week")[0].asJsonObject.getAsJsonArray("schedules")[0].asJsonObject.keySet()
        )
        assertEquals(saved, gson.fromJson(json, AttendanceWeekResponse::class.java))
    }

    private fun keysOf(json: String): Set<String> = JsonParser.parseString(json).asJsonObject.keySet()
}
