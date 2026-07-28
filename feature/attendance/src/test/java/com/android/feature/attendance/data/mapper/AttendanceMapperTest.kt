package com.android.feature.attendance.data.mapper

import com.android.feature.attendance.data.remote.dto.AttendanceConfigDto
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceReasonDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSlotDto
import com.android.feature.attendance.data.remote.dto.AttendanceSlotWindowDto
import com.android.feature.attendance.data.remote.dto.AttendanceZoneDto
import com.android.feature.attendance.data.remote.dto.AttendanceZonePointDto
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotState
import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceMapperTest {

    private val gson = GsonBuilder().serializeNulls().create()

    @Test
    fun `toRequestDto serializes slotId, photoKey and clientRequestId`() {
        val request = AttendancePunchRequest(
            slotId = "slot-1",
            latitude = -6.2,
            longitude = 106.8,
            accuracyMeters = 12f,
            photoKey = "temp/attendance/abc.jpg",
            reasonCode = "SICK",
            note = "demam",
            clientRequestId = "req-123"
        )

        val dto = AttendanceMapper.toRequestDto(request)
        val json = gson.toJsonTree(dto).asJsonObject

        assertEquals("slot-1", json.get("slotId").asString)
        assertEquals(-6.2, json.get("latitude").asDouble, 0.000001)
        assertEquals(106.8, json.get("longitude").asDouble, 0.000001)
        assertEquals("temp/attendance/abc.jpg", json.get("photoKey").asString)
        assertEquals("SICK", json.get("reasonCode").asString)
        assertEquals("req-123", json.get("clientRequestId").asString)
        // Never a fileUrl/previewUrl-style key — the new contract wants the raw S3 key.
        assertNull(json.get("fileUrl"))
        assertNull(json.get("previewUrl"))
    }

    @Test
    fun `toRequestDto serializes null optional fields as null`() {
        val request = AttendancePunchRequest(slotId = "slot-1", clientRequestId = "req-1")

        val dto = AttendanceMapper.toRequestDto(request)
        val json = gson.toJsonTree(dto).asJsonObject

        assertTrue(json.get("latitude").isJsonNull)
        assertTrue(json.get("photoKey").isJsonNull)
        assertTrue(json.get("reasonCode").isJsonNull)
    }

    @Test
    fun `toDomain maps config with server-decided slot state, never re-derived client-side`() {
        val response = AttendanceConfigResponse(
            success = true,
            result = AttendanceConfigDto(
                serverTime = "2026-07-28T02:00:00Z",
                timeZone = "Asia/Jakarta",
                zones = listOf(
                    AttendanceZoneDto(
                        id = "zone-1",
                        name = "Kampus A",
                        points = listOf(
                            AttendanceZonePointDto(lat = -6.20, lng = 106.80),
                            AttendanceZonePointDto(lat = -6.20, lng = 106.81),
                            AttendanceZonePointDto(lat = -6.21, lng = 106.81)
                        )
                    )
                ),
                slots = listOf(
                    AttendanceSlotDto(
                        slotId = "slot-1",
                        code = "DAILY",
                        label = "Presensi Harian",
                        kind = "DAILY",
                        requiresCheckOut = true,
                        requiresGeofence = true,
                        photoPolicy = "REQUIRED",
                        window = AttendanceSlotWindowDto(startAt = "07:00", checkInCloseAt = "07:30"),
                        state = "CHECK_IN",
                        outcome = null,
                        checkInAt = null,
                        checkOutAt = null
                    )
                ),
                reasons = listOf(
                    AttendanceReasonDto(id = "reason-1", code = "SICK", label = "Sakit", requiresEvidence = true)
                )
            )
        )

        val config = AttendanceMapper.toDomain(response)

        assertNotNull(config)
        assertEquals("Asia/Jakarta", config!!.timeZone)
        assertEquals(1, config.zones.size)
        assertEquals(3, config.zones.first().points.size)
        assertEquals(SlotState.CHECK_IN, config.slots.first().state)
        assertEquals(PhotoPolicy.REQUIRED, config.slots.first().photoPolicy)
        assertEquals(1, config.reasons.size)
        assertEquals(true, config.reasons.first().requiresEvidence)
    }

    @Test
    fun `toDomain maps a record's outcome and late flags`() {
        val response = AttendanceRecordResponse(
            success = true,
            result = AttendanceRecordDto(
                id = "record-1",
                date = "2026-07-28",
                slotId = "slot-1",
                outcome = "PRESENT",
                checkInAt = "2026-07-28T00:10:00.000Z",
                isLate = true,
                lateMinutes = 10
            )
        )

        val record = AttendanceMapper.toDomain(response)

        assertNotNull(record)
        assertEquals(AttendanceOutcome.PRESENT, record!!.outcome)
        assertEquals(true, record.isLate)
        assertEquals(10, record.lateMinutes)
    }
}
